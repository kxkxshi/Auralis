"use strict";

const assert = require("node:assert/strict");
const { after, before, test } = require("node:test");
const { createTogetherServer } = require("../index");

let service;
let baseUrl;

before(async () => {
  service = createTogetherServer({ publicUrl: "https://cards.example" });
  await new Promise((resolve) => service.httpServer.listen(0, "127.0.0.1", resolve));
  baseUrl = `http://127.0.0.1:${service.httpServer.address().port}`;
});

after(() => service.close());

function png(width = 400, height = 400, size = 2000) {
  const data = Buffer.alloc(size);
  Buffer.from("89504e470d0a1a0a0000000d49484452", "hex").copy(data);
  data.writeUInt32BE(width, 16);
  data.writeUInt32BE(height, 20);
  return data;
}

function upload(body, address = "10.0.0.1") {
  return fetch(`${baseUrl}/v1/cards`, {
    method: "POST",
    headers: { "content-type": "image/png", "x-forwarded-for": address },
    body,
  });
}

test("a card is served as a picture and as the sticker of its song page", async () => {
  const card = png();
  const response = await upload(card);
  assert.equal(response.status, 201);
  const { id } = await response.json();

  const image = await fetch(`${baseUrl}/cards/${id}.png`);
  assert.equal(image.headers.get("content-type"), "image/png");
  assert.deepEqual(Buffer.from(await image.arrayBuffer()), card);

  const page = await (await fetch(`${baseUrl}/song/dQw4w9WgXcQ/${id}`)).text();
  assert.ok(page.includes(`"snapchat:sticker" content="https://cards.example/cards/${id}.png"`));
  assert.ok(page.includes("https://kxkxshi.github.io/Auralis-Play/song/?v=dQw4w9WgXcQ"));
});

test("a song page still opens the song when its card is gone", async () => {
  const response = await fetch(`${baseUrl}/song/dQw4w9WgXcQ/${"a".repeat(22)}`);
  const page = await response.text();
  assert.equal(response.status, 200);
  assert.ok(!page.includes("snapchat:sticker"));
  assert.ok(page.includes("?v=dQw4w9WgXcQ"));
});

test("uploads that aren't share cards are refused", async () => {
  for (const body of [Buffer.from("<script>"), png(1080, 1080), png(400, 400, 1024 * 1024 + 1)]) {
    assert.equal((await upload(body, "10.0.0.2")).status, 400);
  }
});

test("bad ids and missing cards are not found", async () => {
  for (const path of ["/song/%22%3E%3Cimg/x", "/song/short/x", `/cards/${"a".repeat(22)}.png`]) {
    assert.equal((await fetch(baseUrl + path)).status, 404);
  }
});

test("the oldest card makes room when the store is full", async () => {
  const { id: first } = await (await upload(png(), "10.0.1.0")).json();
  for (let i = 1; i <= 50; i++) assert.equal((await upload(png(), `10.0.1.${i}`)).status, 201);
  assert.equal((await fetch(`${baseUrl}/cards/${first}.png`)).status, 404);
});

test("one address can't keep uploading", async () => {
  const statuses = [];
  for (let i = 0; i < 31; i++) statuses.push((await upload(png(), "10.0.0.3")).status);
  assert.equal(statuses[29], 201);
  assert.equal(statuses[30], 429);
});
