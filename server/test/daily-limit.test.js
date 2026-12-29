"use strict";

const assert = require("node:assert/strict");
const { beforeEach, test } = require("node:test");
const { createDailyLimit } = require("../daily-limit");

let clock;
let counts;
let isAllowed;

beforeEach(() => {
  clock = Date.parse("2026-12-23T06:00:00Z");
  counts = new Map();
  const redis = async ([[, key, phone]]) => {
    const field = `${key} ${phone}`;
    counts.set(field, (counts.get(field) || 0) + 1);
    return [counts.get(field), 1];
  };
  isAllowed = createDailyLimit({ redis, name: "wishes", maxPerPhone: 2, now: () => clock });
});

test("a phone can send a few messages a day, and again after midnight in India", async () => {
  assert.deepEqual([await isAllowed("a"), await isAllowed("a"), await isAllowed("a")], [true, true, false]);
  assert.equal(await isAllowed("b"), true);
  clock = Date.parse("2026-12-23T18:30:00Z");
  assert.equal(await isAllowed("a"), true);
});

test("a phone over its limit doesn't use up the messages of the others", async () => {
  for (let i = 0; i < 1000; i += 1) await isAllowed("a");
  assert.equal(await isAllowed("b"), true);
});

test("all phones together can send up to 500 messages a day", async () => {
  for (let i = 0; i < 500; i += 1) assert.equal(await isAllowed(`phone ${i}`), true);
  assert.equal(await isAllowed("one more"), false);
});
