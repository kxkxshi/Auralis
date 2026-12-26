"use strict";

const UPDATE_URL = "https://raw.githubusercontent.com/kxkxshi/Auralis/main/update.json";
const FRESH_MS = 60_000;

/** Reads which version the app offers as an update. Phones read the same file. */
function createLatestVersion({ url = UPDATE_URL, now = Date.now } = {}) {
  let latest = null;
  let loadedAt = 0;

  /** Returns the last known version when GitHub can't be reached, or null when there is none. */
  return async function latestVersion() {
    if (latest && now() - loadedAt < FRESH_MS) return latest;
    try {
      const response = await fetch(url, { signal: AbortSignal.timeout(10_000) });
      if (!response.ok) throw new Error(`GitHub answered ${response.status}`);
      const { versionCode, versionName, notes = "" } = await response.json();
      if (!Number.isInteger(versionCode)) throw new Error("There is no version code");
      latest = { versionCode, versionName: String(versionName), notes: String(notes) };
      loadedAt = now();
    } catch (error) {
      console.error(`Failed to read the latest version: ${error.message}`);
    }
    return latest;
  };
}

module.exports = { createLatestVersion };
