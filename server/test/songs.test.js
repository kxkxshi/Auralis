"use strict";

const assert = require("node:assert/strict");
const http = require("node:http");
const { after, before, test } = require("node:test");
const { createSongLookup, songIdOf } = require("../songs");

const ID = "dQw4w9WgXcQ";
let answer = { status: 200, body: {} };
let url;

const youtube = http.createServer((request, response) => {
  response.writeHead(answer.status).end(answer.text ?? JSON.stringify(answer.body));
});

before(async () => {
  await new Promise((resolve) => youtube.listen(0, "127.0.0.1", resolve));
  url = `http://127.0.0.1:${youtube.address().port}/oembed`;
});

after(() => {
  youtube.closeAllConnections();
  youtube.close();
});

test("links to one song are recognised", () => {
  for (const link of [
    `https://music.youtube.com/watch?v=${ID}&si=abc`,
    `https://www.youtube.com/watch?list=PL1&v=${ID}`,
    `youtu.be/${ID}?si=abc`,
    ` https://youtube.com/shorts/${ID} `,
    `https://www.youtube.com/live/${ID}?feature=share`,
    `https://www.youtube.com/embed/${ID}`,
  ]) assert.equal(songIdOf(link), ID);
  for (const link of ["", "hello", "https://music.youtube.com/playlist?list=PL1", `https://evil.example/watch?v=${ID}`, "https://youtu.be/short"]) {
    assert.equal(songIdOf(link), null);
  }
});

test("a song is found with its title and artist", async () => {
  const findSong = createSongLookup({ url });
  answer = { status: 200, body: { title: "A song", author_name: "Someone - Topic" } };
  assert.deepEqual(await findSong(`https://youtu.be/${ID}`), { id: ID, title: "A song", artist: "Someone" });
  answer = { status: 401, body: {} };
  assert.deepEqual(await findSong(`https://youtu.be/${ID}`), { id: ID, title: "", artist: "" });
  answer = { status: 404, body: {} };
  assert.equal(await findSong(`https://youtu.be/${ID}`), null);
  assert.equal(await findSong("https://example.com"), null);
});

test("a song is kept without its title when YouTube answers with a page", async () => {
  answer = { status: 200, text: "<!DOCTYPE html><title>Before you continue</title>" };
  assert.deepEqual(await createSongLookup({ url })(`https://youtu.be/${ID}`), { id: ID, title: "", artist: "" });
});
