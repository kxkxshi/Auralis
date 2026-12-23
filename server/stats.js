"use strict";

const { createHmac, timingSafeEqual } = require("node:crypto");

const PING_PATH = /^\/v1\/active\/?$/;
const PAGE_PATH = /^\/stats\/?$/;
const PHONE_ID = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;

// Days start at midnight in India, where the owner lives.
const TIME_ZONE = "Asia/Kolkata";
const DAY_MS = 24 * 60 * 60 * 1000;
const CHART_DAYS = 30;
const KEEP_SECONDS = 60 * 24 * 60 * 60;

const MIN_PASSWORD_LENGTH = 8;
const MAX_WRONG_PASSWORDS_PER_HOUR = 50;
const MAX_BODY_BYTES = 1024;
const COOKIE = "auralis_stats";

const dayFormat = new Intl.DateTimeFormat("en-CA", { timeZone: TIME_ZONE });
const labelFormat = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", day: "numeric", month: "short" });

/** The last [count] days as YYYY-MM-DD, oldest first. */
function lastDays(count, now) {
  return Array.from({ length: count }, (_, i) => dayFormat.format(now - (count - 1 - i) * DAY_MS));
}

const keyOf = (day) => `active:${day}`;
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

function parsePhoneId(text) {
  try {
    const { id } = JSON.parse(text);
    return typeof id === "string" && PHONE_ID.test(id) ? id : null;
  } catch {
    return null;
  }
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
<title>Auralis active users</title>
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
.tiles strong { display: block; font-size: 36px; line-height: 1.2; font-weight: 600; }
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
.note { margin-top: 16px; font-size: 13px; }
form { display: grid; gap: 12px; max-width: 360px; }
input, button { width: 100%; padding: 14px 16px; border-radius: 12px; font: inherit; }
input { background: #1A1417; color: inherit; border: 1px solid #A38B8E; }
button { background: #E8C17A; color: #271900; border: 0; font-weight: 700; }
</style>
</head>
<body>
<h1>Auralis active users</h1>
${body}
</body>
</html>
`;
}

function loginPage(message) {
  return pageOf(`<form method="post" action="/stats">
<label for="password">Password</label>
<input id="password" name="password" type="password" autocomplete="current-password" required autofocus>
<button>Show my users</button>
<p role="alert">${message}</p>
</form>`);
}

function statsPage({ days, today, week, month }) {
  const most = Math.max(1, ...days.map((day) => day.users));
  const bars = days
    .map(({ day, users }) => {
      const text = `${labelOf(day)}: ${users} ${users === 1 ? "user" : "users"}`;
      return `<div class="day" tabindex="0" aria-label="${text}"><div class="bar" style="height:${(users / most) * 100}%"></div><span class="tip">${text}</span></div>`;
    })
    .join("");
  const rows = days
    .toReversed()
    .map(({ day, users }) => `<tr><th scope="row">${labelOf(day)}</th><td>${users}</td></tr>`)
    .join("");
  return pageOf(`<div class="tiles">
<div class="card"><p>Today</p><strong>${today}</strong></div>
<div class="card"><p>Last 7 days</p><strong>${week}</strong></div>
<div class="card"><p>Last 30 days</p><strong>${month}</strong></div>
</div>
<div class="card">
<h2>Users each day</h2>
<p>Highest day: ${Math.max(...days.map((day) => day.users))}</p>
<div class="chart">${bars}</div>
<div class="axis"><span>${labelOf(days[0].day)}</span><span>Today</span></div>
<details><summary>Show as a table</summary><table>${rows}</table></details>
</div>
<p class="note">Counts phones that opened Auralis 1.2 or newer with the anonymous count turned on. Someone who opens it on several days counts once in the 7 and 30 day totals. Days start at midnight, India time.</p>`);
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
 * Counts how many phones open the app. Each phone sends a random id once a day. Redis folds the
 * ids into a HyperLogLog per day, which can be counted but doesn't contain the ids themselves.
 */
function createStats({
  url = process.env.UPSTASH_REDIS_REST_URL,
  token = process.env.UPSTASH_REDIS_REST_TOKEN,
  password = process.env.STATS_PASSWORD,
  now = Date.now,
} = {}) {
  const canCount = Boolean(url && token);
  const canShow = canCount && (password?.length ?? 0) >= MIN_PASSWORD_LENGTH;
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

  /** Returns the HTTP status for a phone's daily message. */
  async function count(request) {
    const id = parsePhoneId(await readText(request));
    if (!id) return 400;
    if (!canCount) return 503;
    const key = keyOf(dayFormat.format(now()));
    await redis([["PFADD", key, id], ["EXPIRE", key, KEEP_SECONDS]]);
    return 204;
  }

  async function load() {
    const days = lastDays(CHART_DAYS, now());
    const keys = days.map(keyOf);
    const [week, month, ...daily] = await redis([
      ["PFCOUNT", ...keys.slice(-7)],
      ["PFCOUNT", ...keys],
      ...keys.map((key) => ["PFCOUNT", key]),
    ]);
    return { days: days.map((day, i) => ({ day, users: daily[i] })), today: daily.at(-1), week, month };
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
      location: "/stats",
      "cache-control": "no-store",
      "set-cookie": `${COOKIE}=${session}; Path=/stats; Max-Age=31536000; HttpOnly; Secure; SameSite=Lax`,
    });
    response.end();
  }

  return {
    isPing: (request, path) => request.method === "POST" && PING_PATH.test(path),
    isPage: (request, path) => ["GET", "POST"].includes(request.method) && PAGE_PATH.test(path),

    async count(request) {
      try {
        return await count(request);
      } catch (error) {
        console.error(`Failed to count a user: ${error.message}`);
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
          sendPage(response, 200, statsPage(await load()));
        }
      } catch (error) {
        console.error(`Failed to show the active users: ${error.message}`);
        if (!response.headersSent) {
          sendPage(response, 503, pageOf("<p>The numbers can't be loaded right now. Try again in a minute.</p>"));
        }
      }
    },
  };
}

module.exports = { createStats };
