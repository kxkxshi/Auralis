"use strict";

const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");
const http = require("node:http");
const { after, before, beforeEach, test } = require("node:test");
const { createTogetherServer } = require("../index");
const { createStats } = require("../stats");

const PASSWORD = "correct horse";
const TOKEN = "database-token";

const sets = new Map();
let databaseUrl;
let clock;
const servers = [];

/** Answers the few Upstash commands the server uses, with exact sets instead of HyperLogLogs. */
const database = http.createServer(async (request, response) => {
  let body = "";
  for await (const chunk of request) body += chunk;
  if (request.url !== "/pipeline" || request.headers.authorization !== `Bearer ${TOKEN}`) {
    response.writeHead(401).end("{}");
    return;
  }
  const results = JSON.parse(body).map(([command, ...args]) => {
    if (command === "PFADD") {
      sets.set(args[0], (sets.get(args[0]) || new Set()).add(args[1]));
      return { result: 1 };
    }
    if (command === "PFCOUNT") return { result: new Set(args.flatMap((key) => [...(sets.get(key) || [])])).size };
    if (command === "EXPIRE") return { result: 1 };
    return { error: `Unknown command ${command}` };
  });
  response.end(JSON.stringify(results));
});

async function start(options) {
  const service = createTogetherServer({ stats: createStats({ now: () => clock, ...options }) });
  await new Promise((resolve) => service.httpServer.listen(0, "127.0.0.1", resolve));
  servers.push(service);
  return `http://127.0.0.1:${service.httpServer.address().port}`;
}

const startReady = () => start({ url: databaseUrl, token: TOKEN, password: PASSWORD });

const ping = (baseUrl, id) =>
  fetch(`${baseUrl}/v1/active`, { method: "POST", body: JSON.stringify({ id }) }).then((response) => response.status);

const signIn = (baseUrl, password) =>
  fetch(`${baseUrl}/stats`, { method: "POST", body: new URLSearchParams({ password }), redirect: "manual" });

async function readTotals(baseUrl) {
  const cookie = (await signIn(baseUrl, PASSWORD)).headers.get("set-cookie").split(";")[0];
  const html = await (await fetch(`${baseUrl}/stats`, { headers: { cookie } })).text();
  return [...html.matchAll(/<strong>(\d+)<\/strong>/g)].map((match) => Number(match[1]));
}

before(async () => {
  await new Promise((resolve) => database.listen(0, "127.0.0.1", resolve));
  databaseUrl = `http://127.0.0.1:${database.address().port}`;
});

beforeEach(() => {
  sets.clear();
  clock = Date.parse("2026-12-23T06:00:00Z");
});

after(async () => {
  for (const service of servers) await service.close();
  database.closeAllConnections();
  database.close();
});

test("each phone counts once a day, and once in the 7 and 30 day totals", async () => {
  const baseUrl = await startReady();
  const [first, second, third] = [randomUUID(), randomUUID(), randomUUID()];
  const now = clock;
  clock = now - 20 * 24 * 60 * 60 * 1000;
  assert.equal(await ping(baseUrl, third), 204);
  clock = now - 2 * 24 * 60 * 60 * 1000;
  assert.equal(await ping(baseUrl, first), 204);
  assert.equal(await ping(baseUrl, second), 204);
  clock = now;
  assert.equal(await ping(baseUrl, first), 204);
  assert.equal(await ping(baseUrl, first), 204);
  assert.deepEqual(await readTotals(baseUrl), [1, 2, 3]);
});

test("a day starts at midnight in India", async () => {
  const baseUrl = await startReady();
  clock = Date.parse("2026-12-22T18:29:00Z");
  await ping(baseUrl, randomUUID());
  clock = Date.parse("2026-12-22T18:31:00Z");
  await ping(baseUrl, randomUUID());
  assert.deepEqual([...sets.keys()], ["active:2026-12-22", "active:2026-12-23"]);
});

test("anything but a random phone id is refused", async () => {
  const baseUrl = await startReady();
  for (const body of ["", "null", "[]", '{"id":"pradeep"}', '{"id":5}', "x".repeat(5000)]) {
    const response = await fetch(`${baseUrl}/v1/active`, { method: "POST", body });
    assert.equal(response.status, 400, body.slice(0, 20));
  }
  assert.equal(sets.size, 0);
});

test("the numbers need the password", async () => {
  const baseUrl = await startReady();
  for (const headers of [{}, { cookie: "auralis_stats=guess" }, { cookie: "auralis_stats" }]) {
    const html = await (await fetch(`${baseUrl}/stats`, { headers })).text();
    assert.ok(html.includes('type="password"'));
    assert.ok(!html.includes("Last 7 days"));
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
  assert.equal(await ping(unset, randomUUID()), 503);
  assert.equal((await fetch(`${unset}/stats`)).status, 503);
  const shortPassword = await start({ url: databaseUrl, token: TOKEN, password: "short" });
  assert.equal((await fetch(`${shortPassword}/stats`)).status, 503);
  const wrongToken = await start({ url: databaseUrl, token: "old", password: PASSWORD });
  assert.equal(await ping(wrongToken, randomUUID()), 503);
  assert.equal((await fetch(`${wrongToken}/health`)).status, 200);
});
