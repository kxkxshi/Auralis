"use strict";

const LOOKUP_URL = "https://www.youtube.com/oembed";
const SONG_ID = /^[\w-]{11}$/;
const HOSTS = ["youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com"];

/** Returns the id in a YouTube or YouTube Music link to one song, or null. */
function songIdOf(link) {
  const url = URL.parse(/^https?:\/\//i.test(link.trim()) ? link.trim() : `https://${link.trim()}`);
  if (!url) return null;
  let id = null;
  if (url.hostname === "youtu.be") id = url.pathname.slice(1);
  else if (HOSTS.includes(url.hostname)) id = url.searchParams.get("v") ?? url.pathname.match(/^\/(?:shorts|live|embed)\/([^/]+)/)?.[1];
  return id && SONG_ID.test(id) ? id : null;
}

/** Looks up songs by their link, so that the admin page and the app can show a title and an artist. */
function createSongLookup({ url = LOOKUP_URL } = {}) {
  /** Returns null when the link isn't one of a song that exists. */
  return async function findSong(link) {
    const id = songIdOf(link);
    if (!id) return null;
    const query = new URLSearchParams({ format: "json", url: `https://www.youtube.com/watch?v=${id}` });
    let details = {};
    try {
      const response = await fetch(`${url}?${query}`, { signal: AbortSignal.timeout(10_000) });
      if (response.status === 400 || response.status === 404) return null;
      // Some songs can't be shown on websites, which says nothing about the app. It finds the title by itself.
      if (response.ok) details = await response.json();
    } catch (error) {
      // No answer, or a page instead of one, for example when YouTube asks for consent.
      console.error(`Failed to look up a song: ${error.message}`);
    }
    const { title, author_name: artist } = details;
    return { id, title: String(title ?? "").slice(0, 200), artist: String(artist ?? "").replace(/ - Topic$/, "").slice(0, 100) };
  };
}

module.exports = { createSongLookup, songIdOf };
