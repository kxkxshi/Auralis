"use strict";

const { dayFormat } = require("./usage");

const COUNT_SECONDS = 2 * 24 * 60 * 60;
// Anyone can make up phone ids, so this protects the free database's monthly commands.
const MAX_PER_DAY = 500;

/** Returns a function that says whether a phone may still send something today. */
function createDailyLimit({ redis, name, maxPerPhone, now = Date.now }) {
  let today = { day: "", count: 0, full: new Set() };

  return async function isAllowed(phone) {
    const day = dayFormat.format(now());
    if (today.day !== day) today = { day, count: 0, full: new Set() };
    // Doesn't count again, so that one phone can't use up the messages of all others.
    if (today.full.has(phone)) return false;
    if (today.count >= MAX_PER_DAY) return false;
    today.count += 1;
    const key = `${name}:count:${day}`;
    const [sent] = await redis([["HINCRBY", key, phone, 1], ["EXPIRE", key, COUNT_SECONDS]]);
    if (sent >= maxPerPhone) today.full.add(phone);
    return sent <= maxPerPhone;
  };
}

module.exports = { createDailyLimit };
