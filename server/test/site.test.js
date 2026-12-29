"use strict";

const assert = require("node:assert/strict");
const { after, before, test } = require("node:test");
const { createTogetherServer } = require("../index");

let service;
let baseUrl;

before(async () => {
  service = createTogetherServer();
  await new Promise((resolve) => service.httpServer.listen(0, "127.0.0.1", resolve));
  baseUrl = `http://127.0.0.1:${service.httpServer.address().port}`;
});

after(() => service.close());

test("the download page is served at the home address and the old GitHub Pages path", async () => {
  for (const path of ["/", "/?from=snap", "/Auralis-Play", "/Auralis-Play/"]) {
    const response = await fetch(baseUrl + path);
    assert.equal(response.status, 200, path);
    assert.match(response.headers.get("content-type"), /^text\/html/);
    assert.ok((await response.text()).includes('id="download-apk-btn"'), path);
  }
});

test("the download button works without scripts", async () => {
  assert.match(await (await fetch(baseUrl)).text(), /<a id="download-apk-btn" class="button" href="https:\/\/github\.com\/[^"]+\/releases\/latest">/);
});

test("links to the website have a description and a picture when they are shared", async () => {
  const html = await (await fetch(baseUrl)).text();
  for (const tag of ['name="description"', 'property="og:title"', 'property="og:description"', 'property="og:image"']) {
    assert.match(html, new RegExp(`<meta ${tag} content="[^"]+">`));
  }
});

test("the page that opens a song is served at both paths", async () => {
  for (const path of ["/song/?v=dQw4w9WgXcQ", "/Auralis-Play/song/?v=dQw4w9WgXcQ"]) {
    const response = await fetch(baseUrl + path);
    assert.equal(response.status, 200, path);
    assert.ok((await response.text()).includes("auralis://song?v="), path);
  }
});

test("a join link serves the page that opens the session", async () => {
  const response = await fetch(`${baseUrl}/join/ABCDE23456`);
  assert.equal(response.status, 200);
  assert.ok((await response.text()).includes("auralis://join?code="));
  for (const path of ["/join/", "/join/short", "/join/%3Cscript%3E"]) {
    assert.equal((await fetch(baseUrl + path)).status, 404, path);
  }
});

test("search engines are kept out of the admin page and the app's addresses", async () => {
  const response = await fetch(`${baseUrl}/robots.txt`);
  assert.equal(response.status, 200);
  assert.match(await response.text(), /Disallow: \/admin/);
});

test("the logo is served as a picture", async () => {
  for (const path of ["/Auralis.png", "/Auralis-Play/Auralis.png"]) {
    assert.equal((await fetch(baseUrl + path)).headers.get("content-type"), "image/png");
  }
});

test("everything the pages load from the website is served", async () => {
  for (const page of ["/", "/song/", "/join/ABCDE23456"]) {
    const html = await (await fetch(baseUrl + page)).text();
    const files = [...html.matchAll(/(?:src|href)="(\/[^"]+)"/g)].map((match) => match[1]);
    assert.ok(files.includes("/site.css"), page);
    for (const file of files) assert.equal((await fetch(baseUrl + file)).status, 200, file);
  }
});

test("the fonts of the website and the admin page are served", async () => {
  for (const weight of [400, 600]) {
    const response = await fetch(`${baseUrl}/fonts/poppins-${weight}.woff2`);
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("content-type"), "font/woff2");
  }
});

test("other paths and methods are still not found", async () => {
  for (const path of ["/server/index.js", "/Auralis-Playlist", "/..%2findex.js"]) {
    assert.equal((await fetch(baseUrl + path)).status, 404, path);
  }
  assert.equal((await fetch(baseUrl, { method: "POST" })).status, 404);
});

test("a browser gets a page for an address that doesn't exist, and the app gets JSON", async () => {
  const headers = { accept: "text/html,application/xhtml+xml" };
  const page = await fetch(`${baseUrl}/join/short`, { headers });
  assert.equal(page.status, 404);
  assert.match(await page.text(), /This page doesn't exist/);
  assert.deepEqual(await (await fetch(`${baseUrl}/join/short`)).json(), { ok: false, error: "Not found" });
  assert.match((await fetch(`${baseUrl}/v1/nothing`, { headers })).headers.get("content-type"), /json/);
});

test("a browser doesn't download a file again that hasn't changed", async () => {
  const etag = (await fetch(`${baseUrl}/Auralis.png`)).headers.get("etag");
  const again = (tag) => fetch(`${baseUrl}/Auralis.png`, { headers: { "if-none-match": tag } });
  assert.equal((await again(etag)).status, 304);
  assert.equal((await again(`"other", W/${etag}`)).status, 304);
  assert.equal((await again('"other"')).status, 200);
});
