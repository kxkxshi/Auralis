"use strict";

const assert = require("node:assert/strict");
const http = require("node:http");
const { after, before, test } = require("node:test");
const { connectDatabase } = require("../database");

let received;
let answer;
let url;

const upstash = http.createServer(async (request, response) => {
  let body = "";
  for await (const chunk of request) body += chunk;
  received = { path: request.url, authorization: request.headers.authorization, commands: JSON.parse(body) };
  response.writeHead(answer.status).end(JSON.stringify(answer.results));
});

before(async () => {
  await new Promise((resolve) => upstash.listen(0, "127.0.0.1", resolve));
  url = `http://127.0.0.1:${upstash.address().port}`;
});

after(() => {
  upstash.closeAllConnections();
  upstash.close();
});

test("there is no database without an address and a token", () => {
  assert.equal(connectDatabase({ url: "", token: "secret" }), null);
  assert.equal(connectDatabase({ url: "https://example.com", token: " " }), null);
});

test("commands are sent together and answered in order", async () => {
  // Settings that are pasted by hand often have a space or a slash at the end.
  const redis = connectDatabase({ url: ` ${url}/ `, token: "secret\n" });
  answer = { status: 200, results: [{ result: "OK" }, { result: null }] };
  assert.deepEqual(await redis([["SET", "a", 1], ["GET", "b"]]), ["OK", null]);
  assert.deepEqual(received, { path: "/pipeline", authorization: "Bearer secret", commands: [["SET", "a", 1], ["GET", "b"]] });
});

test("one failed command fails the whole call", async () => {
  const redis = connectDatabase({ url, token: "secret" });
  answer = { status: 200, results: [{ result: "OK" }, { error: "ERR max requests limit exceeded" }] };
  await assert.rejects(redis([["SET", "a", 1], ["GET", "b"]]), /max requests limit/);
  answer = { status: 401, results: {} };
  await assert.rejects(redis([["GET", "b"]]), /The database answered 401/);
});
