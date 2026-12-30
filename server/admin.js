"use strict";

const { createHmac, timingSafeEqual } = require("node:crypto");
const { adminPage, loginPage, pageOf } = require("./admin-pages");
const { readText } = require("./body");
const { MAX_PICKS, createConfig } = require("./config");
const { createCrashes, parseCrash } = require("./crashes");
const { connectDatabase } = require("./database");
const { createDownloads } = require("./downloads");
const { createFeedback, parseFeedback } = require("./feedback");
const { createLatestVersion } = require("./latest-version");
const { createSongLookup } = require("./songs");
const { MAX_USER_NAME_LENGTH, createUsage, parseReport } = require("./usage");
const { createWishes, parseWish } = require("./wishes");

const MIN_PASSWORD_LENGTH = 8;
const MAX_WRONG_PASSWORDS_PER_HOUR = 20;
const COOKIE = "auralis_admin";
const SESSION_MS = 30 * 24 * 60 * 60 * 1000;
const MAX_ANNOUNCEMENT_DAYS = 30;
const MAX_MAINTENANCE_HOURS = 72;
const NO_ROOMS = { rooms: 0, people: 0 };

function sendPage(response, status, html, headers = {}) {
  response.writeHead(status, {
    "content-type": "text/html; charset=utf-8",
    "content-length": Buffer.byteLength(html),
    "cache-control": "no-store",
    "content-security-policy": "default-src 'none'; style-src 'unsafe-inline'; img-src 'self'; font-src 'self'; form-action 'self'; frame-ancestors 'none'",
    "referrer-policy": "no-referrer",
    "x-content-type-options": "nosniff",
    ...headers,
  });
  response.end(html);
}

/**
 * Answers the app's usage reports and requests for its remote config, and serves the admin page.
 * Without a database and a password everything here is off, and the rest of the server still works.
 */
function createAdmin({
  database = {},
  password = process.env.STATS_PASSWORD,
  now = Date.now,
  downloads = createDownloads({ now }),
  latestVersion = createLatestVersion({ now }),
  findSong = createSongLookup(),
} = {}) {
  const redis = connectDatabase(database);
  const usage = redis && createUsage({ redis, now });
  const wishes = redis && createWishes({ redis, now });
  const feedback = redis && createFeedback({ redis, now });
  const crashes = redis && createCrashes({ redis, now });
  const config = createConfig({ redis, now });
  const secret = password?.trim() ?? "";
  const isReady = Boolean(redis) && secret.length >= MIN_PASSWORD_LENGTH;
  // Includes the database token, so that guessing passwords needs the form, which limits the guesses.
  const signingKey = `${database.token ?? process.env.UPSTASH_REDIS_REST_TOKEN}\n${secret}`;
  const sign = (value) => createHmac("sha256", signingKey).update(value).digest();
  let wrongPasswords = { count: 0, resetAt: 0 };

  function createSession() {
    const expiresAt = String(now() + SESSION_MS);
    return `${expiresAt}.${sign(`session ${expiresAt}`).toString("base64url")}`;
  }

  function isSession(value) {
    const [expiresAt, signature = ""] = value.split(".");
    const given = Buffer.from(signature, "base64url");
    const expected = sign(`session ${expiresAt}`);
    return given.length === expected.length && timingSafeEqual(given, expected) && Number(expiresAt) > now();
  }

  function isSignedIn(request) {
    return (request.headers.cookie || "").split(";").some((cookie) => {
      const [name, value = ""] = cookie.trim().split("=");
      return name === COOKIE && isSession(value);
    });
  }

  function redirect(response, headers = {}) {
    response.writeHead(303, { location: "/admin", "cache-control": "no-store", ...headers });
    response.end();
  }

  function signIn(form, response) {
    if (wrongPasswords.resetAt <= now()) wrongPasswords = { count: 0, resetAt: now() + 60 * 60_000 };
    if (wrongPasswords.count >= MAX_WRONG_PASSWORDS_PER_HOUR) {
      sendPage(response, 429, loginPage("Too many wrong passwords. Try again in an hour."));
      return;
    }
    if (!timingSafeEqual(sign((form.get("password") || "").trim()), sign(secret))) {
      wrongPasswords.count += 1;
      sendPage(response, 401, loginPage("That password isn't right."));
      return;
    }
    redirect(response, {
      "set-cookie": `${COOKIE}=${createSession()}; Path=/admin; Max-Age=${SESSION_MS / 1000}; HttpOnly; Secure; SameSite=Lax`,
    });
  }

  async function showPage(response, rooms, status = 200, message = "") {
    const [loaded, downloadCounts, current, latest, receivedWishes, receivedFeedback, receivedCrashes] = await Promise.all([
      usage.load(),
      downloads(),
      config.load(),
      latestVersion(),
      wishes.load(),
      feedback.load(),
      crashes.load(),
    ]);
    sendPage(response, status, adminPage({
      ...loaded,
      downloads: downloadCounts,
      config: current,
      latest,
      rooms,
      wishes: receivedWishes,
      feedback: receivedFeedback,
      crashes: receivedCrashes,
      message,
    }));
  }

  const numberIn = (form, name, most) => Math.min(most, Math.max(1, Math.trunc(Number(form.get(name))) || 1));

  async function announce(form) {
    const isSent = await config.announce(
      form.get("text") || "", numberIn(form, "days", MAX_ANNOUNCEMENT_DAYS), form.get("wishes") === "1",
    );
    if (!isSent) return "The announcement was not sent. It has to be 1 to 300 characters long.";
  }

  async function renameUser(form) {
    if (!(await usage.rename(form.get("user"), form.get("name") || ""))) {
      return `The name was not changed. It can have up to ${MAX_USER_NAME_LENGTH} characters.`;
    }
  }

  async function setTheme(form) {
    if (!(await config.setTheme(Object.fromEntries(form)))) {
      return "The theme was not changed. Check the name, and pick a last day from today up to 59 days from now.";
    }
  }

  async function setSongOfDay(form) {
    const song = await findSong(form.get("link") || "");
    if (!song) return "The song was not changed. Paste the link of one song from YouTube Music or YouTube.";
    if (!(await config.setSongOfDay(song, form.get("note") || "", form.get("lastDay")))) {
      return "The song was not changed. Pick a last day from today up to 29 days from now, and keep the note under 120 characters.";
    }
  }

  async function addPicks(form) {
    const links = (form.get("links") || "").split(/\s+/).filter(Boolean);
    if (!links.length || links.length > MAX_PICKS) return `No songs were added. Paste 1 to ${MAX_PICKS} links, one on each line.`;
    const songs = await Promise.all(links.map(findSong));
    const wrong = songs.findIndex((song) => !song);
    if (wrong >= 0) return `No songs were added. Link ${wrong + 1} isn't the link of one song from YouTube Music or YouTube.`;
    if (!(await config.addPicks(songs))) return `No songs were added. The list can have up to ${MAX_PICKS} songs.`;
  }

  async function setMaintenance(form) {
    if (!(await config.setMaintenance(form.get("text") || "", numberIn(form, "hours", MAX_MAINTENANCE_HOURS)))) {
      return "The message was not shown. It has to be 1 to 200 characters long.";
    }
  }

  const NO_LATEST_VERSION = "Nothing was changed, because GitHub can't be reached. Try again in a minute.";

  async function setUpdate(form) {
    const latest = await latestVersion();
    if (!latest) return NO_LATEST_VERSION;
    const [notes, when, showFrom] = ["notes", "when", "showFrom"].map((name) => form.get(name) || "");
    if (!(await config.setUpdate(latest.versionCode, { notes, when, showFrom }))) {
      return "The pop-up was not changed. Fill in the date and time if it should appear later, and keep the text under 600 characters.";
    }
  }

  async function setRequired(form) {
    if (form.get("on") !== "1") return void (await config.setRequiredVersion(null));
    const latest = await latestVersion();
    if (!latest) return NO_LATEST_VERSION;
    await config.setRequiredVersion({ versionCode: latest.versionCode, versionName: latest.versionName });
  }

  /**
   * The buttons on the page, which all need the password. Each one returns what went wrong, or nothing when it worked.
   */
  const actions = {
    "/admin/announcement": announce,
    "/admin/announcement/remove": () => config.removeAnnouncement(),
    "/admin/wish/remove": (form) => wishes.remove(form.get("id")),
    "/admin/feedback/remove": (form) => feedback.remove(form.get("id")),
    "/admin/crash/remove": (form) => crashes.remove(form.get("id") || ""),
    "/admin/theme": setTheme,
    "/admin/theme/remove": () => config.removeTheme(),
    "/admin/song": setSongOfDay,
    "/admin/song/remove": () => config.removeSongOfDay(),
    "/admin/picks": addPicks,
    "/admin/picks/remove": (form) => config.removePick(form.get("id")),
    "/admin/picks/up": (form) => config.raisePick(form.get("id")),
    "/admin/maintenance": setMaintenance,
    "/admin/maintenance/remove": () => config.removeMaintenance(),
    "/admin/update": setUpdate,
    "/admin/update/remove": () => config.removeUpdate(),
    "/admin/update/required": setRequired,
    "/admin/user": renameUser,
    "/admin/feature": (form) => config.setFeature(form.get("id"), form.get("on") === "1"),
  };

  async function act(path, form, rooms, response) {
    const problem = await actions[path](form);
    if (typeof problem === "string") await showPage(response, rooms, 400, problem);
    else redirect(response);
  }

  async function serveAdmin(request, path, rooms, response) {
    if (!isReady) {
      sendPage(response, 503, pageOf("<p>Not set up yet. Add the database and a password of at least 8 characters in Render.</p>"));
      return;
    }
    if (request.method === "GET") {
      if (path !== "/admin") redirect(response);
      else if (isSignedIn(request)) await showPage(response, rooms);
      else sendPage(response, 200, loginPage(""));
      return;
    }
    // Browsers say where a form was sent from. Another website must not press the buttons here.
    const from = request.headers["sec-fetch-site"];
    if (request.method !== "POST" || (from && from !== "same-origin")) {
      sendPage(response, 403, pageOf("<p>Open this page directly to make changes.</p>"));
      return;
    }
    const form = new URLSearchParams(await readText(request));
    if (path === "/admin") signIn(form, response);
    else if (!isSignedIn(request)) sendPage(response, 401, loginPage("Please sign in again."));
    else await act(path, form, rooms, response);
  }

  function answer(response, status, value) {
    response.writeHead(status, { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" });
    response.end(value && JSON.stringify(value));
  }

  async function record(request, response) {
    const report = parseReport(await readText(request));
    if (!report) answer(response, 400);
    else if (!usage) answer(response, 503);
    else answer(response, 200, { nextCheckInSeconds: usage.checkIn(report) });
  }

  async function receiveWish(request, response) {
    const wish = parseWish(await readText(request));
    // Only while an announcement asks for them, so that nobody can fill the list at other times.
    const isOpen = redis && (await config.load()).announcement?.wishes === true;
    if (!wish) answer(response, 400);
    else if (!isOpen) answer(response, 403);
    else answer(response, (await wishes.add(wish)) ? 204 : 429);
  }

  async function receive(parse, list, request, response) {
    const message = parse(await readText(request));
    if (!message) answer(response, 400);
    else if (!list) answer(response, 503);
    else answer(response, (await list.add(message)) ? 204 : 429);
  }

  const receivers = {
    "/v1/usage": record,
    "/v1/wish": receiveWish,
    "/v1/feedback": (request, response) => receive(parseFeedback, feedback, request, response),
    "/v1/crash": (request, response) => receive(parseCrash, crashes, request, response),
  };

  return {
    /** Saves what is only in memory so far. */
    flush: async () => usage?.flush(),

    /**
     * Returns the handler for a request, or null when it isn't for this part of the server.
     * [rooms] is how many Listen Together rooms are running and how many people are in them.
     */
    route(request, rawPath, rooms = NO_ROOMS) {
      const path = rawPath.length > 1 ? rawPath.replace(/\/$/, "") : rawPath;
      let handler = null;
      if (request.method === "POST" && Object.hasOwn(receivers, path)) {
        handler = (response) => receivers[path](request, response);
      }
      if (request.method === "GET" && path === "/v1/config") {
        handler = async (response) => answer(response, 200, await config.load());
      }
      if (path === "/admin" || Object.hasOwn(actions, path)) {
        handler = (response) => serveAdmin(request, path, rooms, response);
      }
      if (!handler) return null;

      return async (response) => {
        try {
          await handler(response);
        } catch (error) {
          console.error(`Failed to answer ${path}: ${error.message}`);
          if (response.headersSent) response.end();
          else if (path.startsWith("/v1/")) answer(response, 503);
          else sendPage(response, 503, pageOf("<p>The database can't be reached right now. Try again in a minute.</p>"));
        }
      };
    },
  };
}

module.exports = { createAdmin };
