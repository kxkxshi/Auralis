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

// The effects the app can draw, in SeasonalEffect.kt.
const EFFECTS = [
  { id: "snow", name: "Falling snow" },
  { id: "fireworks", name: "Fireworks" },
  { id: "party", name: "Confetti and balloons" },
  { id: "sparkles", name: "Golden sparkles" },
  { id: "none", name: "No effect" },
];

/** Ready-made themes. "lastDay" is the month and day that the page suggests as the last one. */
const THEMES = [
  {
    id: "christmas", name: "Christmas", lastDay: "12-25", effect: "snow",
    primary: "#E5383B", secondary: "#E9C46A", tertiary: "#2E8B57", neutral: "#14532D",
  },
  {
    id: "birthday", name: "Birthday", lastDay: "12-26", effect: "party",
    primary: "#FFD166", secondary: "#B388FF", tertiary: "#FF80AB", neutral: "#4A1D8C",
  },
  {
    id: "new-year", name: "New Year", lastDay: "01-02", effect: "fireworks",
    primary: "#FFD166", secondary: "#7B5CD6", tertiary: "#E05297", neutral: "#1B2A6B",
  },
];

const THEME_COLORS = ["primary", "secondary", "tertiary", "neutral"];
const COLOR = /^#[0-9a-f]{6}$/i;
const DATE = /^\d{4}-\d{2}-\d{2}$/;
const MAX_THEME_NAME_LENGTH = 30;
const MAX_THEME_DAYS = 60;

const EMPTY = { announcement: null, disabledFeatures: [], theme: null };

/** What the owner sets on the admin page for every phone: an announcement and features turned off. */
function createConfig({ redis, now = Date.now }) {
  let config = null;
  let loadedAt = 0;

  async function load() {
    if (!redis) return EMPTY;
    if (!config || now() - loadedAt >= FRESH_MS) {
      const [saved] = await redis([["GET", CONFIG_KEY]]);
      config = { ...EMPTY, ...(saved && JSON.parse(saved)) };
      loadedAt = now();
    }
    const current = (item) => (item && item.expiresAtMs > now() ? item : null);
    return { ...config, announcement: current(config.announcement), theme: current(config.theme) };
  }

  async function change(values) {
    const updated = { ...(await load()), ...values };
    await redis([["SET", CONFIG_KEY, JSON.stringify(updated)]]);
    config = updated;
    loadedAt = now();
  }

  return {
    load,

    /** Shows a message, with a button to send a wish if [wishes] is true. Returns false when the text is empty or too long. */
    async announce(text, days, wishes) {
      const trimmed = text.replaceAll("\r\n", "\n").trim();
      if (!trimmed || [...trimmed].length > MAX_ANNOUNCEMENT_LENGTH) return false;
      // Phones show each id once, so the same text can be sent again later.
      await change({ announcement: { id: String(now()), text: trimmed, wishes, expiresAtMs: now() + days * DAY_MS } });
      return true;
    },

    removeAnnouncement: () => change({ announcement: null }),

    /**
     * Dresses every phone up until the end of [lastDay] in India. Takes the id of a ready-made theme,
     * or the name, colours and effect of a new one. Returns false when something isn't right.
     */
    async setTheme({ id, lastDay, ...custom }) {
      const { name, effect, ...colors } = THEMES.find((theme) => theme.id === id) || custom;
      const expiresAtMs = DATE.test(lastDay) ? Date.parse(`${lastDay}T24:00:00+05:30`) : NaN;
      const isValid =
        expiresAtMs > now() && expiresAtMs <= now() + MAX_THEME_DAYS * DAY_MS &&
        typeof name === "string" && name.trim() && name.length <= MAX_THEME_NAME_LENGTH &&
        EFFECTS.some((known) => known.id === effect) &&
        THEME_COLORS.every((key) => COLOR.test(colors[key]));
      if (!isValid) return false;
      const palette = Object.fromEntries(THEME_COLORS.map((key) => [key, colors[key]]));
      await change({ theme: { name: name.trim(), ...palette, effect, expiresAtMs } });
      return true;
    },

    removeTheme: () => change({ theme: null }),

    async setFeature(id, isOn) {
      if (!FEATURES.some((feature) => feature.id === id)) return;
      const others = (await load()).disabledFeatures.filter((other) => other !== id);
      await change({ disabledFeatures: isOn ? others : [...others, id] });
    },
  };
}

module.exports = { EFFECTS, FEATURES, THEMES, MAX_ANNOUNCEMENT_LENGTH, createConfig };
