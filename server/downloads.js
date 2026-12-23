"use strict";

const RELEASES_URL = "https://api.github.com/repos/kxkxshi/Auralis/releases?per_page=100";
const FRESH_MS = 10 * 60_000;

// Test downloads from before the app was shared, which the owner doesn't want to count.
const DOWNLOADS_BEFORE_SHARING = 13;

/** Adds up the APK downloads of every published release. GitHub starts each release at 0. */
function createDownloads({ url = RELEASES_URL, now = Date.now } = {}) {
  let latest = null;
  let loadedAt = 0;

  async function load() {
    const response = await fetch(url, {
      headers: { accept: "application/vnd.github+json", "user-agent": "auralis-server" },
      signal: AbortSignal.timeout(10_000),
    });
    if (!response.ok) throw new Error(`GitHub answered ${response.status}`);
    const total = (await response.json())
      .filter((release) => !release.draft)
      .flatMap((release) => release.assets)
      .filter((asset) => asset.name.endsWith(".apk"))
      .reduce((sum, asset) => sum + asset.download_count, 0);
    return { total, counted: Math.max(0, total - DOWNLOADS_BEFORE_SHARING) };
  }

  /** Returns the last known numbers when GitHub can't be reached, or null when there are none. */
  return async function downloads() {
    if (latest && now() - loadedAt < FRESH_MS) return latest;
    try {
      latest = await load();
      loadedAt = now();
    } catch (error) {
      console.error(`Failed to read the download count: ${error.message}`);
    }
    return latest;
  };
}

module.exports = { createDownloads };
