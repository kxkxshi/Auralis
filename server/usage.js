"use strict";

const { createHash } = require("node:crypto");

const PHONE_ID = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;
const VERSION = /^[\w.+-]{1,20}$/;

// Days start at midnight in India, where the owner lives.
const TIME_ZONE = "Asia/Kolkata";
const DAY_MS = 24 * 60 * 60 * 1000;
const CHART_DAYS = 30;
const KEEP_SECONDS = 60 * 24 * 60 * 60;
const HOUR_SECONDS = 60 * 60;
const FLUSH_MS = 5 * 60_000;
// A phone counts as online for this long after the moment its next check-in was due.
const LATE_MS = 90_000;
const MAX_LISTENED_SECONDS = 10 * 365 * 24 * 60 * 60;

const FIRST_SEEN = "users:first-seen";
const USERS = "users";
const NAMES = "users:names";
const MAX_USER_NAME_LENGTH = 30;

const dayFormat = new Intl.DateTimeFormat("en-CA", { timeZone: TIME_ZONE });
const hourFormat = new Intl.DateTimeFormat("en-GB", { timeZone: TIME_ZONE, hour: "2-digit", hourCycle: "h23" });

/** The last [count] days as YYYY-MM-DD, oldest first. */
function lastDays(count, now) {
  return Array.from({ length: count }, (_, i) => dayFormat.format(now - (count - 1 - i) * DAY_MS));
}

const activeKey = (day) => `active:${day}`;
const hoursKey = (day) => `hours:${day}`;

/** A name without extra spaces, or null when it is too long. */
function cleanName(name) {
  const trimmed = name.replace(/\s+/g, " ").trim();
  return [...trimmed].length <= MAX_USER_NAME_LENGTH ? trimmed : null;
}

/**
 * Returns null for anything but a random phone id, the seconds it has listened so far, its app version
 * and, when the user gave one, their name.
 */
function parseReport(text) {
  try {
    const { id, listenedSeconds, version, name = "" } = JSON.parse(text);
    const ownName = cleanName(name);
    const isValid =
      typeof id === "string" && PHONE_ID.test(id) &&
      typeof version === "string" && VERSION.test(version) &&
      Number.isInteger(listenedSeconds) && listenedSeconds >= 0 && listenedSeconds <= MAX_LISTENED_SECONDS &&
      ownName !== null;
    return isValid ? { id, listenedSeconds, version, ownName } : null;
  } catch {
    return null;
  }
}

/** Stands for a phone on the admin page, because its id never leaves the server. */
const keyOf = (id) => createHash("sha256").update(id).digest("base64url").slice(0, 22);

/** Turns Redis's flat [key, value, key, value] answer into a Map. */
function mapOf(flat) {
  return new Map(Array.from({ length: flat.length / 2 }, (_, i) => [flat[2 * i], flat[2 * i + 1]]));
}

/** Phones check in less often when many are online, so that the free server keeps up. */
function checkInSeconds(online) {
  if (online <= 300) return 300;
  return online <= 1000 ? 600 : 1200;
}

/** How many users each hour of the day has on average, from hashes of hour to users for each day, oldest first. */
function averageHours(days) {
  // Today isn't over yet, so it only counts when there is nothing else.
  const past = days.slice(0, -1).filter((day) => day.size);
  const counted = past.length ? past : days.slice(-1);
  return Array.from({ length: 24 }, (_, hour) => {
    const total = counted.reduce((sum, day) => sum + Number(day.get(String(hour)) || 0), 0);
    return total / counted.length;
  });
}

/**
 * Keeps track of which phones use the app, when, and how long they listen. A phone is only known by
 * a random id that it made itself and the name that its user chose to give, if any. What is handed
 * out here never includes the ids.
 *
 * Who is online stays in memory. The rest is collected and saved every few minutes in a handful of
 * commands, however many phones there are, because the free database allows 500,000 a month.
 */
function createUsage({ redis, now = Date.now }) {
  const online = new Map();
  let phones = new Map();
  let visits = new Map();
  let flushTimer = null;
  let flushing = Promise.resolve();

  function countOnline() {
    for (const [id, until] of online) {
      if (until <= now()) online.delete(id);
    }
    return online.size;
  }

  async function save() {
    if (!phones.size) return;
    const [savedPhones, savedVisits] = [phones, visits];
    phones = new Map();
    visits = new Map();
    try {
      const hours = [...savedVisits.values()];
      const results = await redis([
        ["ZADD", FIRST_SEEN, "NX", ...[...savedPhones].flatMap(([id, phone]) => [phone.firstAt, id])],
        ["HSET", USERS, ...[...savedPhones].flatMap(([id, phone]) => [id, [phone.seconds, phone.version, phone.at, phone.ownName].join("|")])],
        // Each phone counts once per hour, also when the server restarts within that hour.
        ...hours.flatMap(({ day, hour, ids }) => [
          ["SADD", `hour:${day}:${hour}`, ...ids],
          ["EXPIRE", `hour:${day}:${hour}`, 24 * HOUR_SECONDS],
          // Not what SADD added, because that would be 0 in the next try after the second step failed.
          ["SCARD", `hour:${day}:${hour}`],
          ["SADD", activeKey(day), ...ids],
          ["EXPIRE", activeKey(day), KEEP_SECONDS],
        ]),
      ]);
      await redis(hours.flatMap(({ day, hour }, i) => [
        ["HSET", hoursKey(day), hour, results[4 + 5 * i]],
        ["EXPIRE", hoursKey(day), KEEP_SECONDS],
      ]));
    } catch (error) {
      // Keeps everything for the next try, with what arrived meanwhile on top.
      for (const [id, phone] of savedPhones) {
        phones.set(id, { ...phone, ...phones.get(id), firstAt: phone.firstAt });
      }
      for (const [key, visit] of savedVisits) {
        visits.set(key, { ...visit, ids: new Set([...visit.ids, ...(visits.get(key)?.ids || [])]) });
      }
      scheduleFlush();
      throw error;
    }
  }

  function flush() {
    clearTimeout(flushTimer);
    flushTimer = null;
    flushing = flushing.catch(() => {}).then(save);
    return flushing;
  }

  function scheduleFlush() {
    flushTimer ??= setTimeout(() => {
      flush().catch((error) => console.error(`Failed to save usage: ${error.message}`));
    }, FLUSH_MS);
    flushTimer.unref();
  }

  return {
    flush,

    /** Returns after how many seconds the phone should check in again. */
    checkIn({ id, listenedSeconds, version, ownName }) {
      const at = now();
      const seconds = checkInSeconds(countOnline());
      online.set(id, at + seconds * 1000 + LATE_MS);
      phones.set(id, { seconds: listenedSeconds, version, ownName, at, firstAt: phones.get(id)?.firstAt ?? at });
      const day = dayFormat.format(at);
      const hour = Number(hourFormat.format(at));
      const key = `${day} ${hour}`;
      if (!visits.has(key)) visits.set(key, { day, hour, ids: new Set() });
      visits.get(key).ids.add(id);
      scheduleFlush();
      return seconds;
    },

    /** Changes the name that the owner sees for a user. An empty name brings back their own name or the number. Returns false when it can't. */
    async rename(key, name) {
      const trimmed = cleanName(name);
      if (trimmed === null) return false;
      const [ids] = await redis([["ZRANGE", FIRST_SEEN, 0, -1]]);
      const id = ids.find((known) => keyOf(known) === key);
      if (!id) return false;
      await redis([trimmed ? ["HSET", NAMES, id, trimmed] : ["HDEL", NAMES, id]]);
      return true;
    },

    async load() {
      await flush();
      const days = lastDays(CHART_DAYS, now());
      const [firstSeen, users, names, ...daily] = await redis([
        ["ZRANGE", FIRST_SEEN, 0, -1],
        ["HGETALL", USERS],
        ["HGETALL", NAMES],
        ...days.map((day) => ["SCARD", activeKey(day)]),
        ...days.map((day) => ["HGETALL", hoursKey(day)]),
      ]);
      const userById = mapOf(users || []);
      const nameById = mapOf(names || []);
      return {
        online: countOnline(),
        days: days.map((day, i) => ({ day, users: daily[i] })),
        hours: averageHours(daily.slice(days.length).map((hours) => mapOf(hours || []))),
        // Phones are numbered in the order they first appeared, so a number never changes.
        users: firstSeen.map((id, i) => {
          // The name comes last because it may hold the separator too.
          const [seconds, version, at, ...ownName] = (userById.get(id) || "0|?|0").split("|");
          return {
            key: keyOf(id),
            number: i + 1,
            name: nameById.get(id) || "",
            ownName: ownName.join("|"),
            listenedSeconds: Number(seconds),
            lastDay: dayFormat.format(Number(at)),
            version,
          };
        }),
      };
    },
  };
}

module.exports = { MAX_USER_NAME_LENGTH, PHONE_ID, VERSION, createUsage, dayFormat, parseReport };
