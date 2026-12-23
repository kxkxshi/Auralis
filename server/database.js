"use strict";

/** Sends commands to an Upstash Redis database. Returns null when no database is set up. */
function connectDatabase({
  url = process.env.UPSTASH_REDIS_REST_URL,
  token = process.env.UPSTASH_REDIS_REST_TOKEN,
} = {}) {
  if (!url?.trim() || !token?.trim()) return null;
  return async function redis(commands) {
    const response = await fetch(`${url.trim().replace(/\/+$/, "")}/pipeline`, {
      method: "POST",
      headers: { authorization: `Bearer ${token.trim()}`, "content-type": "application/json" },
      body: JSON.stringify(commands),
      signal: AbortSignal.timeout(10_000),
    });
    if (!response.ok) throw new Error(`The database answered ${response.status}`);
    const results = await response.json();
    const failed = results.find((result) => result.error);
    if (failed) throw new Error(failed.error);
    return results.map((result) => result.result);
  };
}

module.exports = { connectDatabase };
