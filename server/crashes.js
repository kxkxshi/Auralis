"use strict";

const { createHash } = require("node:crypto");
const { createDailyLimit } = require("./daily-limit");
const { PHONE_ID, VERSION } = require("./usage");

const CRASHES = "crashes";
const MAX_GROUPS = 100;
const MAX_PER_PHONE_AND_DAY = 10;
const MAX_STACK_LENGTH = 6000;
const MAX_MODEL_LENGTH = 60;
const MAX_LISTED = 8;

/** Returns null for anything but a crash report from the app. */
function parseCrash(text) {
  try {
    const { id, version, model, android, stack } = JSON.parse(text);
    const isValid =
      PHONE_ID.test(id) && VERSION.test(version) && VERSION.test(android) &&
      typeof model === "string" && model.length <= MAX_MODEL_LENGTH &&
      typeof stack === "string" && stack.trim() && stack.length <= MAX_STACK_LENGTH;
    return isValid ? { phone: id, version, phoneModel: `${model.trim() || "Unknown phone"}, Android ${android}`, stack } : null;
  } catch {
    return null;
  }
}

/** What went wrong and where, without the message, which can differ each time. */
function describe(stack) {
  const lines = stack.split("\n").map((line) => line.trim());
  // The last cause is the one that started it.
  const cause = lines.findLast((line) => line.startsWith("Caused by: "))?.slice("Caused by: ".length) ?? lines[0];
  const frames = lines.filter((line) => line.startsWith("at ")).map((line) => line.slice(3));
  const frame = frames.find((line) => line.startsWith("com.pradeep.auralis")) ?? frames[0] ?? "";
  return {
    error: cause.split(":")[0].split(".").at(-1).slice(0, 80),
    place: frame.replace(/\(.*$/, "").split(".").slice(-2).join(".").slice(0, 120),
  };
}

const withLatest = (items, item) => [item, ...items.filter((other) => other !== item)].slice(0, MAX_LISTED);

/** Crashes of the app, with the same crash from many phones kept as one. The phones' ids are not kept with them. */
function createCrashes({ redis, now = Date.now }) {
  const isAllowed = createDailyLimit({ redis, name: CRASHES, maxPerPhone: MAX_PER_PHONE_AND_DAY, now });
  let saving = Promise.resolve();

  async function load() {
    const [flat] = await redis([["HGETALL", CRASHES]]);
    return Array.from({ length: flat.length / 2 }, (_, i) => ({ id: flat[2 * i], ...JSON.parse(flat[2 * i + 1]) }))
      .sort((a, b) => b.lastAt - a.lastAt);
  }

  async function save({ version, phoneModel, stack }) {
    const { error, place } = describe(stack);
    const id = createHash("sha256").update(`${error} ${place}`).digest("hex").slice(0, 16);
    const [saved, count] = await redis([["HGET", CRASHES, id], ["HLEN", CRASHES]]);
    const known = saved ? JSON.parse(saved) : { count: 0, firstAt: now(), versions: [], phones: [] };
    if (!saved && count >= MAX_GROUPS) await redis([["HDEL", CRASHES, (await load()).at(-1).id]]);
    await redis([["HSET", CRASHES, id, JSON.stringify({
      error,
      place,
      stack,
      count: known.count + 1,
      firstAt: known.firstAt,
      lastAt: now(),
      versions: withLatest(known.versions, version),
      phones: withLatest(known.phones, phoneModel),
    })]]);
  }

  return {
    load,

    /** Returns false when this phone has sent enough for today. */
    async add({ phone, ...crash }) {
      if (!(await isAllowed(phone))) return false;
      // One at a time, so that two reports of the same crash both count.
      const saved = saving.then(() => save(crash));
      saving = saved.catch(() => {});
      await saved;
      return true;
    },

    remove: (id) => redis([["HDEL", CRASHES, id]]),
  };
}

module.exports = { createCrashes, parseCrash };
