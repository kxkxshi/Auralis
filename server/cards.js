"use strict";

const { randomBytes } = require("node:crypto");

// Snapchat picks a card up while it is being shared, so cards only need to live briefly.
const CARD_TTL_MS = 60 * 60 * 1000;
const MAX_CARDS = 50;
const MAX_CARD_BYTES = 1024 * 1024;
const CARD_SIDE = 400;
const SONG_PAGE = "https://kxkxshi.github.io/Auralis-Play/song/";
const PNG_START = Buffer.from("89504e470d0a1a0a0000000d49484452", "hex");

const UPLOAD_PATH = /^\/v1\/cards\/?$/;
const IMAGE_PATH = /^\/cards\/([\w-]{22})\.png$/;
const SONG_PATH = /^\/song\/([\w-]{11})\/([\w-]{22})$/;

function isCard(data) {
  return (
    data.length > 24 &&
    data.subarray(0, PNG_START.length).equals(PNG_START) &&
    data.readUInt32BE(16) === CARD_SIDE &&
    data.readUInt32BE(20) === CARD_SIDE
  );
}

async function readBytes(request) {
  const chunks = [];
  let size = 0;
  for await (const chunk of request) {
    size += chunk.length;
    if (size > MAX_CARD_BYTES) return null;
    chunks.push(chunk);
  }
  return Buffer.concat(chunks);
}

/** The ids are limited to letters, digits, "-" and "_", so they need no escaping. */
function songPage(songId, imageUrl) {
  const target = `${SONG_PAGE}?v=${songId}`;
  const image = imageUrl
    ? `<meta property="og:image" content="${imageUrl}">
<meta property="snapchat:sticker" content="${imageUrl}">`
    : "";
  // A script and not an HTTP redirect, because Snapchat has to read the tags on this page.
  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex">
<title>Listen on Auralis</title>
<meta property="og:site_name" content="Auralis">
<meta property="og:title" content="Listen on Auralis">
${image}
</head>
<body>
<p><a href="${target}">Open this song in Auralis</a></p>
<script>location.replace("${target}");</script>
</body>
</html>
`;
}

/**
 * Holds share cards in memory for a short time, so that Snapchat can put one on a snap together
 * with a link to its song. The song link keeps working after its card is gone.
 */
function createCards() {
  const cards = new Map();

  function purge() {
    const now = Date.now();
    for (const [id, card] of cards) {
      if (card.expiresAt <= now) cards.delete(id);
    }
  }

  function find(id) {
    const card = cards.get(id);
    return card && card.expiresAt > Date.now() ? card : null;
  }

  return {
    purge,
    isUpload: (request, path) => request.method === "POST" && UPLOAD_PATH.test(path),

    /** Returns the new card's id, or null when the upload isn't a card. */
    async add(request) {
      const data = await readBytes(request);
      if (!data || !isCard(data)) return null;
      purge();
      // A Map keeps insertion order, so the first key is the oldest card.
      if (cards.size >= MAX_CARDS) cards.delete(cards.keys().next().value);
      const id = randomBytes(16).toString("base64url");
      cards.set(id, { data, expiresAt: Date.now() + CARD_TTL_MS });
      return id;
    },

    /** Answers requests for card pictures and song pages. Returns false for any other request. */
    serve(request, path, response, baseUrl) {
      if (request.method !== "GET" && request.method !== "HEAD") return false;

      const image = IMAGE_PATH.exec(path);
      const card = image && find(image[1]);
      if (card) {
        response.writeHead(200, {
          "content-type": "image/png",
          "content-length": card.data.length,
          "x-content-type-options": "nosniff",
          "cache-control": "public, max-age=3600",
        });
        response.end(request.method === "HEAD" ? undefined : card.data);
        return true;
      }

      const song = SONG_PATH.exec(path);
      if (!song) return false;
      const [, songId, cardId] = song;
      const html = songPage(songId, find(cardId) && `${baseUrl}/cards/${cardId}.png`);
      response.writeHead(200, {
        "content-type": "text/html; charset=utf-8",
        "content-length": Buffer.byteLength(html),
        "cache-control": "no-store",
      });
      response.end(request.method === "HEAD" ? undefined : html);
      return true;
    },
  };
}

module.exports = { createCards };
