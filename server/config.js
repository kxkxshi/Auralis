"use strict";

const CONFIG_KEY = "config";
const FRESH_MS = 60_000;
const DAY_MS = 24 * 60 * 60 * 1000;
const MAX_ANNOUNCEMENT_LENGTH = 300;

// The ids are the ones the app knows, in RemoteConfig.kt.
const FEATURES = [
  { id: "together", name: "Listen Together" },
  { id: "lyrics", name: "Finding lyrics online" },
  { id: "snapchat", name: "Share to Snapchat" },
  { id: "glass", name: "Glass look" },
];

const EMPTY = { announcement: null, disabledFeatures: [] };

/** What the owner sets on the admin page for every phone: an announcement and features turned off. */
function createConfig({ redis, now = Date.now }) {
  let config = null;
  let loadedAt = 0;

  async function load() {
    if (!redis) return EMPTY;
    if (!config || now() - loadedAt >= FRESH_MS) {
      const [saved] = await redis([["GET", CONFIG_KEY]]);
      config = saved ? JSON.parse(saved) : EMPTY;
      loadedAt = now();
    }
    const isCurrent = config.announcement && config.announcement.expiresAtMs > now();
    return isCurrent ? config : { ...config, announcement: null };
  }

  async function change(values) {
    const updated = { ...(await load()), ...values };
    await redis([["SET", CONFIG_KEY, JSON.stringify(updated)]]);
    config = updated;
    loadedAt = now();
  }

  return {
    load,

    /** Returns false when the text is empty or too long. */
    async announce(text, days) {
      const trimmed = text.replaceAll("\r\n", "\n").trim();
      if (!trimmed || [...trimmed].length > MAX_ANNOUNCEMENT_LENGTH) return false;
      // Phones show each id once, so the same text can be sent again later.
      await change({ announcement: { id: String(now()), text: trimmed, expiresAtMs: now() + days * DAY_MS } });
      return true;
    },

    removeAnnouncement: () => change({ announcement: null }),

    async setFeature(id, isOn) {
      if (!FEATURES.some((feature) => feature.id === id)) return;
      const others = (await load()).disabledFeatures.filter((other) => other !== id);
      await change({ disabledFeatures: isOn ? others : [...others, id] });
    },
  };
}

module.exports = { FEATURES, MAX_ANNOUNCEMENT_LENGTH, createConfig };
