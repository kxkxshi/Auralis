"use strict";

const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");
const http = require("node:http");
const { after, before, beforeEach, test } = require("node:test");
const { createTogetherServer } = require("../index");
const { createStats } = require("../stats");

const PASSWORD = "correct horse";
const TOKEN = "database-token";

const servers = [];
const values = new Map();
let databaseUrl;
let clock;

const entryOf = (key) => {
  if (!values.has(key)) values.set(key, new Map());
  return values.get(key);
};

/** The few Redis commands the server uses. Each key holds a Map of members to scores or values. */
const COMMANDS = {
  SADD: (key, member) => entryOf(key).set(member, 0) && 1,
  SCARD: (key) => entryOf(key).size,
  EXPIRE: () => 1,
  ZADD: (key, ...args) => {
    const isNew = args[0] === "NX" && args.shift();
    const [score, member] = args;
    if (!isNew || !entryOf(key).has(member)) entryOf(key).set(member, score);
    return 1;
  },
  ZRANGE: (key, start, stop, withScores) => {
    const sorted = [...entryOf(key)].sort((a, b) => a[1] - b[1]);
    return sorted.flatMap(([member, score]) => (withScores ? [member, String(score)] : [member]));
  },
  HSET: (key, field, value) => entryOf(key).set(field, value) && 1,
  HGETALL: (key) => [...entryOf(key)].flatMap(([field, value]) => [field, String(value)]),
};

const database = http.createServer(async (request, response) => {
  let body = "";
  for await (const chunk of request) body += chunk;
  if (request.url !== "/pipeline" || request.headers.authorization !== `Bearer ${TOKEN}`) {
    response.writeHead(401).end("{}");
    return;
  }
  response.end(JSON.stringify(JSON.parse(body).map(([name, ...args]) => ({ result: COMMANDS[name](...args) }))));
});

async function start(options) {
  const service = createTogetherServer({ stats: createStats({ now: () => clock, downloads: async () => ({ counted: 5, total: 18 }), ...options }) });
  await new Promise((resolve) => service.httpServer.listen(0, "127.0.0.1", resolve));
  servers.push(service);
  return `http://127.0.0.1:${service.httpServer.address().port}`;
}

const startReady = () => start({ url: databaseUrl, token: TOKEN, password: PASSWORD });

const report = (baseUrl, id, listenedSeconds = 0) =>
  fetch(`${baseUrl}/v1/usage`, { method: "POST", body: JSON.stringify({ id, listenedSeconds }) })
    .then((response) => response.status);

const signIn = (baseUrl, password) =>
  fetch(`${baseUrl}/admin`, { method: "POST", body: new URLSearchParams({ password }), redirect: "manual" });

async function readPage(baseUrl) {
  const cookie = (await signIn(baseUrl, PASSWORD)).headers.get("set-cookie").split(";")[0];
  return (await fetch(`${baseUrl}/admin`, { headers: { cookie } })).text();
}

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
  assert.equal(await report(baseUrl, first, 30), 204);
  clock = now - 2 * 24 * 60 * 60 * 1000;
  assert.equal(await report(baseUrl, second, 600), 204);
  assert.equal(await report(baseUrl, third, 90 * 60), 204);
  clock = now;
  // A phone sends its running total, so this replaces the 600 seconds.
  assert.equal(await report(baseUrl, second, 1200), 204);
  assert.equal(await report(baseUrl, second, 1200), 204);

  const html = await readPage(baseUrl);
  assert.deepEqual(tilesOf(html), ["5", "3", "1 h 50 min", "1", "2", "3"]);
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
  assert.deepEqual(tilesOf(html), ["5", "0", "0 min", "0", "0", "0"]);
});

test("a day starts at midnight in India", async () => {
  const baseUrl = await startReady();
  clock = Date.parse("2026-12-22T18:29:00Z");
  await report(baseUrl, randomUUID());
  clock = Date.parse("2026-12-22T18:31:00Z");
  await report(baseUrl, randomUUID());
  const days = [...values.keys()].filter((key) => key.startsWith("active:"));
  assert.deepEqual(days, ["active:2026-12-22", "active:2026-12-23"]);
});

test("anything but a random phone id and a listening time is refused", async () => {
  const baseUrl = await startReady();
  const id = randomUUID();
  const reports = [{ id: "pradeep", listenedSeconds: 1 }, { id }, ...[-1, 1.5, "60", 1e12].map((listenedSeconds) => ({ id, listenedSeconds }))];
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
  for (let i = 0; i < 50; i += 1) assert.equal((await signIn(baseUrl, `guess ${i}`)).status, 401);
  assert.equal((await signIn(baseUrl, PASSWORD)).status, 429);
  clock += 61 * 60_000;
  assert.equal((await signIn(baseUrl, PASSWORD)).status, 303);
});

test("without its settings the server says so and keeps running", async () => {
  const unset = await start({ url: "", token: "", password: "" });
  assert.equal(await report(unset, randomUUID()), 503);
  assert.equal((await fetch(`${unset}/admin`)).status, 503);
  const shortPassword = await start({ url: databaseUrl, token: TOKEN, password: "short" });
  assert.equal((await fetch(`${shortPassword}/admin`)).status, 503);
  const wrongToken = await start({ url: databaseUrl, token: "old", password: PASSWORD });
  assert.equal(await report(wrongToken, randomUUID()), 503);
  assert.equal((await fetch(`${wrongToken}/health`)).status, 200);
});
