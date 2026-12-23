"use strict";

const { createHmac, timingSafeEqual } = require("node:crypto");
const { adminPage, loginPage, pageOf } = require("./admin-pages");
const { readText } = require("./body");
const { createConfig } = require("./config");
const { connectDatabase } = require("./database");
const { createDownloads } = require("./downloads");
const { createUsage, parseReport } = require("./usage");
const { createWishes, parseWish } = require("./wishes");

const MIN_PASSWORD_LENGTH = 8;
const MAX_WRONG_PASSWORDS_PER_HOUR = 20;
const COOKIE = "auralis_admin";
const SESSION_MS = 30 * 24 * 60 * 60 * 1000;
const MAX_ANNOUNCEMENT_DAYS = 30;

function sendPage(response, status, html, headers = {}) {
  response.writeHead(status, {
    "content-type": "text/html; charset=utf-8",
    "content-length": Buffer.byteLength(html),
    "cache-control": "no-store",
    "content-security-policy": "default-src 'none'; style-src 'unsafe-inline'; img-src 'self'; form-action 'self'; frame-ancestors 'none'",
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
} = {}) {
  const redis = connectDatabase(database);
  const usage = redis && createUsage({ redis, now });
  const wishes = redis && createWishes({ redis, now });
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

  async function showPage(response, status = 200, message = "") {
    const [loaded, downloadCounts, current, received] = await Promise.all([
      usage.load(),
      downloads(),
      config.load(),
      wishes.load(),
    ]);
    sendPage(response, status, adminPage({
      ...loaded, downloads: downloadCounts, config: current, wishes: received, message,
    }));
  }

  async function announce(form, response) {
    const days = Math.min(MAX_ANNOUNCEMENT_DAYS, Math.max(1, Math.trunc(Number(form.get("days"))) || 1));
    if (await config.announce(form.get("text") || "", days, form.get("wishes") === "1")) redirect(response);
    else await showPage(response, 400, "The announcement was not sent. It has to be 1 to 300 characters long.");
  }

  async function setTheme(form, response) {
    if (await config.setTheme(Object.fromEntries(form))) redirect(response);
    else await showPage(response, 400, "The theme was not changed. Check the name, and pick a last day from today up to 60 days from now.");
  }

  /** Each of these changes what every phone shows, so they all need the password. */
  const actions = {
    "/admin/announcement": announce,
    "/admin/announcement/remove": async (form, response) => {
      await config.removeAnnouncement();
      redirect(response);
    },
    "/admin/wish/remove": async (form, response) => {
      await wishes.remove(form.get("id"));
      redirect(response);
    },
    "/admin/theme": setTheme,
    "/admin/theme/remove": async (form, response) => {
      await config.removeTheme();
      redirect(response);
    },
    "/admin/feature": async (form, response) => {
      await config.setFeature(form.get("id"), form.get("on") === "1");
      redirect(response);
    },
  };

  async function serveAdmin(request, path, response) {
    if (!isReady) {
      sendPage(response, 503, pageOf("<p>Not set up yet. Add the database and a password of at least 8 characters in Render.</p>"));
      return;
    }
    if (request.method === "GET") {
      if (path !== "/admin") redirect(response);
      else if (isSignedIn(request)) await showPage(response);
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
    else await actions[path](form, response);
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

  return {
    /** Saves what is only in memory so far. */
    flush: async () => usage?.flush(),

    /** Returns the handler for a request, or null when it isn't for this part of the server. */
    route(request, rawPath) {
      const path = rawPath.length > 1 ? rawPath.replace(/\/$/, "") : rawPath;
      let handler = null;
      if (request.method === "POST" && path === "/v1/usage") handler = (response) => record(request, response);
      if (request.method === "POST" && path === "/v1/wish") handler = (response) => receiveWish(request, response);
      if (request.method === "GET" && path === "/v1/config") {
        handler = async (response) => answer(response, 200, await config.load());
      }
      if (path === "/admin" || Object.hasOwn(actions, path)) {
        handler = (response) => serveAdmin(request, path, response);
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
