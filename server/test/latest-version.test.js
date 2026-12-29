"use strict";

const assert = require("node:assert/strict");
const http = require("node:http");
const { after, before, beforeEach, test } = require("node:test");
const { createLatestVersion } = require("../latest-version");

const FIRST = { versionCode: 4, versionName: "1.3", notes: "Something new" };
const SECOND = { versionCode: 5, versionName: "1.4", notes: "" };

let answer;
let requests;
let clock;
let latestVersion;

const github = http.createServer((request, response) => {
  requests += 1;
  response.writeHead(answer.status).end(answer.text);
});

const publish = (update) => {
  answer = { status: 200, text: JSON.stringify(update) };
};

before(() => new Promise((resolve) => github.listen(0, "127.0.0.1", resolve)));

beforeEach(() => {
  requests = 0;
  clock = 1_000_000;
  latestVersion = createLatestVersion({ url: `http://127.0.0.1:${github.address().port}/`, now: () => clock });
});

after(() => {
  github.closeAllConnections();
  github.close();
});

test("the latest version is read again after a minute", async () => {
  publish(FIRST);
  assert.deepEqual(await latestVersion(), FIRST);
  publish(SECOND);
  clock += 59_000;
  assert.deepEqual(await latestVersion(), FIRST);
  assert.equal(requests, 1);
  clock += 1_000;
  assert.deepEqual(await latestVersion(), SECOND);
});

test("the last known version stays while GitHub can't be reached", async () => {
  publish(FIRST);
  await latestVersion();
  for (const broken of [{ status: 500, text: "" }, { status: 200, text: "<html>" }, { status: 200, text: '{"versionCode":"5"}' }]) {
    clock += 60_000;
    answer = broken;
    assert.deepEqual(await latestVersion(), FIRST);
  }
});

test("there is no latest version until GitHub has answered", async () => {
  answer = { status: 404, text: "" };
  assert.equal(await latestVersion(), null);
  publish(FIRST);
  assert.deepEqual(await latestVersion(), FIRST);
});
