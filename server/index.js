"use strict";

const http = require("node:http");
const { randomBytes, randomUUID, timingSafeEqual } = require("node:crypto");
const { performance } = require("node:perf_hooks");
const { WebSocket, WebSocketServer } = require("ws");
const { createAdmin } = require("./admin");
const { createCards } = require("./cards");
const { serveSite } = require("./site");

const SESSION_TTL_MS = 8 * 60 * 60 * 1000;
const MAX_GUESTS = 32;
const MAX_BODY_BYTES = 16 * 1024;
const MAX_MESSAGE_BYTES = 1024 * 1024;
const PROTOCOL_VERSION = 1;
const MAX_CHAT_LENGTH = 300;
const MAX_CHAT_MESSAGES = 10;
const CHAT_WINDOW_MS = 10_000;
const PING_MS = 60_000;
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function sendJson(response, status, value) {
  const body = JSON.stringify(value);
  response.writeHead(status, {
    "content-type": "application/json; charset=utf-8",
    "content-length": Buffer.byteLength(body),
    "cache-control": "no-store",
  });
  response.end(body);
}

function readJson(request) {
  return new Promise((resolve, reject) => {
    let body = "";
    let settled = false;
    request.setEncoding("utf8");
    request.on("data", (chunk) => {
      if (settled) return;
      body += chunk;
      if (Buffer.byteLength(body) > MAX_BODY_BYTES) {
        settled = true;
        reject(Object.assign(new Error("Request body is too large"), { status: 413 }));
      }
    });
    request.on("end", () => {
      if (settled) return;
      try {
        resolve(JSON.parse(body));
      } catch {
        settled = true;
        reject(Object.assign(new Error("Invalid JSON"), { status: 400 }));
      }
    });
    request.on("error", (error) => {
      if (!settled) reject(error);
    });
  });
}

function normalizeSettings(settings) {
  const value = settings && typeof settings === "object" ? settings : {};
  return {
    allowGuestsToAddTracks: value.allowGuestsToAddTracks !== false,
    allowGuestsToControlPlayback: value.allowGuestsToControlPlayback === true,
    requireHostApprovalToJoin: value.requireHostApprovalToJoin === true,
  };
}

function baseUrlOf(request, publicUrl) {
  const configuredUrl = publicUrl || process.env.PUBLIC_URL;
  const forwardedProto = request.headers["x-forwarded-proto"]?.split(",")[0]?.trim();
  const protocol = forwardedProto || (request.socket.encrypted ? "https" : "http");
  // Anyone can send any Host header, also one that isn't a host name.
  return configuredUrl
    ? new URL(configuredUrl)
    : URL.parse(`${protocol}://${request.headers.host}`) ?? new URL("http://localhost");
}

function makeWsUrl(request, publicUrl) {
  const base = baseUrlOf(request, publicUrl);
  const wsProtocol = base.protocol === "https:" ? "wss:" : "ws:";
  return `${wsProtocol}//${base.host}/v1/together/ws`;
}

function parsePath(request) {
  try {
    return new URL(request.url, "http://localhost").pathname;
  } catch {
    return null;
  }
}

function safeEqual(left, right) {
  const a = Buffer.from(String(left));
  const b = Buffer.from(String(right));
  return a.length === b.length && timingSafeEqual(a, b);
}

function createTogetherServer({ publicUrl, admin = createAdmin(), pingMs = PING_MS } = {}) {
  const sessions = new Map();
  const codes = new Map();
  const rateLimits = new Map();
  const cards = createCards();

  function purgeExpiredSessions() {
    const now = Date.now();
    for (const [sessionId, session] of sessions) {
      if (session.expiresAt <= now) {
        for (const guest of session.guests.values()) {
          guest.ws.close(1000, "Session expired");
        }
        session.host?.ws.close(1000, "Session expired");
        sessions.delete(sessionId);
        codes.delete(session.code);
      }
    }

    cards.purge();
    for (const [key, limit] of rateLimits) {
      if (limit.resetAt <= now) rateLimits.delete(key);
    }
  }

  /** How many rooms are running and how many people are in them. Who they are stays out of the admin page. */
  function countRooms() {
    const running = [...sessions.values()].filter((session) => session.host);
    const people = running.reduce(
      (sum, session) => sum + 1 + [...session.guests.values()].filter((guest) => !guest.pending).length,
      0,
    );
    return { rooms: running.length, people };
  }

  function isRateLimited(request, route, maximum, windowMs) {
    const forwardedFor = request.headers["x-forwarded-for"];
    const address =
      typeof forwardedFor === "string"
        ? forwardedFor.split(",")[0].trim()
        : request.socket.remoteAddress || "unknown";
    const key = `${route}:${address}`;
    const now = Date.now();
    const current = rateLimits.get(key);
    if (!current || current.resetAt <= now) {
      rateLimits.set(key, { count: 1, resetAt: now + windowMs });
      return false;
    }
    current.count += 1;
    return current.count > maximum;
  }

  function createSession(request, body, response) {
    const hostDisplayName =
      typeof body.hostDisplayName === "string" ? body.hostDisplayName.trim().slice(0, 48) : "";
    if (!hostDisplayName) {
      sendJson(response, 400, { ok: false, error: "Host display name is required" });
      return;
    }

    let code;
    do {
      code = Array.from(randomBytes(10), (byte) => CODE_ALPHABET[byte & 31]).join("");
    } while (codes.has(code));

    const sessionId = randomUUID();
    const session = {
      sessionId,
      code,
      hostKey: randomBytes(32).toString("base64url"),
      guestKey: randomBytes(32).toString("base64url"),
      hostDisplayName,
      settings: normalizeSettings(body.settings),
      host: null,
      guests: new Map(),
      bannedClientIds: new Set(),
      lastRoomState: null,
      expiresAt: Date.now() + SESSION_TTL_MS,
    };
    sessions.set(sessionId, session);
    codes.set(code, sessionId);

    sendJson(response, 201, {
      sessionId,
      code,
      hostKey: session.hostKey,
      guestKey: session.guestKey,
      wsUrl: makeWsUrl(request, publicUrl),
      settings: session.settings,
    });
  }

  function resolveSession(request, body, response) {
    const code = typeof body.code === "string" ? body.code.trim().toUpperCase() : "";
    const sessionId = codes.get(code);
    const session = sessionId ? sessions.get(sessionId) : null;
    if (!session || session.expiresAt <= Date.now()) {
      sendJson(response, 404, { ok: false, error: "Session not found" });
      return;
    }

    sendJson(response, 200, {
      sessionId: session.sessionId,
      guestKey: session.guestKey,
      wsUrl: makeWsUrl(request, publicUrl),
      settings: session.settings,
    });
  }

  const server = http.createServer(async (request, response) => {
    const path = parsePath(request);
    if (path === null) {
      sendJson(response, 400, { ok: false, error: "Invalid request URL" });
      return;
    }
    // Uptime monitors ask with HEAD.
    if ((request.method === "GET" || request.method === "HEAD") && path === "/health") {
      sendJson(response, 200, { ok: true });
      return;
    }

    if (cards.isUpload(request, path)) {
      if (isRateLimited(request, "card", 30, 60 * 60_000)) {
        sendJson(response, 429, { ok: false, error: "Too many requests" });
        return;
      }
      const id = await cards.add(request).catch(() => null);
      if (id) sendJson(response, 201, { id });
      else sendJson(response, 400, { ok: false, error: "Not a share card" });
      return;
    }

    const adminRoute = admin.route(request, path, countRooms());
    if (adminRoute) {
      // Generous, because phones on one mobile network can share an address.
      if (isRateLimited(request, "admin", 6000, 60 * 60_000)) {
        sendJson(response, 429, { ok: false, error: "Too many requests" });
        return;
      }
      await adminRoute(response);
      return;
    }

    if (cards.serve(request, path, response, baseUrlOf(request, publicUrl).origin)) return;
    if (serveSite(request, path, response)) return;

    if (request.method !== "POST" || ![
      "/v1/together/sessions",
      "/v1/together/sessions/resolve",
    ].includes(path)) {
      sendJson(response, 404, { ok: false, error: "Not found" });
      return;
    }

    const isResolve = path.endsWith("/resolve");
    if (isRateLimited(request, isResolve ? "resolve" : "create", isResolve ? 60 : 20, isResolve ? 60_000 : 60 * 60_000)) {
      sendJson(response, 429, { ok: false, error: "Too many requests" });
      return;
    }

    try {
      const body = await readJson(request);
      if (!body || typeof body !== "object" || Array.isArray(body)) {
        sendJson(response, 400, { ok: false, error: "Invalid request" });
        return;
      }
      purgeExpiredSessions();
      if (isResolve) {
        resolveSession(request, body, response);
      } else {
        createSession(request, body, response);
      }
    } catch (error) {
      if (!response.headersSent) {
        sendJson(response, error.status || 400, { ok: false, error: error.message || "Invalid request" });
      }
    }
  });

  const webSockets = new WebSocketServer({
    noServer: true,
    maxPayload: MAX_MESSAGE_BYTES,
  });

  server.on("upgrade", (request, socket, head) => {
    const path = parsePath(request);
    if (path !== "/v1/together/ws") {
      const status = path === null ? "400 Bad Request" : "404 Not Found";
      socket.on("error", () => socket.destroy());
      socket.end(`HTTP/1.1 ${status}\r\nConnection: close\r\n\r\n`);
      return;
    }
    webSockets.handleUpgrade(request, socket, head, (ws) => {
      webSockets.emit("connection", ws, request);
    });
  });

  function send(ws, value) {
    if (ws?.readyState === WebSocket.OPEN) ws.send(JSON.stringify(value));
  }

  function removeGuest(session, guest, reason, closeSocket = true) {
    if (!session.guests.delete(guest.participantId)) return;
    if (session.host) {
      send(session.host.ws, {
        type: "participant_left",
        sessionId: session.sessionId,
        participantId: guest.participantId,
        reason: reason || null,
      });
    }
    if (closeSocket && guest.ws.readyState === WebSocket.OPEN) {
      guest.ws.close(1000, reason || "Disconnected");
    }
  }

  /** Passes a message on to everyone in the room, the sender too, so that all see the same order. Nothing is kept. */
  function chat(peer, guest, message) {
    const { session } = peer;
    const text = typeof message.text === "string" ? message.text.trim() : "";
    if (!text || [...text].length > MAX_CHAT_LENGTH) return;
    const now = Date.now();
    if (peer.chatLimit.resetAt <= now) peer.chatLimit = { count: 0, resetAt: now + CHAT_WINDOW_MS };
    peer.chatLimit.count += 1;
    if (peer.chatLimit.count > MAX_CHAT_MESSAGES) return;

    const chatMessage = {
      type: "chat_message",
      sessionId: session.sessionId,
      id: randomUUID(),
      participantId: guest ? guest.participantId : session.host.participantId,
      name: guest ? guest.name : session.hostDisplayName,
      isHost: !guest,
      text,
    };
    // Older versions of the app leave the room when they get a message they don't know.
    for (const member of [session.host, ...session.guests.values()]) {
      if (member?.supportsChat && !member.pending) send(member.ws, chatMessage);
    }
  }

  function handleMessage(peer, message) {
    const session = peer.session;
    const messageSessionId =
      message.type === "room_state" ? message.state?.sessionId : message.sessionId;
    if (!session || messageSessionId !== session.sessionId) return;
    session.expiresAt = Date.now() + SESSION_TTL_MS;

    if (message.type === "heartbeat_ping") {
      send(peer.ws, {
        type: "heartbeat_pong",
        sessionId: session.sessionId,
        pingId: message.pingId,
        clientElapsedRealtimeMs: message.clientElapsedRealtimeMs,
        serverElapsedRealtimeMs: Math.floor(performance.now()),
      });
      return;
    }

    if (peer.role === "host") {
      if (message.type === "chat_send") {
        chat(peer, null, message);
        return;
      }

      if (message.type === "room_state" && message.state?.sessionId === session.sessionId) {
        session.lastRoomState = message.state;
        session.settings = normalizeSettings(message.state.settings);
        for (const guest of session.guests.values()) {
          const state = guest.pending
            ? {
                ...message.state,
                queue: [],
                queueHash: "",
                currentIndex: 0,
                isPlaying: false,
                positionMs: 0,
              }
            : message.state;
          send(guest.ws, { type: "room_state", state });
        }
        return;
      }

      if (message.type === "join_decision") {
        const guest = session.guests.get(message.participantId);
        if (!guest?.pending) return;
        const approved = message.approved === true;
        guest.pending = !approved;
        guest.joined = approved;
        send(guest.ws, {
          type: "join_decision",
          sessionId: session.sessionId,
          participantId: guest.participantId,
          approved,
        });
        if (approved && session.lastRoomState) {
          send(guest.ws, { type: "room_state", state: session.lastRoomState });
        }
        if (!approved) removeGuest(session, guest, "Not approved");
        return;
      }

      if (message.type === "kick" || message.type === "ban") {
        const guest = session.guests.get(message.participantId);
        if (!guest) return;
        // A guest without an id can only be removed. Banning "" would keep out everyone else without one.
        if (message.type === "ban" && guest.clientId) session.bannedClientIds.add(guest.clientId);
        send(guest.ws, {
          type: message.type,
          sessionId: session.sessionId,
          participantId: guest.participantId,
          reason: typeof message.reason === "string" ? message.reason.slice(0, 120) : null,
        });
        removeGuest(session, guest, message.type === "ban" ? "Banned" : "Kicked");
      }
      return;
    }

    const guest = session.guests.get(peer.participantId);
    if (!guest) return;

    if (message.type === "chat_send") {
      if (!guest.pending) chat(peer, guest, message);
      return;
    }

    if (message.type === "client_leave") {
      if (message.participantId === guest.participantId) removeGuest(session, guest, "Left");
      return;
    }

    if (
      (message.type === "control_request" || message.type === "add_track_request") &&
      message.participantId === guest.participantId &&
      !guest.pending
    ) {
      send(session.host?.ws, message);
    }
  }

  // A phone that loses its network never says goodbye. Closing its silent connection tells the room that it left.
  const answeredPing = new WeakSet();
  const pingTimer = setInterval(() => {
    for (const ws of webSockets.clients) {
      if (answeredPing.delete(ws)) ws.ping();
      else ws.terminate();
    }
  }, pingMs);
  pingTimer.unref();

  webSockets.on("connection", (ws) => {
    answeredPing.add(ws);
    ws.on("pong", () => answeredPing.add(ws));
    const peer = { ws, session: null, role: null, participantId: null, chatLimit: { count: 0, resetAt: 0 } };
    const helloTimeout = setTimeout(() => {
      send(ws, { type: "server_error", sessionId: null, message: "Handshake timed out" });
      ws.close(1008, "Handshake required");
    }, 10_000);
    helloTimeout.unref();

    // Without a listener, a bad frame or oversized message would end the process.
    // The "close" event that follows does the cleanup.
    ws.on("error", (error) => {
      console.warn(`WebSocket error: ${error.message}`);
    });

    ws.on("message", (data, isBinary) => {
      try {
        onMessage(data, isBinary);
      } catch (error) {
        console.error("Failed to handle message", error);
        send(ws, { type: "server_error", sessionId: null, message: "Invalid message" });
        ws.close(1008, "Invalid message");
      }
    });

    function onMessage(data, isBinary) {
      if (isBinary) {
        ws.close(1003, "Text messages required");
        return;
      }

      let message;
      try {
        message = JSON.parse(data.toString());
        if (!message || typeof message !== "object" || Array.isArray(message)) {
          throw new TypeError("Message must be a JSON object");
        }
      } catch {
        send(ws, { type: "server_error", sessionId: null, message: "Invalid message" });
        ws.close(1008, "Invalid message");
        return;
      }

      if (!peer.session) {
        clearTimeout(helloTimeout);
        if (message.type !== "client_hello" || message.protocolVersion !== PROTOCOL_VERSION) {
          send(ws, {
            type: "server_error",
            sessionId: message.sessionId || null,
            message: "Unsupported protocol version",
          });
          ws.close(1008, "Invalid handshake");
          return;
        }

        purgeExpiredSessions();
        const session = sessions.get(message.sessionId);
        if (!session) {
          send(ws, {
            type: "server_error",
            sessionId: message.sessionId,
            message: "Session not found",
          });
          ws.close(1008, "Session not found");
          return;
        }

        const isHost = safeEqual(message.sessionKey, session.hostKey);
        const isGuest = safeEqual(message.sessionKey, session.guestKey);
        if ((!isHost && !isGuest) || (isHost && session.host)) {
          send(ws, {
            type: "server_error",
            sessionId: session.sessionId,
            message: "Invalid session",
          });
          ws.close(1008, "Invalid session");
          return;
        }

        peer.session = session;
        peer.role = isHost ? "host" : "guest";
        const supportsChat = message.supportsChat === true;
        const clientId =
          typeof message.clientId === "string" ? message.clientId.slice(0, 64) : "";
        const displayName =
          typeof message.displayName === "string" && message.displayName.trim()
            ? message.displayName.trim().slice(0, 48)
            : "Guest";

        if (isHost) {
          session.host = { ws, participantId: randomUUID(), supportsChat };
          send(ws, {
            type: "server_welcome",
            protocolVersion: PROTOCOL_VERSION,
            sessionId: session.sessionId,
            participantId: session.host.participantId,
            role: "HOST",
            isPending: false,
            settings: session.settings,
            supportsChat,
          });
          for (const guest of session.guests.values()) {
            if (guest.pending) {
              send(ws, {
                type: "join_request",
                sessionId: session.sessionId,
                participant: participantFor(guest),
              });
            } else {
              send(ws, {
                type: "participant_joined",
                sessionId: session.sessionId,
                participant: participantFor(guest),
              });
            }
          }
          return;
        }

        if (session.bannedClientIds.has(clientId) || session.guests.size >= MAX_GUESTS) {
          send(ws, {
            type: "server_error",
            sessionId: session.sessionId,
            message: session.bannedClientIds.has(clientId) ? "You are banned from this session" : "Session is full",
          });
          ws.close(1008, "Join denied");
          return;
        }

        const guest = {
          ws,
          participantId: randomUUID(),
          clientId,
          name: displayName,
          supportsChat,
          pending: session.settings.requireHostApprovalToJoin,
          joined: !session.settings.requireHostApprovalToJoin,
        };
        peer.participantId = guest.participantId;
        session.guests.set(guest.participantId, guest);
        send(ws, {
          type: "server_welcome",
          protocolVersion: PROTOCOL_VERSION,
          sessionId: session.sessionId,
          participantId: guest.participantId,
          role: "GUEST",
          isPending: guest.pending,
          settings: session.settings,
          supportsChat,
        });

        if (session.host) {
          send(session.host.ws, {
            type: guest.pending ? "join_request" : "participant_joined",
            sessionId: session.sessionId,
            participant: participantFor(guest),
          });
        }
        if (!guest.pending && session.lastRoomState) {
          send(ws, { type: "room_state", state: session.lastRoomState });
        }
        return;
      }

      handleMessage(peer, message);
    }

    ws.on("close", () => {
      clearTimeout(helloTimeout);
      const session = peer.session;
      if (!session) return;

      if (peer.role === "host" && session.host?.ws === ws) {
        session.host = null;
        for (const guest of session.guests.values()) {
          send(guest.ws, {
            type: "server_error",
            sessionId: session.sessionId,
            message: "Host is offline",
            code: "HOST_OFFLINE",
          });
          guest.ws.close(1000, "Host is offline");
        }
        session.guests.clear();
        sessions.delete(session.sessionId);
        codes.delete(session.code);
      } else if (peer.role === "guest") {
        const guest = session.guests.get(peer.participantId);
        if (guest) removeGuest(session, guest, "Disconnected", false);
      }
    });
  });

  function participantFor(guest) {
    return {
      id: guest.participantId,
      name: guest.name,
      isHost: false,
      isPending: guest.pending,
      isConnected: true,
    };
  }

  const expiryTimer = setInterval(purgeExpiredSessions, 60_000);
  expiryTimer.unref();

  return {
    httpServer: server,
    async close() {
      clearInterval(expiryTimer);
      clearInterval(pingTimer);
      for (const ws of webSockets.clients) ws.terminate();
      await new Promise((resolve) => {
        if (!server.listening) return resolve();
        server.close(resolve);
      });
    },
  };
}

if (require.main === module) {
  const admin = createAdmin();
  const service = createTogetherServer({ admin });
  // Render sends this before it stops the server for a new version or to let it sleep.
  process.once("SIGTERM", async () => {
    await admin.flush().catch((error) => console.error(`Failed to save usage: ${error.message}`));
    process.exit(0);
  });
  const port = Number(process.env.PORT) || 10_000;
  service.httpServer.listen(port, "0.0.0.0", () => {
    console.log(`Auralis Together server listening on ${port}`);
  });
}

module.exports = { createTogetherServer };
