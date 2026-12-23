"use strict";

const PHONE_ID = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;
const VERSION = /^[\w.+-]{1,20}$/;

// Days start at midnight in India, where the owner lives.
const TIME_ZONE = "Asia/Kolkata";
const DAY_MS = 24 * 60 * 60 * 1000;
const CHART_DAYS = 30;
const KEEP_SECONDS = 60 * 24 * 60 * 60;
const MAX_LISTENED_SECONDS = 10 * 365 * 24 * 60 * 60;

const FIRST_SEEN = "users:first-seen";
const LAST_SEEN = "users:last-seen";
const LISTENED = "users:listened-seconds";
const VERSIONS = "users:version";

const dayFormat = new Intl.DateTimeFormat("en-CA", { timeZone: TIME_ZONE });

/** The last [count] days as YYYY-MM-DD, oldest first. */
function lastDays(count, now) {
  return Array.from({ length: count }, (_, i) => dayFormat.format(now - (count - 1 - i) * DAY_MS));
}

const keyOf = (day) => `active:${day}`;

/** Returns null for anything but a random phone id, the seconds it has listened so far and its app version. */
function parseReport(text) {
  try {
    const { id, listenedSeconds, version } = JSON.parse(text);
    const isValid =
      typeof id === "string" && PHONE_ID.test(id) &&
      typeof version === "string" && VERSION.test(version) &&
      Number.isInteger(listenedSeconds) && listenedSeconds >= 0 && listenedSeconds <= MAX_LISTENED_SECONDS;
    return isValid ? { id, listenedSeconds, version } : null;
  } catch {
    return null;
  }
}

/** Turns Redis's flat [key, value, key, value] answer into a Map. */
function mapOf(flat) {
  return new Map(Array.from({ length: flat.length / 2 }, (_, i) => [flat[2 * i], flat[2 * i + 1]]));
}

/**
 * Records which phones use the app and how long they listen. A phone is only known by a random id
 * that it made itself, and the numbers handed out here never include the ids.
 */
function createUsage({ redis, now = Date.now }) {
  return {
    async record({ id, listenedSeconds, version }) {
      const key = keyOf(dayFormat.format(now()));
      // The phone sends its total, so a report that arrives twice changes nothing.
      await redis([
        ["SADD", key, id],
        ["EXPIRE", key, KEEP_SECONDS],
        ["ZADD", FIRST_SEEN, "NX", now(), id],
        ["ZADD", LAST_SEEN, now(), id],
        ["HSET", LISTENED, id, listenedSeconds],
        ["HSET", VERSIONS, id, version],
      ]);
    },

    async load() {
      const days = lastDays(CHART_DAYS, now());
      const [firstSeen, lastSeen, listened, versions, ...daily] = await redis([
        ["ZRANGE", FIRST_SEEN, 0, -1],
        ["ZRANGE", LAST_SEEN, 0, -1, "WITHSCORES"],
        ["HGETALL", LISTENED],
        ["HGETALL", VERSIONS],
        ...days.map((day) => ["SCARD", keyOf(day)]),
      ]);
      const lastSeenById = mapOf(lastSeen);
      const listenedById = mapOf(listened || []);
      const versionById = mapOf(versions || []);
      return {
        days: days.map((day, i) => ({ day, users: daily[i] })),
        // Phones are numbered in the order they first appeared, so a number never changes.
        users: firstSeen.map((id, i) => ({
          number: i + 1,
          listenedSeconds: Number(listenedById.get(id) || 0),
          lastDay: dayFormat.format(Number(lastSeenById.get(id))),
          version: String(versionById.get(id) || "?"),
        })),
      };
    },
  };
}

module.exports = { createUsage, parseReport };
