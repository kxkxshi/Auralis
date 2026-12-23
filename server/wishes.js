"use strict";

const { randomUUID } = require("node:crypto");
const { PHONE_ID, dayFormat } = require("./usage");

const WISHES = "wishes";
const MAX_WISHES = 500;
const MAX_PER_PHONE_AND_DAY = 3;
const MAX_NAME_LENGTH = 30;
const MAX_TEXT_LENGTH = 200;
const COUNT_SECONDS = 2 * 24 * 60 * 60;

/** Returns null when the wish is empty, too long, or not sent by the app. */
function parseWish(text) {
  try {
    const wish = JSON.parse(text);
    const [name, message] = [wish.name.trim(), wish.text.trim()];
    const isValid =
      PHONE_ID.test(wish.id) && message &&
      [...name].length <= MAX_NAME_LENGTH && [...message].length <= MAX_TEXT_LENGTH;
    return isValid ? { phone: wish.id, name, text: message } : null;
  } catch {
    return null;
  }
}

/** Messages that people send to the owner from an announcement. They are kept without the phone's id. */
function createWishes({ redis, now = Date.now }) {
  const load = async () => {
    const [saved] = await redis([["LRANGE", WISHES, 0, -1]]);
    return saved.map((value) => ({ value, ...JSON.parse(value) }));
  };

  return {
    load,

    /** Returns false when this phone has sent enough for today. */
    async add({ phone, name, text }) {
      const key = `wishes:count:${dayFormat.format(now())}`;
      const [sent] = await redis([["HINCRBY", key, phone, 1], ["EXPIRE", key, COUNT_SECONDS]]);
      if (sent > MAX_PER_PHONE_AND_DAY) return false;
      const value = JSON.stringify({ id: randomUUID(), name, text, at: now() });
      await redis([["LPUSH", WISHES, value], ["LTRIM", WISHES, 0, MAX_WISHES - 1]]);
      return true;
    },

    async remove(id) {
      const wish = (await load()).find((saved) => saved.id === id);
      if (wish) await redis([["LREM", WISHES, 1, wish.value]]);
    },
  };
}

module.exports = { createWishes, parseWish };
