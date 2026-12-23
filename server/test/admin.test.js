"use strict";

const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");
const http = require("node:http");
const { after, before, beforeEach, test } = require("node:test");
const { createAdmin } = require("../admin");
const { createTogetherServer } = require("../index");

const PASSWORD = "correct horse";
const TOKEN = "database-token";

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
    for (let i = 0; i < pairs.length; i += 2) entryOf(key).set(pairs[i], pairs[i + 1]);
    return 1;
  },
  HINCRBY: (key, field, amount) => {
    const total = (entryOf(key).get(String(field)) || 0) + amount;
    entryOf(key).set(String(field), total);
    return total;
  },
  HGETALL: (key) => [...entryOf(key)].flatMap(([field, value]) => [field, String(value)]),
  SET: (key, value) => entryOf(key).set("value", value) && "OK",
  GET: (key) => entryOf(key).get("value") ?? null,
  LPUSH: (key, value) => values.set(key, new Map([[value, 0], ...entryOf(key)])) && 1,
  LTRIM: () => "OK",
  LRANGE: (key) => [...entryOf(key).keys()],
  LREM: (key, amount, value) => Number(entryOf(key).delete(value)),
};

const database = http.createServer(async (request, response) => {
  let body = "";
  for await (const chunk of request) body += chunk;
  if (request.url !== "/pipeline" || request.headers.authorization !== `Bearer ${TOKEN}`) {
    response.writeHead(401).end("{}");
    return;
  }
  response.end(JSON.stringify(JSON.parse(body).map(([name, ...args]) => {
    commandCount += 1;
    return { result: COMMANDS[name](...args) };
  })));
});

async function start(options) {
  const admin = createAdmin({ now: () => clock, downloads: async () => ({ counted: 5, total: 18 }), ...options });
  const service = createTogetherServer({ admin });
  await new Promise((resolve) => service.httpServer.listen(0, "127.0.0.1", resolve));
  servers.push({ admin, close: () => service.close() });
  return `http://127.0.0.1:${service.httpServer.address().port}`;
}

const startReady = () => start({ database: { url: databaseUrl, token: TOKEN }, password: PASSWORD });

const report = (baseUrl, id, listenedSeconds = 0, version = "1.2") =>
  fetch(`${baseUrl}/v1/usage`, { method: "POST", body: JSON.stringify({ id, listenedSeconds, version }) })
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
  [...html.matchAll(/>(User \d+)<\/th><td>([^<]+)<\/td><td>([^<]+)</g)].map((match) => match.slice(1));

before(async () => {
  await new Promise((resolve) => database.listen(0, "127.0.0.1", resolve));
  databaseUrl = `http://127.0.0.1:${database.address().port}`;
});

beforeEach(() => {
  values.clear();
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
  assert.deepEqual(await readConfig(unset), { announcement: null, disabledFeatures: [], theme: null });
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
  await post(baseUrl, "/admin/feature", { id: "lyrics", on: "1" }, { cookie });
  assert.deepEqual((await readConfig(baseUrl)).disabledFeatures, ["together"]);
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
  ];
  for (const [path, form] of actions) {
    assert.equal(await post(baseUrl, path, form, {}), 401, path);
    assert.equal(await post(baseUrl, path, form, { cookie: forged }), 401, path);
    assert.equal(await post(baseUrl, path, form, { cookie, "sec-fetch-site": "cross-site" }), 403, path);
  }
  clock += 31 * 24 * 60 * 60 * 1000;
  assert.equal(await post(baseUrl, ...actions[0], { cookie }), 401);
  assert.deepEqual(await readConfig(baseUrl), { announcement: null, disabledFeatures: [], theme: null });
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
  assert.equal(commandCount, 8);
  assert.equal(tilesOf(await readPage(baseUrl))[1], "50");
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
