"use strict";

const assert = require("node:assert/strict");
const http = require("node:http");
const { after, before, test } = require("node:test");
const { createDownloads } = require("../downloads");

const release = (count, draft = false) => ({ draft, assets: [{ name: "Auralis.apk", download_count: count }] });

let answer;
let requests = 0;
let clock = 0;
let url;
const github = http.createServer((request, response) => {
  requests += 1;
  response.writeHead(answer ? 200 : 403).end(JSON.stringify(answer || {}));
});

before(async () => {
  await new Promise((resolve) => github.listen(0, "127.0.0.1", resolve));
  url = `http://127.0.0.1:${github.address().port}`;
});

after(() => {
  github.closeAllConnections();
  github.close();
});

test("downloads add up across releases, without the ones from before sharing", async () => {
  const downloads = createDownloads({ url, now: () => clock });
  answer = null;
  assert.equal(await downloads(), null);
  answer = [release(4), release(14), release(9, true)];
  assert.deepEqual(await downloads(), { total: 18, counted: 5 });

  requests = 0;
  answer = null;
  await downloads();
  assert.equal(requests, 0);
  clock += 11 * 60_000;
  assert.deepEqual(await downloads(), { total: 18, counted: 5 });
  assert.equal(requests, 1);
});
