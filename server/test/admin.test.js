"use strict";

const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");
const http = require("node:http");
const { after, before, beforeEach, test } = require("node:test");
const WebSocket = require("ws");
const { createAdmin } = require("../admin");
const { createTogetherServer } = require("../index");

const PASSWORD = "correct horse";
const TOKEN = "database-token";

const NORMAL_CONFIG = {
  announcement: null, disabledFeatures: [], theme: null, songOfDay: null, picks: [], maintenance: null, update: null, requiredVersion: null,
};
const SONGS = {
  first: { id: "aaaaaaaaaaa", title: "First & best", artist: "Someone" },
  second: { id: "bbbbbbbbbbb", title: "Second", artist: "Someone" },
  third: { id: "ccccccccccc", title: "", artist: "" },
};
const LATEST = { versionCode: 4, versionName: "1.3", notes: "Something new" };

const servers = [];
const values = new Map();
let commandCount = 0;
let databaseUrl;
let clock;

const entryOf = (key) => {
  if (!values.has(key)) values.set(key, new Map());
  return values.get(key);
};

/** The few Redis commands the server uses. Each key holds a Map of members to scores or values. */
const COMMANDS = {
  SADD: (key, ...members) => {
    const before = entryOf(key).size;
    for (const member of members) entryOf(key).set(member, 0);
    return entryOf(key).size - before;
  },
  SCARD: (key) => entryOf(key).size,
  EXPIRE: () => 1,
  ZADD: (key, option, ...pairs) => {
    assert.equal(option, "NX");
    for (let i = 0; i < pairs.length; i += 2) {
      if (!entryOf(key).has(pairs[i + 1])) entryOf(key).set(pairs[i + 1], pairs[i]);
    }
    return 1;
  },
  ZRANGE: (key) => [...entryOf(key)].sort((a, b) => a[1] - b[1]).map(([member]) => member),
  HSET: (key, ...pairs) => {
    for (let i = 0; i < pairs.length; i += 2) entryOf(key).set(String(pairs[i]), pairs[i + 1]);
    return 1;
  },
  HINCRBY: (key, field, amount) => {
    const total = (entryOf(key).get(String(field)) || 0) + amount;
    entryOf(key).set(String(field), total);
    return total;
  },
  HGETALL: (key) => [...entryOf(key)].flatMap(([field, value]) => [field, String(value)]),
  HGET: (key, field) => entryOf(key).get(field) ?? null,
  HLEN: (key) => entryOf(key).size,
  HDEL: (key, field) => Number(entryOf(key).delete(field)),
  SET: (key, value) => entryOf(key).set("value", value) && "OK",
  GET: (key) => entryOf(key).get("value") ?? null,
  LPUSH: (key, value) => values.set(key, new Map([[value, 0], ...entryOf(key)])) && 1,
  LTRIM: () => "OK",
  LRANGE: (key) => [...entryOf(key).keys()],
  LREM: (key, amount, value) => Number(entryOf(key).delete(value)),
};

/** Set to a function that says whether the database fails for these commands. */
let isBroken = () => false;

const database = http.createServer(async (request, response) => {
  let body = "";
  for await (const chunk of request) body += chunk;
  if (request.url !== "/pipeline" || request.headers.authorization !== `Bearer ${TOKEN}`) {
    response.writeHead(401).end("{}");
    return;
  }
  if (isBroken(JSON.parse(body))) {
    response.writeHead(500).end("{}");
    return;
  }
  response.end(JSON.stringify(JSON.parse(body).map(([name, ...args]) => {
    commandCount += 1;
    return { result: COMMANDS[name](...args) };
  })));
});

async function start(options) {
  const admin = createAdmin({
    now: () => clock,
    downloads: async () => ({ counted: 5, total: 18 }),
    latestVersion: async () => LATEST,
    findSong: async (link) => SONGS[link] ?? null,
    ...options,
  });
  const service = createTogetherServer({ admin });
  await new Promise((resolve) => service.httpServer.listen(0, "127.0.0.1", resolve));
  servers.push({ admin, close: () => service.close() });
  return `http://127.0.0.1:${service.httpServer.address().port}`;
}

const startReady = () => start({ database: { url: databaseUrl, token: TOKEN }, password: PASSWORD });

const report = (baseUrl, id, listenedSeconds = 0, version = "1.2", name = undefined) =>
  fetch(`${baseUrl}/v1/usage`, { method: "POST", body: JSON.stringify({ id, listenedSeconds, version, name }) })
    .then((response) => response.status);

const signIn = (baseUrl, password) =>
  fetch(`${baseUrl}/admin`, { method: "POST", body: new URLSearchParams({ password }), redirect: "manual" });

const cookieFor = async (baseUrl) => (await signIn(baseUrl, PASSWORD)).headers.get("set-cookie").split(";")[0];

async function readPage(baseUrl) {
  const cookie = await cookieFor(baseUrl);
  return (await fetch(`${baseUrl}/admin`, { headers: { cookie } })).text();
}

const readConfig = async (baseUrl) => (await fetch(`${baseUrl}/v1/config`)).json();

const post = (baseUrl, path, form, headers) =>
  fetch(baseUrl + path, { method: "POST", body: new URLSearchParams(form), headers, redirect: "manual" })
    .then((response) => response.status);

const tilesOf = (html) => [...html.matchAll(/<strong>([^<]+)<\/strong>/g)].map((match) => match[1]);
const usersOf = (html) =>
  [...html.matchAll(/<summary>([^<]+)<\/summary>(?:(?!<\/th>).)*<\/th><td>([^<]+)<\/td><td>([^<]+)</gs)].map((match) => match.slice(1));

before(async () => {
  await new Promise((resolve) => database.listen(0, "127.0.0.1", resolve));
  databaseUrl = `http://127.0.0.1:${database.address().port}`;
});

beforeEach(() => {
  values.clear();
  isBroken = () => false;
  clock = Date.parse("2026-12-23T06:00:00Z");
});

after(async () => {
  for (const service of servers) await service.close();
  database.closeAllConnections();
  database.close();
});

test("the page adds up downloads, users and listening time", async () => {
  const baseUrl = await startReady();
  const [first, second, third] = [randomUUID(), randomUUID(), randomUUID()];
  const now = clock;
  clock = now - 20 * 24 * 60 * 60 * 1000;
  assert.equal(await report(baseUrl, first, 30), 200);
  clock = now - 2 * 24 * 60 * 60 * 1000;
  assert.equal(await report(baseUrl, second, 600), 200);
  assert.equal(await report(baseUrl, third, 90 * 60), 200);
  clock = now;
  // A phone sends its running total, so this replaces the 600 seconds.
  assert.equal(await report(baseUrl, second, 1200), 200);
  assert.equal(await report(baseUrl, second, 1200), 200);

  const html = await readPage(baseUrl);
  assert.deepEqual(tilesOf(html), ["5", "3", "1", "1 h 50 min", "1", "2", "3"]);
  assert.ok(html.includes("(18 in total)"));
  assert.deepEqual(usersOf(html), [
    ["User 3", "1 h 30 min", "21 Dec"],
    ["User 2", "20 min", "Today"],
    ["User 1", "0 min", "3 Dec"],
  ]);
  assert.ok(![first, second, third].some((id) => html.includes(id)));
});

test("a user can be renamed, and keeps the name after more check-ins", async () => {
  const baseUrl = await startReady();
  const [first, second] = [randomUUID(), randomUUID()];
  await report(baseUrl, first, 60);
  clock += 1000;
  await report(baseUrl, second, 120);
  const headers = { cookie: await cookieFor(baseUrl) };
  const names = async () => usersOf(await readPage(baseUrl)).map(([name]) => name);
  const keyOfUser = (html, number) => html.match(new RegExp(`name="user" value="([^"]+)">\\s*<input name="name" value="[^"]*" placeholder="User ${number}"`))[1];
  const user = keyOfUser(await readPage(baseUrl), 1);
  const rename = (name, key = user) => post(baseUrl, "/admin/user", { user: key, name }, headers);

  assert.equal(await rename("  Asha   <3 "), 303);
  assert.deepEqual(await names(), ["User 2", "Asha &#60;3"]);
  clock += 5 * 60_000;
  await report(baseUrl, first, 600);
  const html = await readPage(baseUrl);
  assert.deepEqual(await names(), ["Asha &#60;3", "User 2"]);
  assert.ok(html.includes("<small>User 1</small>") && !html.includes(first));

  assert.equal(await rename("x".repeat(31)), 400);
  assert.equal(await rename("Ravi", "unknown"), 400);
  assert.deepEqual(await names(), ["Asha &#60;3", "User 2"]);
  assert.equal(await rename(" "), 303);
  assert.deepEqual(await names(), ["User 1", "User 2"]);
});

test("a user shows with the name given in the app, unless the owner chose another", async () => {
  const baseUrl = await startReady();
  const id = randomUUID();
  const headers = { cookie: await cookieFor(baseUrl) };
  const names = async () => usersOf(await readPage(baseUrl)).map(([name]) => name);
  const rename = async (name) => {
    const [, user] = (await readPage(baseUrl)).match(/name="user" value="([^"]+)"/);
    return post(baseUrl, "/admin/user", { user, name }, headers);
  };

  assert.equal(await report(baseUrl, id, 60, "1.4", " Asha |  <3 "), 200);
  assert.deepEqual(await names(), ["Asha | &#60;3"]);
  assert.ok((await readPage(baseUrl)).includes("<small>User 1</small>"));
  await rename("Cousin");
  assert.deepEqual(await names(), ["Cousin"]);
  await rename("");
  assert.deepEqual(await names(), ["Asha | &#60;3"]);

  assert.equal(await report(baseUrl, id, 60, "1.4", "x".repeat(31)), 400);
  assert.equal(await report(baseUrl, id, 60, "1.4", 5), 400);
  // Someone who removes the name in the app is a number again.
  assert.equal(await report(baseUrl, id, 60, "1.4"), 200);
  assert.deepEqual(await names(), ["User 1"]);
});

test("the page works before anyone has reported", async () => {
  const html = await readPage(await startReady());
  assert.deepEqual(tilesOf(html), ["5", "0", "0", "0 min", "0", "0", "0"]);
});

test("a day starts at midnight in India", async () => {
  const baseUrl = await startReady();
  clock = Date.parse("2026-12-22T18:29:00Z");
  await report(baseUrl, randomUUID());
  clock = Date.parse("2026-12-22T18:31:00Z");
  await report(baseUrl, randomUUID());
  await readPage(baseUrl);
  const days = [...values.keys()].filter((key) => key.startsWith("active:") && values.get(key).size);
  assert.deepEqual(days, ["active:2026-12-22", "active:2026-12-23"]);
});

test("anything but a random phone id and a listening time is refused", async () => {
  const baseUrl = await startReady();
  const id = randomUUID();
  const reports = [
    { id: "pradeep", listenedSeconds: 1, version: "1.2" },
    { id, version: "1.2" },
    { id, listenedSeconds: 1 },
    { id, listenedSeconds: 1, version: "<b>" },
    ...[-1, 1.5, "60", 1e12].map((listenedSeconds) => ({ id, listenedSeconds, version: "1.2" })),
  ];
  for (const body of ["", "null", "x".repeat(5000), ...reports.map((value) => JSON.stringify(value))]) {
    const response = await fetch(`${baseUrl}/v1/usage`, { method: "POST", body });
    assert.equal(response.status, 400, body.slice(0, 80));
  }
  assert.equal(values.size, 0);
});

test("the numbers need the password", async () => {
  const baseUrl = await startReady();
  for (const headers of [{}, { cookie: "auralis_admin=guess" }, { cookie: "auralis_admin" }]) {
    const html = await (await fetch(`${baseUrl}/admin`, { headers })).text();
    assert.ok(html.includes('type="password"'));
    assert.ok(!html.includes("Active today"));
  }
  const wrong = await signIn(baseUrl, "wrong password");
  assert.equal(wrong.status, 401);
  assert.equal(wrong.headers.get("set-cookie"), null);
});

test("guessing passwords stops being answered", async () => {
  const baseUrl = await startReady();
  for (let i = 0; i < 20; i += 1) assert.equal((await signIn(baseUrl, `guess ${i}`)).status, 401);
  assert.equal((await signIn(baseUrl, PASSWORD)).status, 429);
  clock += 61 * 60_000;
  assert.equal((await signIn(baseUrl, PASSWORD)).status, 303);
});

test("without its settings the server says so and keeps running", async () => {
  const unset = await start({ database: { url: "", token: "" }, password: "" });
  assert.equal(await report(unset, randomUUID()), 503);
  assert.equal((await fetch(`${unset}/admin`)).status, 503);
  const shortPassword = await start({ database: { url: databaseUrl, token: TOKEN }, password: "short" });
  assert.equal((await fetch(`${shortPassword}/admin`)).status, 503);
  const wrongToken = await start({ database: { url: databaseUrl, token: "old" }, password: PASSWORD });
    assert.equal((await fetch(`${wrongToken}/v1/config`)).status, 503);
  assert.equal((await fetch(`${wrongToken}/health`)).status, 200);
  assert.deepEqual(await readConfig(unset), NORMAL_CONFIG);
});

test("an announcement reaches phones until it is removed or runs out", async () => {
  const baseUrl = await startReady();
  const cookie = await cookieFor(baseUrl);
  const text = "Happy <b>New Year</b>! 🎉";
  assert.equal(await post(baseUrl, "/admin/announcement", { text, days: "3" }, { cookie }), 303);
  const { announcement } = await readConfig(baseUrl);
  assert.equal(announcement.text, text);
  const html = await readPage(baseUrl);
  assert.ok(html.includes("Happy &#60;b&#62;New Year"));
  assert.ok(!html.includes("<b>"));

  clock += 3 * 24 * 60 * 60 * 1000;
  assert.equal((await readConfig(baseUrl)).announcement, null);

  await post(baseUrl, "/admin/announcement", { text, days: "3" }, { cookie });
  assert.notEqual((await readConfig(baseUrl)).announcement.id, announcement.id);
  assert.equal(await post(baseUrl, "/admin/announcement/remove", {}, { cookie }), 303);
  assert.equal((await readConfig(baseUrl)).announcement, null);

  for (const bad of ["  ", "x".repeat(301)]) {
    assert.equal(await post(baseUrl, "/admin/announcement", { text: bad, days: "3" }, { cookie }), 400);
  }
});

test("features can be turned off and on, also after a restart", async () => {
  const baseUrl = await startReady();
  const cookie = await cookieFor(baseUrl);
  await post(baseUrl, "/admin/feature", { id: "lyrics", on: "0" }, { cookie });
  await post(baseUrl, "/admin/feature", { id: "together", on: "0" }, { cookie });
  await post(baseUrl, "/admin/feature", { id: "unknown", on: "0" }, { cookie });
  assert.deepEqual((await readConfig(await startReady())).disabledFeatures, ["lyrics", "together"]);
  const switches = [...(await readPage(baseUrl)).matchAll(/aria-checked="(\w+)" aria-label="([^"]+)"/g)];
  assert.deepEqual(switches.filter(([, isOn]) => isOn === "false").map((match) => match[2]), ["Listen Together", "Finding lyrics online"]);
  await post(baseUrl, "/admin/feature", { id: "lyrics", on: "1" }, { cookie });
  assert.deepEqual((await readConfig(baseUrl)).disabledFeatures, ["together"]);
});

test("changes made at the same time are all kept", async () => {
  const baseUrl = await startReady();
  const cookie = await cookieFor(baseUrl);
  const turnOff = (id) => post(baseUrl, "/admin/feature", { id, on: "0" }, { cookie });
  assert.deepEqual(await Promise.all(["chat", "lyrics", "glass"].map(turnOff)), [303, 303, 303]);
  assert.deepEqual((await readConfig(baseUrl)).disabledFeatures.sort(), ["chat", "glass", "lyrics"]);
});

test("changes need the password, a current sign-in and the page itself", async () => {
  const baseUrl = await startReady();
  const cookie = await cookieFor(baseUrl);
  const forged = `auralis_admin=${clock + 1e12}.${cookie.split(".")[1]}`;
  const actions = [
    ["/admin/theme", { id: "christmas", lastDay: "2026-12-26" }],
    ["/admin/theme/remove", {}],
    ["/admin/announcement", { text: "Hi", days: "1" }],
    ["/admin/announcement/remove", {}],
    ["/admin/feature", { id: "lyrics", on: "0" }],
    ["/admin/user", { user: "key", name: "Asha" }],
  ];
  for (const [path, form] of actions) {
    assert.equal(await post(baseUrl, path, form, {}), 401, path);
    assert.equal(await post(baseUrl, path, form, { cookie: forged }), 401, path);
    assert.equal(await post(baseUrl, path, form, { cookie, "sec-fetch-site": "cross-site" }), 403, path);
  }
  clock += 31 * 24 * 60 * 60 * 1000;
  assert.equal(await post(baseUrl, ...actions[0], { cookie }), 401);
  assert.deepEqual(await readConfig(baseUrl), NORMAL_CONFIG);
});

test("the page counts the versions in use", async () => {
  const baseUrl = await startReady();
  for (const version of ["1.2", "1.10", "1.2"]) await report(baseUrl, randomUUID(), 0, version);
  const versions = [...(await readPage(baseUrl)).matchAll(/<th scope="row">(1\.\d+)<\/th><td>(\d+)</g)];
  assert.deepEqual(versions.map((match) => match.slice(1)), [["1.10", "1"], ["1.2", "2"]]);
});

test("a theme dresses phones up until the end of its last day in India", async () => {
  const baseUrl = await startReady();
  const cookie = await cookieFor(baseUrl);
  assert.equal(await post(baseUrl, "/admin/theme", { id: "christmas", lastDay: "2026-12-26" }, { cookie }), 303);
  const { theme } = await readConfig(baseUrl);
  assert.equal(theme.name, "Christmas");
  assert.equal(theme.effect, "snow");
  assert.equal(theme.expiresAtMs, Date.parse("2026-12-26T18:30:00Z"));
  assert.ok((await readPage(baseUrl)).includes("Christmas, up to and including 26 December"));

  clock = theme.expiresAtMs - 1;
  assert.ok((await readConfig(baseUrl)).theme);
  clock += 1;
  assert.equal((await readConfig(baseUrl)).theme, null);
});

test("the date fields end at the last day that the server accepts", async () => {
  const baseUrl = await startReady();
  const cookie = await cookieFor(baseUrl);
  const html = await readPage(baseUrl);
  const setTheme = (lastDay) => post(baseUrl, "/admin/theme", { id: "christmas", lastDay }, { cookie });
  assert.ok(html.includes('min="2026-12-23" max="2027-02-20"'));
  assert.equal(await setTheme("2027-02-20"), 303);
  assert.equal(await setTheme("2027-02-21"), 400);
  const setSong = (lastDay) => post(baseUrl, "/admin/song", { link: "first", lastDay }, { cookie });
  assert.ok(html.includes('min="2026-12-23" max="2027-01-21"'));
  assert.equal(await setSong("2027-01-21"), 303);
  assert.equal(await setSong("2027-01-23"), 400);
});

test("a new theme can be made from the page, and turned off", async () => {
  const baseUrl = await startReady();
  const cookie = await cookieFor(baseUrl);
  const own = {
    name: "Holi", primary: "#ff4081", secondary: "#00bcd4", tertiary: "#ffeb3b", neutral: "#4a148c",
    effect: "sparkles", lastDay: "2026-12-30",
  };
  assert.equal(await post(baseUrl, "/admin/theme", own, { cookie }), 303);
  assert.equal((await readConfig(baseUrl)).theme.neutral, "#4a148c");
  await post(baseUrl, "/admin/theme/remove", {}, { cookie });
  assert.equal((await readConfig(baseUrl)).theme, null);

  const wrong = [
    { name: " " }, { primary: "red" }, { effect: "rain" },
    { lastDay: "2026-12-22" }, { lastDay: "2027-06-01" }, { lastDay: "soon" },
  ];
  for (const values of wrong) {
    assert.equal(await post(baseUrl, "/admin/theme", { ...own, ...values }, { cookie }), 400, JSON.stringify(values));
  }
  assert.equal((await readConfig(baseUrl)).theme, null);
});

test("a user is online until the next check-in is overdue", async () => {
  const baseUrl = await startReady();
  const id = randomUUID();
  const online = async () => tilesOf(await readPage(baseUrl))[2];
  await report(baseUrl, id);
  await report(baseUrl, randomUUID());
  assert.equal(await online(), "2");
  clock += 5 * 60_000;
  await report(baseUrl, id);
  clock += 2 * 60_000;
  assert.equal(await online(), "1");
  clock += 5 * 60_000;
  assert.equal(await online(), "0");
});

test("peak hours count each user once an hour, also across a restart", async () => {
  const [first, second] = [randomUUID(), randomUUID()];
  let baseUrl = await startReady();
  clock = Date.parse("2026-12-22T15:35:00Z"); // 9:05 pm in India
  await report(baseUrl, first);
  await report(baseUrl, second);
  await readPage(baseUrl);
  baseUrl = await startReady();
  clock += 10 * 60_000;
  await report(baseUrl, first);
  clock += 60 * 60_000;
  await report(baseUrl, first);
  clock = Date.parse("2026-12-23T06:00:00Z");
  const html = await readPage(baseUrl);
  assert.ok(html.includes("Busiest from 9 pm to 10 pm"));
  assert.ok(html.includes("9 pm: 2 users"));
  assert.ok(html.includes("10 pm: 1 user<"));
});

test("many check-ins are saved with few commands, and kept while the database is away", async () => {
  const baseUrl = await startReady();
  const service = servers.at(-1);
  commandCount = 0;
  for (let i = 0; i < 50; i += 1) await report(baseUrl, randomUUID(), 60);
  assert.equal(commandCount, 0);

  database.closeAllConnections();
  await new Promise((resolve) => database.close(resolve));
  await assert.rejects(service.admin.flush());
  await new Promise((resolve) => database.listen(new URL(databaseUrl).port, "127.0.0.1", resolve));
  await service.admin.flush();
  assert.equal(commandCount, 9);
  assert.equal(tilesOf(await readPage(baseUrl))[1], "50");
});

test("users count for their hour when the database fails halfway through saving", async () => {
  const baseUrl = await startReady();
  await report(baseUrl, randomUUID());
  isBroken = (commands) => commands.some(([, key]) => key.startsWith("hours:"));
  await assert.rejects(servers.at(-1).admin.flush());
  isBroken = () => false;
  await servers.at(-1).admin.flush();
  assert.deepEqual([...values.get("hours:2026-12-23")], [["11", 1]]);
});

test("wishes arrive while an announcement asks for them", async () => {
  const baseUrl = await startReady();
  const cookie = await cookieFor(baseUrl);
  const send = (wish) =>
    fetch(`${baseUrl}/v1/wish`, { method: "POST", body: JSON.stringify(wish) }).then((response) => response.status);
  const wish = { id: randomUUID(), name: "Asha", text: "Happy birthday <3" };

  await post(baseUrl, "/admin/announcement", { text: "Hello", days: "1" }, { cookie });
  assert.equal(await send(wish), 403);
  await post(baseUrl, "/admin/announcement", { text: "Birthday!", days: "1", wishes: "1" }, { cookie });
  for (const wrong of [{}, { ...wish, text: " " }, { ...wish, text: "x".repeat(201) }, { ...wish, name: "x".repeat(31) }, { ...wish, id: "me" }]) {
    assert.equal(await send(wrong), 400);
  }
  assert.deepEqual([await send(wish), await send(wish), await send(wish), await send(wish)], [204, 204, 204, 429]);
  assert.equal(await send({ id: randomUUID(), name: "", text: "Party!" }), 204);

  const html = await readPage(baseUrl);
  assert.ok(html.includes("Wishes (4)"));
  assert.ok(html.includes("Happy birthday &#60;3"));
  assert.ok(html.includes("Asha") && html.includes("Someone"));
  assert.ok(!html.includes(wish.id));

  const [, id] = /name="id" value="([0-9a-f-]{36})"/.exec(html);
  assert.equal(await post(baseUrl, "/admin/wish/remove", { id }, {}), 401);
  assert.equal(await post(baseUrl, "/admin/wish/remove", { id }, { cookie }), 303);
  assert.ok((await readPage(baseUrl)).includes("Wishes (3)"));
});

const sendJson = (baseUrl, path, value) =>
  fetch(baseUrl + path, { method: "POST", body: JSON.stringify(value) }).then((response) => response.status);

test("the song of the day stays until the end of its last day in India", async () => {
  const baseUrl = await startReady();
  const headers = { cookie: await cookieFor(baseUrl) };
  assert.equal(await post(baseUrl, "/admin/song", { link: "nothing", lastDay: "2026-12-23" }, headers), 400);
  assert.equal(await post(baseUrl, "/admin/song", { link: "first", lastDay: "2026-12-22" }, headers), 400);
  assert.equal(await post(baseUrl, "/admin/song", { link: "first", note: "x".repeat(121), lastDay: "2026-12-23" }, headers), 400);
  assert.equal(await post(baseUrl, "/admin/song", { link: "first", note: " Play it loud ", lastDay: "2026-12-23" }, headers), 303);
  assert.deepEqual((await readConfig(baseUrl)).songOfDay, {
    ...SONGS.first, note: "Play it loud", expiresAtMs: Date.parse("2026-12-24T00:00:00+05:30"),
  });
  assert.ok((await readPage(baseUrl)).includes("First &#38; best by Someone"));
  clock = Date.parse("2026-12-24T00:00:00+05:30");
  assert.equal((await readConfig(baseUrl)).songOfDay, null);
});

test("picks can be added, moved and removed", async () => {
  const baseUrl = await startReady();
  const headers = { cookie: await cookieFor(baseUrl) };
  const picks = async () => (await readConfig(baseUrl)).picks.map((song) => song.id[0]).join("");
  assert.equal(await post(baseUrl, "/admin/picks", { links: "first\r\nnothing" }, headers), 400);
  assert.equal(await post(baseUrl, "/admin/picks", { links: " " }, headers), 400);
  assert.equal(await picks(), "");
  assert.equal(await post(baseUrl, "/admin/picks", { links: "first\r\nsecond\r\n" }, headers), 303);
  assert.equal(await post(baseUrl, "/admin/picks", { links: "second third" }, headers), 303);
  assert.equal(await picks(), "abc");
  assert.equal(await post(baseUrl, "/admin/picks/up", { id: SONGS.third.id }, headers), 303);
  assert.equal(await post(baseUrl, "/admin/picks/up", { id: SONGS.first.id }, headers), 303);
  assert.equal(await picks(), "acb");
  assert.equal(await post(baseUrl, "/admin/picks/remove", { id: SONGS.first.id }, headers), 303);
  assert.equal(await picks(), "cb");
});

test("the list of picks can't grow without end", async () => {
  const baseUrl = await start({
    database: { url: databaseUrl, token: TOKEN },
    password: PASSWORD,
    findSong: async (link) => ({ id: link, title: link, artist: "" }),
  });
  const headers = { cookie: await cookieFor(baseUrl) };
  const links = Array.from({ length: 50 }, (_, i) => `song${i}`);
  assert.equal(await post(baseUrl, "/admin/picks", { links: links.join("\n") }, headers), 303);
  assert.equal(await post(baseUrl, "/admin/picks", { links: "another" }, headers), 400);
  assert.equal((await readConfig(baseUrl)).picks.length, 50);
});

test("a maintenance message goes away by itself or with the button", async () => {
  const baseUrl = await startReady();
  const headers = { cookie: await cookieFor(baseUrl) };
  assert.equal(await post(baseUrl, "/admin/maintenance", { text: " ", hours: 1 }, headers), 400);
  assert.equal(await post(baseUrl, "/admin/maintenance", { text: "We're fixing something", hours: 1 }, headers), 303);
  assert.equal((await readConfig(baseUrl)).maintenance.text, "We're fixing something");
  clock += 60 * 60 * 1000;
  assert.equal((await readConfig(baseUrl)).maintenance, null);
  assert.equal(await post(baseUrl, "/admin/maintenance", { text: "Again", hours: 6 }, headers), 303);
  assert.equal(await post(baseUrl, "/admin/maintenance/remove", {}, headers), 303);
  assert.equal((await readConfig(baseUrl)).maintenance, null);
});

test("the update pop-up can be changed, delayed, hidden and made compulsory", async () => {
  const baseUrl = await startReady();
  const headers = { cookie: await cookieFor(baseUrl) };
  const save = (form) => post(baseUrl, "/admin/update", { notes: "", when: "now", showFrom: "", ...form }, headers);
  assert.ok((await readPage(baseUrl)).includes("Something new</textarea>"));

  assert.equal(await save({ when: "later" }), 400);
  assert.equal(await save({ when: "later", showFrom: "2026-12-25T18:30", notes: "Chat" }), 303);
  assert.deepEqual((await readConfig(baseUrl)).update, {
    versionCode: 4, notes: "Chat", showFromMs: Date.parse("2026-12-25T13:00:00Z"), hidden: false,
  });
  assert.ok((await readPage(baseUrl)).includes('value="2026-12-25T18:30"'));
  assert.equal(await save({ when: "never" }), 303);
  assert.equal((await readConfig(baseUrl)).update.hidden, true);
  assert.equal(await post(baseUrl, "/admin/update/remove", {}, headers), 303);
  assert.equal((await readConfig(baseUrl)).update, null);

  assert.equal(await post(baseUrl, "/admin/update/required", { on: 1 }, headers), 303);
  assert.deepEqual((await readConfig(baseUrl)).requiredVersion, { versionCode: 4, versionName: "1.3" });
  assert.equal(await post(baseUrl, "/admin/update/required", { on: 0 }, headers), 303);
  assert.equal((await readConfig(baseUrl)).requiredVersion, null);
});

test("the update pop-up isn't changed while the latest version is unknown", async () => {
  const baseUrl = await start({
    database: { url: databaseUrl, token: TOKEN }, password: PASSWORD, latestVersion: async () => null,
  });
  const headers = { cookie: await cookieFor(baseUrl) };
  assert.equal(await post(baseUrl, "/admin/update/required", { on: 1 }, headers), 400);
  assert.equal(await post(baseUrl, "/admin/update", { when: "now" }, headers), 400);
  assert.deepEqual(await readConfig(baseUrl), NORMAL_CONFIG);
});

test("feedback arrives on the page, up to five a day from a phone", async () => {
  const baseUrl = await startReady();
  const id = randomUUID();
  const feedback = { id, kind: "idea", name: "<b>Asha</b>", text: "A sleep timer", version: "1.3", model: "Pixel 8" };
  for (const wrong of [{ kind: "spam" }, { text: " " }, { text: "x".repeat(1001) }, { id: "me" }, { model: "x".repeat(61) }]) {
    assert.equal(await sendJson(baseUrl, "/v1/feedback", { ...feedback, ...wrong }), 400);
  }
  for (let i = 0; i < 5; i += 1) assert.equal(await sendJson(baseUrl, "/v1/feedback", feedback), 204);
  assert.equal(await sendJson(baseUrl, "/v1/feedback", feedback), 429);

  const html = await readPage(baseUrl);
  assert.ok(html.includes("Feedback (5)") && html.includes("A sleep timer") && html.includes("version 1.3, Pixel 8"));
  assert.ok(!html.includes("<b>Asha") && !html.includes(id));
  const headers = { cookie: await cookieFor(baseUrl) };
  const messageId = html.match(/feedback\/remove".*?name="id" value="([^"]+)"/s)[1];
  assert.equal(await post(baseUrl, "/admin/feedback/remove", { id: messageId }, headers), 303);
  assert.ok((await readPage(baseUrl)).includes("Feedback (4)"));
});

test("the same crash on two phones is shown once", async () => {
  const baseUrl = await startReady();
  const stackOf = (message, line) => [
    `java.lang.RuntimeException: ${message}`,
    "\tat android.os.Handler.dispatchMessage(Handler.java:1)",
    `Caused by: java.lang.IllegalStateException: ${message}`,
    "\tat java.util.ArrayList.get(ArrayList.java:4)",
    `\tat com.pradeep.auralis.playback.MusicService.onCreate(MusicService.kt:${line})`,
  ].join("\n");
  const crash = (values) =>
    sendJson(baseUrl, "/v1/crash", { id: randomUUID(), version: "1.3", model: "Pixel 8", android: "15", stack: stackOf("one", 1), ...values });
  const statuses = await Promise.all([crash(), crash({ version: "1.4", model: "vivo <V2>", stack: stackOf("two", 2) })]);
  assert.deepEqual(statuses, [204, 204]);
  assert.equal(await crash({ stack: "java.lang.OutOfMemoryError" }), 204);
  assert.equal(await crash({ stack: "" }), 400);
  assert.equal(await crash({ stack: "x".repeat(6001) }), 400);

  const html = await readPage(baseUrl);
  assert.ok(html.includes("Crash reports (2)"));
  assert.ok(html.includes("IllegalStateException in MusicService.onCreate<small>2 times"));
  assert.ok(html.includes("OutOfMemoryError<small>1 time"));
  assert.ok(html.includes("vivo &#60;V2&#62;, Android 15"));
  const headers = { cookie: await cookieFor(baseUrl) };
  const crashId = html.match(/crash\/remove".*?name="id" value="([^"]+)"/s)[1];
  assert.equal(await post(baseUrl, "/admin/crash/remove", { id: crashId }, headers), 303);
  assert.ok((await readPage(baseUrl)).includes("Crash reports (1)"));
});

test("crash reports are limited per phone and in number of different crashes", async () => {
  const baseUrl = await startReady();
  const crash = (id, name) =>
    sendJson(baseUrl, "/v1/crash", { id, version: "1.3", model: "Pixel 8", android: "15", stack: `java.lang.${name}` });
  const phone = randomUUID();
  for (let i = 0; i < 10; i += 1) assert.equal(await crash(phone, "Same"), 204);
  assert.equal(await crash(phone, "Same"), 429);
  for (let i = 0; i < 100; i += 1) {
    clock += 1000;
    assert.equal(await crash(randomUUID(), `Error${i}`), 204);
  }
  const html = await readPage(baseUrl);
  assert.ok(html.includes("Crash reports (100)") && !html.includes(">Same<") && html.includes(">Error0<"));
});

test("the page counts the rooms that are running, without names", async () => {
  const baseUrl = await startReady();
  assert.ok((await readPage(baseUrl)).includes("No rooms are running"));
  const response = await fetch(`${baseUrl}/v1/together/sessions`, {
    method: "POST", body: JSON.stringify({ hostDisplayName: "Asha", settings: {} }),
  });
  const session = await response.json();
  const join = async (sessionKey, displayName) => {
    const ws = new WebSocket(session.wsUrl);
    await new Promise((resolve) => ws.once("open", resolve));
    ws.send(JSON.stringify({ type: "client_hello", protocolVersion: 1, sessionId: session.sessionId, sessionKey, clientId: displayName, displayName }));
    await new Promise((resolve) => ws.once("message", resolve));
    return ws;
  };
  const sockets = [await join(session.hostKey, "Asha"), await join(session.guestKey, "Ravi")];
  const html = await readPage(baseUrl);
  assert.ok(html.includes("1 room with 2 people in total"));
  assert.ok(!html.includes("Asha") && !html.includes("Ravi"));
  for (const ws of sockets) ws.terminate();
});
