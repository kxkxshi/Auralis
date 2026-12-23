"use strict";

const { createHmac, timingSafeEqual } = require("node:crypto");
const { createDownloads } = require("./downloads");

const REPORT_PATH = /^\/v1\/usage\/?$/;
const PAGE_PATH = /^\/admin\/?$/;
const PHONE_ID = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;

// Days start at midnight in India, where the owner lives.
const TIME_ZONE = "Asia/Kolkata";
const DAY_MS = 24 * 60 * 60 * 1000;
const CHART_DAYS = 30;
const KEEP_SECONDS = 60 * 24 * 60 * 60;
const MAX_LISTENED_SECONDS = 10 * 365 * 24 * 60 * 60;
const MAX_ROWS = 500;

const FIRST_SEEN = "users:first-seen";
const LAST_SEEN = "users:last-seen";
const LISTENED = "users:listened-seconds";

const MIN_PASSWORD_LENGTH = 8;
const MAX_WRONG_PASSWORDS_PER_HOUR = 50;
const MAX_BODY_BYTES = 1024;
const COOKIE = "auralis_admin";

const dayFormat = new Intl.DateTimeFormat("en-CA", { timeZone: TIME_ZONE });
const labelFormat = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", day: "numeric", month: "short" });

/** The last [count] days as YYYY-MM-DD, oldest first. */
function lastDays(count, now) {
  return Array.from({ length: count }, (_, i) => dayFormat.format(now - (count - 1 - i) * DAY_MS));
}

const keyOf = (day) => `active:${day}`;
const count = (number, noun) => `${number} ${noun}${number === 1 ? "" : "s"}`;
const labelOf = (day) => labelFormat.format(new Date(`${day}T00:00:00Z`));

async function readText(request) {
  const chunks = [];
  let size = 0;
  for await (const chunk of request) {
    size += chunk.length;
    if (size > MAX_BODY_BYTES) return "";
    chunks.push(chunk);
  }
  return Buffer.concat(chunks).toString("utf8");
}

/** Returns null for anything but a random phone id and the seconds that phone has listened so far. */
function parseReport(text) {
  try {
    const { id, listenedSeconds } = JSON.parse(text);
    const isValid =
      typeof id === "string" && PHONE_ID.test(id) &&
      Number.isInteger(listenedSeconds) && listenedSeconds >= 0 && listenedSeconds <= MAX_LISTENED_SECONDS;
    return isValid ? { id, listenedSeconds } : null;
  } catch {
    return null;
  }
}

function formatDuration(seconds) {
  const minutes = Math.floor(seconds / 60);
  const hours = Math.floor(minutes / 60);
  return hours ? `${hours} h ${minutes % 60} min` : `${minutes} min`;
}

/** Turns Redis's flat [key, value, key, value] answer into pairs. */
function pairsOf(flat) {
  return Array.from({ length: flat.length / 2 }, (_, i) => [flat[2 * i], Number(flat[2 * i + 1])]);
}

function pageOf(body) {
  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex">
<meta name="theme-color" content="#0D0A0C">
<link rel="icon" href="/Auralis.png">
<title>Auralis admin</title>
<style>
* { box-sizing: border-box; }
body {
  margin: 0 auto; max-width: 640px; min-height: 100vh; padding: 32px 16px;
  background: #0D0A0C; color: #EAE0E3; font: 16px/1.5 Raleway, system-ui, sans-serif;
}
h1 { margin: 0 0 24px; font-size: 24px; line-height: 1.3; }
h2 { margin: 0 0 4px; font-size: 16px; }
p { margin: 0; color: #D4C2C7; }
.card { background: #1A1417; border: 1px solid #4A383C; border-radius: 16px; padding: 16px; }
.tiles { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin-bottom: 12px; }
.tiles .card { padding: 12px; }
.tiles p { font-size: 13px; white-space: nowrap; }
.tiles strong { display: block; font-size: 32px; line-height: 1.2; font-weight: 600; }
.totals { grid-template-columns: repeat(2, 1fr); }
.wide { grid-column: 1 / -1; }
.card + .card h2 { margin-bottom: 8px; }
.section { margin-bottom: 12px; }
.chart { display: flex; height: 160px; margin-top: 40px; border-bottom: 1px solid #4A383C; }
.day { position: relative; flex: 1; display: flex; align-items: flex-end; padding: 0 1px; outline: none; }
.bar { width: 100%; background: #B58530; border-radius: 4px 4px 0 0; }
.day:hover .bar, .day:focus .bar { background: #E8C17A; }
.tip {
  display: none; position: absolute; bottom: calc(100% + 4px); left: 50%; transform: translateX(-50%);
  padding: 4px 8px; border-radius: 8px; background: #382D32; font-size: 13px; white-space: nowrap; pointer-events: none;
}
.day:hover .tip, .day:focus .tip { display: block; }
.day:nth-child(-n+5) .tip { left: 0; transform: none; }
.day:nth-last-child(-n+5) .tip { left: auto; right: 0; transform: none; }
.axis { display: flex; justify-content: space-between; margin-top: 4px; font-size: 13px; color: #D4C2C7; }
details { margin-top: 16px; }
summary { cursor: pointer; color: #E8C17A; padding: 8px 0; }
table { width: 100%; border-collapse: collapse; font-variant-numeric: tabular-nums; }
th, td { padding: 6px 0; border-bottom: 1px solid #2C2327; text-align: left; font-weight: 400; }
td { text-align: right; }
thead th { color: #D4C2C7; font-size: 13px; }
th + th { text-align: right; }
.note { margin-top: 16px; font-size: 13px; }
form { display: grid; gap: 12px; max-width: 360px; }
input, button { width: 100%; padding: 14px 16px; border-radius: 12px; font: inherit; }
input { background: #1A1417; color: inherit; border: 1px solid #A38B8E; }
button { background: #E8C17A; color: #271900; border: 0; font-weight: 700; }
</style>
</head>
<body>
<h1>Auralis admin</h1>
${body}
</body>
</html>
`;
}

function loginPage(message) {
  return pageOf(`<form method="post" action="/admin">
<label for="password">Password</label>
<input id="password" name="password" type="password" autocomplete="current-password" required autofocus>
<button>Open admin page</button>
<p role="alert">${message}</p>
</form>`);
}

function chartOf(days) {
  const most = Math.max(...days.map((day) => day.users));
  const bars = days
    .map(({ day, users }) => {
      const text = `${labelOf(day)}: ${count(users, "user")}`;
      return `<div class="day" tabindex="0" aria-label="${text}"><div class="bar" style="height:${(users / Math.max(1, most)) * 100}%"></div><span class="tip">${text}</span></div>`;
    })
    .join("");
  const rows = days
    .toReversed()
    .map(({ day, users }) => `<tr><th scope="row">${labelOf(day)}</th><td>${users}</td></tr>`)
    .join("");
  return `<div class="card section">
<h2>Active users each day</h2>
<p>Highest day: ${most}</p>
<div class="chart">${bars}</div>
<div class="axis"><span>${labelOf(days[0].day)}</span><span>Today</span></div>
<details><summary>Show as a table</summary><table>${rows}</table></details>
</div>`;
}

function usersOf(users, today) {
  if (!users.length) return '<div class="card"><h2>Listening time by user</h2><p>No users yet.</p></div>';
  const rows = users
    .toSorted((a, b) => b.listenedSeconds - a.listenedSeconds || a.number - b.number)
    .slice(0, MAX_ROWS)
    .map(({ number, listenedSeconds, lastDay }) =>
      `<tr><th scope="row">User ${number}</th><td>${formatDuration(listenedSeconds)}</td><td>${lastDay === today ? "Today" : labelOf(lastDay)}</td></tr>`)
    .join("");
  const more = users.length > MAX_ROWS ? `<p class="note">Showing the ${MAX_ROWS} who listened most.</p>` : "";
  return `<div class="card">
<h2>Listening time by user</h2>
<table><thead><tr><th scope="col">User</th><th scope="col">Listened</th><th scope="col">Last active</th></tr></thead><tbody>${rows}</tbody></table>
${more}</div>`;
}

function adminPage({ days, users, downloads }) {
  const activeSince = (day) => users.filter((user) => user.lastDay >= day).length;
  const listened = users.reduce((sum, user) => sum + user.listenedSeconds, 0);
  return pageOf(`<div class="tiles totals">
<div class="card"><p>Downloads</p><strong>${downloads ? downloads.counted : "–"}</strong><p>${downloads ? `(${downloads.total} in total)` : "GitHub can't be reached"}</p></div>
<div class="card"><p>Users so far</p><strong>${users.length}</strong><p>on version 1.2 or newer</p></div>
<div class="card wide"><p>Total listening time, all users</p><strong>${formatDuration(listened)}</strong></div>
</div>
<div class="tiles">
<div class="card"><p>Active today</p><strong>${days.at(-1).users}</strong></div>
<div class="card"><p>Last 7 days</p><strong>${activeSince(days.at(-7).day)}</strong></div>
<div class="card"><p>Last 30 days</p><strong>${activeSince(days[0].day)}</strong></div>
</div>
${chartOf(days)}
${usersOf(users, days.at(-1).day)}
<p class="note">Each user is one phone with anonymous usage stats turned on. Reinstalling the app starts a new user. Phones report at most once an hour, so listening time can lag behind. Days start at midnight, India time.</p>`);
}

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
 * Records which phones use the app and how long they listen. A phone is only known by a random id
 * that it made itself, and the admin page numbers the phones instead of showing the ids.
 */
function createStats({
  url = process.env.UPSTASH_REDIS_REST_URL,
  token = process.env.UPSTASH_REDIS_REST_TOKEN,
  password = process.env.STATS_PASSWORD,
  now = Date.now,
  downloads = createDownloads({ now }),
} = {}) {
  const canRecord = Boolean(url && token);
  const canShow = canRecord && (password?.length ?? 0) >= MIN_PASSWORD_LENGTH;
  // Includes the token, so that guessing passwords needs the form, which limits the guesses.
  const sign = (value) => createHmac("sha256", `${token}\n${password}`).update(value).digest();
  const session = canShow ? sign("session").toString("base64url") : null;
  let wrongPasswords = { count: 0, resetAt: 0 };

  async function redis(commands) {
    const response = await fetch(`${url.trim().replace(/\/+$/, "")}/pipeline`, {
      method: "POST",
      headers: { authorization: `Bearer ${token.trim()}`, "content-type": "application/json" },
      body: JSON.stringify(commands),
      signal: AbortSignal.timeout(10_000),
    });
    if (!response.ok) throw new Error(`The database answered ${response.status}`);
    const results = await response.json();
    const failed = results.find((result) => result.error);
    if (failed) throw new Error(failed.error);
    return results.map((result) => result.result);
  }

  /** Returns the HTTP status for a phone's report. */
  async function record(request) {
    const report = parseReport(await readText(request));
    if (!report) return 400;
    if (!canRecord) return 503;
    const { id, listenedSeconds } = report;
    const key = keyOf(dayFormat.format(now()));
    // The phone sends its total, so a report that arrives twice changes nothing.
    await redis([
      ["SADD", key, id],
      ["EXPIRE", key, KEEP_SECONDS],
      ["ZADD", FIRST_SEEN, "NX", now(), id],
      ["ZADD", LAST_SEEN, now(), id],
      ["HSET", LISTENED, id, listenedSeconds],
    ]);
    return 204;
  }

  async function load() {
    const days = lastDays(CHART_DAYS, now());
    const [[firstSeen, lastSeen, listened, ...daily], downloadCounts] = await Promise.all([
      redis([
        ["ZRANGE", FIRST_SEEN, 0, -1],
        ["ZRANGE", LAST_SEEN, 0, -1, "WITHSCORES"],
        ["HGETALL", LISTENED],
        ...days.map((day) => ["SCARD", keyOf(day)]),
      ]),
      downloads(),
    ]);
    const lastSeenById = new Map(pairsOf(lastSeen));
    const listenedById = new Map(pairsOf(listened || []));
    return {
      days: days.map((day, i) => ({ day, users: daily[i] })),
      // Phones are numbered in the order they first appeared, so a number never changes.
      users: firstSeen.map((id, i) => ({
        number: i + 1,
        listenedSeconds: listenedById.get(id) || 0,
        lastDay: dayFormat.format(lastSeenById.get(id)),
      })),
      downloads: downloadCounts,
    };
  }

  function isSignedIn(request) {
    const cookies = (request.headers.cookie || "").split(";").map((cookie) => cookie.trim());
    return cookies.some((cookie) => {
      const [name, value = ""] = cookie.split("=");
      return name === COOKIE && timingSafeEqual(sign(value), sign(session));
    });
  }

  async function signIn(request, response) {
    const given = new URLSearchParams(await readText(request)).get("password") || "";
    if (wrongPasswords.resetAt <= now()) wrongPasswords = { count: 0, resetAt: now() + 60 * 60_000 };
    if (wrongPasswords.count >= MAX_WRONG_PASSWORDS_PER_HOUR) {
      sendPage(response, 429, loginPage("Too many wrong passwords. Try again in an hour."));
      return;
    }
    if (!timingSafeEqual(sign(given.trim()), sign(password.trim()))) {
      wrongPasswords.count += 1;
      sendPage(response, 401, loginPage("That password isn't right."));
      return;
    }
    response.writeHead(303, {
      location: "/admin",
      "cache-control": "no-store",
      "set-cookie": `${COOKIE}=${session}; Path=/admin; Max-Age=31536000; HttpOnly; Secure; SameSite=Lax`,
    });
    response.end();
  }

  return {
    isReport: (request, path) => request.method === "POST" && REPORT_PATH.test(path),
    isPage: (request, path) => ["GET", "POST"].includes(request.method) && PAGE_PATH.test(path),

    async record(request) {
      try {
        return await record(request);
      } catch (error) {
        console.error(`Failed to record usage: ${error.message}`);
        return 503;
      }
    },

    async servePage(request, response) {
      try {
        if (!canShow) {
          sendPage(response, 503, pageOf("<p>Not set up yet. Add the database and a password of at least 8 characters in Render.</p>"));
        } else if (request.method === "POST") {
          await signIn(request, response);
        } else if (!isSignedIn(request)) {
          sendPage(response, 200, loginPage(""));
        } else {
          sendPage(response, 200, adminPage(await load()));
        }
      } catch (error) {
        console.error(`Failed to show the admin page: ${error.message}`);
        if (!response.headersSent) {
          sendPage(response, 503, pageOf("<p>The numbers can't be loaded right now. Try again in a minute.</p>"));
        }
      }
    },
  };
}

module.exports = { createStats };
