"use strict";

const CONFIG_KEY = "config";
const FRESH_MS = 60_000;
const DAY_MS = 24 * 60 * 60 * 1000;
const MAX_ANNOUNCEMENT_LENGTH = 300;

// The ids are the ones the app knows, in RemoteConfig.kt.
const FEATURES = [
  { id: "together", name: "Listen Together" },
  { id: "chat", name: "Listen Together chat" },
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
const DATE_TIME = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/;
const MAX_THEME_NAME_LENGTH = 30;
const MAX_THEME_DAYS = 60;

const HOUR_MS = 60 * 60 * 1000;
const MAX_NOTE_LENGTH = 120;
const MAX_MAINTENANCE_LENGTH = 200;
const MAX_UPDATE_NOTES_LENGTH = 600;
const MAX_PICKS = 50;
const MAX_SONG_DAYS = 30;

const EMPTY = {
  announcement: null,
  disabledFeatures: [],
  theme: null,
  songOfDay: null,
  picks: [],
  maintenance: null,
  update: null,
  requiredVersion: null,
};

const cleanText = (text) => text.replaceAll("\r\n", "\n").trim();
const lengthOf = (text) => [...text].length;

/** The end of that day in India, or NaN. */
const endOfDay = (date) => (DATE.test(date) ? Date.parse(`${date}T24:00:00+05:30`) : NaN);
/** A moment from a form's date and time field, which the owner fills in with the time in India, or NaN. */
const momentOf = (dateTime) => (DATE_TIME.test(dateTime) ? Date.parse(`${dateTime}:00+05:30`) : NaN);

/** What the owner sets on the admin page for every phone. */
function createConfig({ redis, now = Date.now }) {
  let config = null;
  let loadedAt = 0;
  let lastChange = Promise.resolve();

  async function load() {
    if (!redis) return EMPTY;
    if (!config || now() - loadedAt >= FRESH_MS) {
      const [saved] = await redis([["GET", CONFIG_KEY]]);
      config = { ...EMPTY, ...(saved && JSON.parse(saved)) };
      loadedAt = now();
    }
    const current = (item) => (item && item.expiresAtMs > now() ? item : null);
    return {
      ...config,
      announcement: current(config.announcement),
      theme: current(config.theme),
      songOfDay: current(config.songOfDay),
      maintenance: current(config.maintenance),
    };
  }

  /**
   * Saves the values that [valuesFor] returns for the current config, or nothing when it returns null.
   * Changes wait for each other, so that two at the same time don't undo one another. Returns whether it saved.
   */
  function change(valuesFor) {
    const result = lastChange.then(async () => {
      const current = await load();
      const values = valuesFor(current);
      if (!values) return false;
      const updated = { ...current, ...values };
      await redis([["SET", CONFIG_KEY, JSON.stringify(updated)]]);
      config = updated;
      loadedAt = now();
      return true;
    });
    lastChange = result.catch(() => {});
    return result;
  }

  return {
    load,

    /** Shows a message, with a button to send a wish if [wishes] is true. Returns false when the text is empty or too long. */
    async announce(text, days, wishes) {
      const trimmed = cleanText(text);
      if (!trimmed || lengthOf(trimmed) > MAX_ANNOUNCEMENT_LENGTH) return false;
      // Phones show each id once, so the same text can be sent again later.
      return change(() => ({
        announcement: { id: String(now()), text: trimmed, wishes, expiresAtMs: now() + days * DAY_MS },
      }));
    },

    removeAnnouncement: () => change(() => ({ announcement: null })),

    /**
     * Dresses every phone up until the end of [lastDay] in India. Takes the id of a ready-made theme,
     * or the name, colours and effect of a new one. Returns false when something isn't right.
     */
    async setTheme({ id, lastDay, ...custom }) {
      const { name, effect, ...colors } = THEMES.find((theme) => theme.id === id) || custom;
      const expiresAtMs = endOfDay(lastDay);
      const isValid =
        expiresAtMs > now() && expiresAtMs <= now() + MAX_THEME_DAYS * DAY_MS &&
        typeof name === "string" && name.trim() && name.length <= MAX_THEME_NAME_LENGTH &&
        EFFECTS.some((known) => known.id === effect) &&
        THEME_COLORS.every((key) => COLOR.test(colors[key]));
      if (!isValid) return false;
      const palette = Object.fromEntries(THEME_COLORS.map((key) => [key, colors[key]]));
      return change(() => ({ theme: { name: name.trim(), ...palette, effect, expiresAtMs } }));
    },

    removeTheme: () => change(() => ({ theme: null })),

    async setFeature(id, isOn) {
      if (!FEATURES.some((feature) => feature.id === id)) return;
      await change(({ disabledFeatures }) => {
        const others = disabledFeatures.filter((other) => other !== id);
        return { disabledFeatures: isOn ? others : [...others, id] };
      });
    },

    /** Puts a song on everyone's home screen until the end of [lastDay] in India. Returns false when something isn't right. */
    async setSongOfDay(song, note, lastDay) {
      const expiresAtMs = endOfDay(lastDay);
      const trimmed = cleanText(note);
      const isValid =
        expiresAtMs > now() && expiresAtMs <= now() + MAX_SONG_DAYS * DAY_MS && lengthOf(trimmed) <= MAX_NOTE_LENGTH;
      if (!isValid) return false;
      return change(() => ({ songOfDay: { ...song, note: trimmed, expiresAtMs } }));
    },

    removeSongOfDay: () => change(() => ({ songOfDay: null })),

    /** Adds songs at the end of the picks, without the ones that are already there. Returns false when it gets too long. */
    addPicks: (songs) => change((current) => {
      const picks = [...new Map([...current.picks, ...songs].map((song) => [song.id, song])).values()];
      return picks.length > MAX_PICKS ? null : { picks };
    }),

    removePick: (id) => change(({ picks }) => ({ picks: picks.filter((song) => song.id !== id) })),

    /** Moves a pick one place up. */
    raisePick: (id) => change((current) => {
      const picks = [...current.picks];
      const index = picks.findIndex((song) => song.id === id);
      if (index < 1) return null;
      [picks[index - 1], picks[index]] = [picks[index], picks[index - 1]];
      return { picks };
    }),

    /** Shows [text] in the app in place of its own error messages. Returns false when the text is empty or too long. */
    async setMaintenance(text, hours) {
      const trimmed = cleanText(text);
      if (!trimmed || lengthOf(trimmed) > MAX_MAINTENANCE_LENGTH) return false;
      return change(() => ({ maintenance: { text: trimmed, expiresAtMs: now() + hours * HOUR_MS } }));
    },

    removeMaintenance: () => change(() => ({ maintenance: null })),

    /**
     * Changes the update pop-up for the version with [versionCode] only, so that the next version starts normal.
     * [when] is "now", "later" with the time in India in [showFrom], or "never". Returns false when something isn't right.
     */
    async setUpdate(versionCode, { notes, when, showFrom }) {
      const trimmed = cleanText(notes);
      const showFromMs = when === "later" ? momentOf(showFrom) : 0;
      if (Number.isNaN(showFromMs) || lengthOf(trimmed) > MAX_UPDATE_NOTES_LENGTH) return false;
      return change(() => ({ update: { versionCode, notes: trimmed, showFromMs, hidden: when === "never" } }));
    },

    removeUpdate: () => change(() => ({ update: null })),

    /** Phones with an older version than this have to update before they can go on. Null lets everyone go on. */
    setRequiredVersion: (requiredVersion) => change(() => ({ requiredVersion })),
  };
}

module.exports = {
  EFFECTS,
  FEATURES,
  THEMES,
  MAX_ANNOUNCEMENT_LENGTH,
  MAX_MAINTENANCE_LENGTH,
  MAX_NOTE_LENGTH,
  MAX_PICKS,
  MAX_SONG_DAYS,
  MAX_THEME_DAYS,
  MAX_UPDATE_NOTES_LENGTH,
  createConfig,
};
