"use strict";

const { randomUUID } = require("node:crypto");
const { createDailyLimit } = require("./daily-limit");

const MAX_ITEMS = 500;

/** Messages that people send to the owner. They are kept without the phone's id. */
function createInbox({ redis, name, maxPerPhone, now = Date.now }) {
  const isAllowed = createDailyLimit({ redis, name, maxPerPhone, now });

  const load = async () => {
    const [saved] = await redis([["LRANGE", name, 0, -1]]);
    return saved.map((value) => ({ value, ...JSON.parse(value) }));
  };

  return {
    load,

    /** Returns false when this phone has sent enough for today. */
    async add({ phone, ...message }) {
      if (!(await isAllowed(phone))) return false;
      const value = JSON.stringify({ id: randomUUID(), ...message, at: now() });
      await redis([["LPUSH", name, value], ["LTRIM", name, 0, MAX_ITEMS - 1]]);
      return true;
    },

    async remove(id) {
      const message = (await load()).find((saved) => saved.id === id);
      if (message) await redis([["LREM", name, 1, message.value]]);
    },
  };
}

module.exports = { createInbox };
