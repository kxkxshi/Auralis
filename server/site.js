"use strict";

const { createHash } = require("node:crypto");
const { readFileSync } = require("node:fs");
const { join } = require("node:path");

// GitHub Pages sends visitors of kxkxshi.github.io/Auralis-Play to this path on the domain.
const OLD_PREFIX = /^\/Auralis-Play(?=\/|$)/i;

function load(file, type, maxAge) {
  const data = readFileSync(join(__dirname, "site", file));
  const etag = `"${createHash("sha256").update(data).digest("base64url").slice(0, 16)}"`;
  return { data, type, maxAge, etag };
}

const home = load("index.html", "text/html; charset=utf-8", 300);
const song = load("song/index.html", "text/html; charset=utf-8", 300);
const joinPage = load("join/index.html", "text/html; charset=utf-8", 300);
const notFound = load("not-found.html", "text/html; charset=utf-8", 300);
const logo = load("Auralis.png", "image/png", 86_400);

const FILES = new Map([
  ["/", home],
  ["/index.html", home],
  ["/song", song],
  ["/song/", song],
  ["/Auralis.png", logo],
  ["/robots.txt", load("robots.txt", "text/plain; charset=utf-8", 300)],
  ["/site.css", load("site.css", "text/css; charset=utf-8", 300)],
  ...["together", "lyrics", "lyric-card", "library"].map((name) => (
    [`/shots/${name}.webp`, load(`shots/${name}.webp`, "image/webp", 86_400)]
  )),
  // The font of the website and the admin page.
  ["/fonts/poppins-400.woff2", load("fonts/poppins-400.woff2", "font/woff2", 31_536_000)],
  ["/fonts/poppins-600.woff2", load("fonts/poppins-600.woff2", "font/woff2", 31_536_000)],
]);

// Listen Together codes, which the app shares as /join/<code>.
const JOIN_PATH = /^\/join\/[A-Z2-9]{10}\/?$/i;

/** Answers requests for the website's pages, and with a page for browsers when there is none. Returns false for any other request. */
function serveSite(request, path, response) {
  if (request.method !== "GET" && request.method !== "HEAD") return false;
  const file = JOIN_PATH.test(path) ? joinPage : FILES.get(path.replace(OLD_PREFIX, "") || "/");
  // The app reads errors as JSON. Only browsers ask for a page.
  const isBrowser = request.headers.accept?.includes("text/html") && !path.startsWith("/v1/");
  if (!file && !isBrowser) return false;
  if (file) send(request, response, 200, file);
  else send(request, response, 404, notFound);
  return true;
}

function send(request, response, status, file) {
  const headers = { "cache-control": `public, max-age=${file.maxAge}`, etag: file.etag };
  // A browser that already has this version doesn't need to download it again. Proxies may mark the tag as weak.
  const known = request.headers["if-none-match"]?.split(",").map((tag) => tag.trim().replace(/^W\//, ""));
  if (status === 200 && known?.includes(file.etag)) {
    response.writeHead(304, headers);
    response.end();
    return;
  }
  response.writeHead(status, {
    ...headers,
    "content-type": file.type,
    "content-length": file.data.length,
    "x-content-type-options": "nosniff",
  });
  response.end(request.method === "HEAD" ? undefined : file.data);
}

module.exports = { serveSite };
