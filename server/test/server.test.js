"use strict";

const assert = require("node:assert/strict");
const net = require("node:net");
const { after, before, test } = require("node:test");
const WebSocket = require("ws");
const { createTogetherServer } = require("../index");

let service;
let baseUrl;

before(async () => {
  service = createTogetherServer();
  await new Promise((resolve) => service.httpServer.listen(0, "127.0.0.1", resolve));
  const { port } = service.httpServer.address();
  baseUrl = `http://127.0.0.1:${port}`;
});

after(async () => {
  await service.close();
});

function waitForMessage(ws, type) {
  return new Promise((resolve, reject) => {
    const timeout = setTimeout(() => {
      ws.off("message", onMessage);
      reject(new Error(`Timed out waiting for ${type}`));
    }, 3000);
    const onMessage = (data) => {
      const message = JSON.parse(data.toString());
      if (message.type !== type) return;
      clearTimeout(timeout);
      ws.off("message", onMessage);
      resolve(message);
    };
    ws.on("message", onMessage);
  });
}

async function openSocket(url) {
  const ws = new WebSocket(url);
  await new Promise((resolve, reject) => {
    ws.once("open", resolve);
    ws.once("error", reject);
  });
  return ws;
}

async function createSession(settings = {}) {
  const response = await fetch(`${baseUrl}/v1/together/sessions`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ hostDisplayName: "Host", settings }),
  });
  return response.json();
}

function waitForClose(ws) {
  return new Promise((resolve) => {
    ws.on("error", () => {});
    ws.once("close", resolve);
  });
}

function sendRaw(payload) {
  const { port } = service.httpServer.address();
  return new Promise((resolve, reject) => {
    let response = "";
    const socket = net.connect(port, "127.0.0.1", () => socket.write(payload));
    socket.setTimeout(3000, () => socket.destroy(new Error("No response")));
    socket.on("data", (chunk) => {
      response += chunk;
      socket.end();
    });
    socket.on("close", () => resolve(response));
    socket.on("error", reject);
  });
}

async function assertHealthy() {
  assert.equal((await fetch(`${baseUrl}/health`)).status, 200);
}

test("invalid request URLs are rejected without crashing", async () => {
  assert.match(await sendRaw("GET // HTTP/1.1\r\nHost: x\r\n\r\n"), /^HTTP\/1\.1 400 /);
  assert.match(
    await sendRaw("GET // HTTP/1.1\r\nHost: x\r\nConnection: Upgrade\r\nUpgrade: websocket\r\n\r\n"),
    /^HTTP\/1\.1 400 /,
  );
  await assertHealthy();
});

test("the health check answers HEAD requests of uptime monitors", async () => {
  assert.equal((await fetch(`${baseUrl}/health`, { method: "HEAD" })).status, 200);
});

test("a Host header that isn't a host name doesn't end the server", async () => {
  const response = await sendRaw("GET / HTTP/1.1\r\nHost: not a host\r\nConnection: close\r\n\r\n");
  assert.match(response, /^HTTP\/1\.1 200 /);
  await assertHealthy();
});

test("malformed websocket messages close only that connection", async () => {
  const created = await createSession();
  const hello = { type: "client_hello", protocolVersion: 1, sessionId: created.sessionId };
  for (const payload of [
    "null",
    "[]",
    "5",
    "{",
    JSON.stringify({ ...hello, sessionKey: { toString: 1 } }),
  ]) {
    const ws = await openSocket(created.wsUrl);
    const closed = waitForClose(ws);
    ws.send(payload);
    assert.equal(await closed, 1008, payload);
  }
  await assertHealthy();
});

test("oversized and invalid websocket frames do not crash the server", async () => {
  const { wsUrl } = await createSession();

  const large = await openSocket(wsUrl);
  const largeClosed = waitForClose(large);
  large.send("x".repeat(2 * 1024 * 1024));
  await largeClosed;

  const invalid = await openSocket(wsUrl);
  const invalidClosed = waitForClose(invalid);
  invalid._socket.write(Buffer.from([0xff, 0xff, 0xff, 0xff]));
  await invalidClosed;

  await assertHealthy();
});

test("guest controls are ignored while no host is connected", async () => {
  const created = await createSession({ allowGuestsToControlPlayback: true });
  const guest = await openSocket(created.wsUrl);
  const welcomePromise = waitForMessage(guest, "server_welcome");
  guest.send(JSON.stringify({
    type: "client_hello",
    protocolVersion: 1,
    sessionId: created.sessionId,
    sessionKey: created.guestKey,
    clientId: "early-guest",
    displayName: "Guest",
  }));
  const { participantId } = await welcomePromise;

  const pongPromise = waitForMessage(guest, "heartbeat_pong");
  guest.send(JSON.stringify({
    type: "control_request",
    sessionId: created.sessionId,
    participantId,
    action: { type: "play" },
  }));
  guest.send(JSON.stringify({ type: "heartbeat_ping", sessionId: created.sessionId, pingId: 1 }));
  await pongPromise;
  guest.close();
});

test("online session API creates and resolves a join code", async () => {
  const createResponse = await fetch(`${baseUrl}/v1/together/sessions`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      hostDisplayName: "Host",
      settings: { requireHostApprovalToJoin: true },
    }),
  });
  assert.equal(createResponse.status, 201);
  const created = await createResponse.json();
  assert.match(created.wsUrl, /^ws:\/\/127\.0\.0\.1:/);
  assert.equal(created.settings.requireHostApprovalToJoin, true);

  const resolveResponse = await fetch(`${baseUrl}/v1/together/sessions/resolve`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ code: created.code.toLowerCase() }),
  });
  assert.equal(resolveResponse.status, 200);
  const resolved = await resolveResponse.json();
  assert.equal(resolved.sessionId, created.sessionId);
  assert.equal(resolved.guestKey, created.guestKey);
});

test("online websocket relays approval, room state, and guest controls", async () => {
  const createResponse = await fetch(`${baseUrl}/v1/together/sessions`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      hostDisplayName: "Host",
      settings: {
        allowGuestsToControlPlayback: true,
        requireHostApprovalToJoin: true,
      },
    }),
  });
  const created = await createResponse.json();

  const host = await openSocket(created.wsUrl);
  const hostWelcomePromise = waitForMessage(host, "server_welcome");
  host.send(JSON.stringify({
    type: "client_hello",
    protocolVersion: 1,
    sessionId: created.sessionId,
    sessionKey: created.hostKey,
    clientId: "host-client",
    displayName: "Host",
  }));
  const hostWelcome = await hostWelcomePromise;
  assert.equal(hostWelcome.role, "HOST");

  const resolvedResponse = await fetch(`${baseUrl}/v1/together/sessions/resolve`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ code: created.code }),
  });
  const resolved = await resolvedResponse.json();
  const guest = await openSocket(resolved.wsUrl);
  const guestWelcomePromise = waitForMessage(guest, "server_welcome");
  const joinRequestPromise = waitForMessage(host, "join_request");
  guest.send(JSON.stringify({
    type: "client_hello",
    protocolVersion: 1,
    sessionId: resolved.sessionId,
    sessionKey: resolved.guestKey,
    clientId: "guest-client",
    displayName: "Guest",
  }));
  const guestWelcome = await guestWelcomePromise;
  const joinRequest = await joinRequestPromise;
  assert.equal(guestWelcome.isPending, true);

  const decisionPromise = waitForMessage(guest, "join_decision");
  host.send(JSON.stringify({
    type: "join_decision",
    sessionId: created.sessionId,
    participantId: joinRequest.participant.id,
    approved: true,
  }));
  await decisionPromise;

  const statePromise = waitForMessage(guest, "room_state");
  host.send(JSON.stringify({
    type: "room_state",
    state: {
      sessionId: created.sessionId,
      hostId: hostWelcome.participantId,
      participants: [],
      settings: { allowGuestsToControlPlayback: true },
      queue: [],
      queueHash: "",
      currentIndex: 0,
      isPlaying: false,
      positionMs: 0,
      repeatMode: 0,
      shuffleEnabled: false,
      sentAtElapsedRealtimeMs: 1,
    },
  }));
  const roomState = await statePromise;
  assert.equal(roomState.state.sessionId, created.sessionId);

  const controlPromise = waitForMessage(host, "control_request");
  guest.send(JSON.stringify({
    type: "control_request",
    sessionId: created.sessionId,
    participantId: guestWelcome.participantId,
    action: { type: "play" },
  }));
  const control = await controlPromise;
  assert.equal(control.participantId, guestWelcome.participantId);

  host.close();
  guest.close();
});

test("room state for a very long queue reaches the guest", async () => {
  const createResponse = await fetch(`${baseUrl}/v1/together/sessions`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ hostDisplayName: "Host" }),
  });
  const created = await createResponse.json();
  const join = async (sessionKey, clientId) => {
    const ws = await openSocket(created.wsUrl);
    const welcome = waitForMessage(ws, "server_welcome");
    ws.send(JSON.stringify({
      type: "client_hello",
      protocolVersion: 1,
      sessionId: created.sessionId,
      sessionKey,
      clientId,
      displayName: clientId,
    }));
    await welcome;
    return ws;
  };
  const host = await join(created.hostKey, "host");
  const guest = await join(created.guestKey, "guest");

  const queue = Array.from({ length: 2000 }, (_, index) => ({
    id: `track-${index}`,
    title: "A fairly ordinary song title",
    artists: ["An artist"],
    durationSec: 200,
    thumbnailUrl: `https://example.com/${"x".repeat(100)}`,
  }));
  const statePromise = waitForMessage(guest, "room_state");
  host.send(JSON.stringify({ type: "room_state", state: { sessionId: created.sessionId, queue } }));
  const { state } = await statePromise;
  assert.equal(state.queue.length, 2000);

  guest.close();
  host.close();
});

async function joinRoom(session, sessionKey, displayName, values = {}) {
  const ws = await openSocket(session.wsUrl);
  const received = [];
  ws.on("message", (data) => received.push(JSON.parse(data.toString())));
  const welcome = waitForMessage(ws, "server_welcome");
  ws.send(JSON.stringify({
    type: "client_hello", protocolVersion: 1, sessionId: session.sessionId, sessionKey, clientId: displayName, displayName, ...values,
  }));
  return { ws, received, welcome: await welcome, chats: () => received.filter((message) => message.type === "chat_message") };
}

const say = (member, session, text) =>
  member.ws.send(JSON.stringify({ type: "chat_send", sessionId: session.sessionId, participantId: "someone else", text }));

/** Waits until the server has handled everything that this member sent before. */
async function settle(member, session) {
  const pong = waitForMessage(member.ws, "heartbeat_pong");
  member.ws.send(JSON.stringify({ type: "heartbeat_ping", sessionId: session.sessionId, pingId: 1, clientElapsedRealtimeMs: 1 }));
  await pong;
}

test("chat reaches everyone in the room who can read it", async () => {
  const session = await createSession();
  const host = await joinRoom(session, session.hostKey, "Host", { supportsChat: true });
  const guest = await joinRoom(session, session.guestKey, "Ravi", { supportsChat: true });
  const old = await joinRoom(session, session.guestKey, "Old");
  assert.equal(host.welcome.supportsChat, true);
  assert.equal(old.welcome.supportsChat, false);

  say(guest, session, " Hello ");
  await settle(guest, session);
  say(host, session, "Hi");
  say(host, session, " ");
  say(host, session, "x".repeat(301));
  for (const member of [host, guest, old]) await settle(member, session);

  const expected = [
    { name: "Ravi", isHost: false, participantId: guest.welcome.participantId, text: "Hello" },
    { name: "Host", isHost: true, participantId: host.welcome.participantId, text: "Hi" },
  ];
  for (const member of [host, guest]) {
    assert.deepEqual(member.chats().map(({ name, isHost, participantId, text }) => ({ name, isHost, participantId, text })), expected);
  }
  assert.deepEqual(old.chats(), []);
  for (const member of [host, guest, old]) member.ws.close();
});

test("chat is limited, and closed to people who wait to be let in or were removed", async () => {
  const session = await createSession({ requireHostApprovalToJoin: true });
  const host = await joinRoom(session, session.hostKey, "Host", { supportsChat: true });
  const guest = await joinRoom(session, session.guestKey, "Ravi", { supportsChat: true });
  say(guest, session, "Let me in");
  await settle(guest, session);
  for (let i = 0; i < 12; i += 1) say(host, session, `Message ${i}`);
  await settle(host, session);
  await settle(guest, session);
  assert.equal(host.chats().length, 10);
  assert.deepEqual(guest.chats(), []);

  const { participantId } = guest.welcome;
  host.ws.send(JSON.stringify({ type: "join_decision", sessionId: session.sessionId, participantId, approved: true }));
  await waitForMessage(guest.ws, "join_decision");
  say(guest, session, "Thanks");
  await settle(guest, session);
  assert.equal(guest.chats().length, 1);

  const closed = waitForClose(guest.ws);
  host.ws.send(JSON.stringify({ type: "kick", sessionId: session.sessionId, participantId }));
  say(guest, session, "Hey");
  await closed;
  await settle(host, session);
  assert.equal(host.chats().filter((message) => message.text === "Hey").length, 0);
  host.ws.close();
});

test("a room ends when its host's connection goes silent", async () => {
  const quickService = createTogetherServer({ pingMs: 50 });
  await new Promise((resolve) => quickService.httpServer.listen(0, "127.0.0.1", resolve));
  try {
    const url = `http://127.0.0.1:${quickService.httpServer.address().port}`;
    const created = await (await fetch(`${url}/v1/together/sessions`, {
      method: "POST",
      body: JSON.stringify({ hostDisplayName: "Host" }),
    })).json();
    const hello = { type: "client_hello", protocolVersion: 1, sessionId: created.sessionId };

    const host = new WebSocket(created.wsUrl, { autoPong: false });
    host.on("error", () => {});
    await new Promise((resolve) => host.once("open", resolve));
    const hostWelcome = waitForMessage(host, "server_welcome");
    host.send(JSON.stringify({ ...hello, sessionKey: created.hostKey }));
    await hostWelcome;

    const guest = await openSocket(created.wsUrl);
    const offline = waitForMessage(guest, "server_error");
    guest.send(JSON.stringify({ ...hello, sessionKey: created.guestKey }));
    assert.equal((await offline).code, "HOST_OFFLINE");
  } finally {
    await quickService.close();
  }
});

test("banning a guest without a client id doesn't ban the others without one", async () => {
  const session = await createSession();
  const host = await joinRoom(session, session.hostKey, "Host", {});
  const guest = await joinRoom(session, session.guestKey, "Ravi", { clientId: undefined });
  const { participantId } = guest.welcome;
  const closed = waitForClose(guest.ws);
  host.ws.send(JSON.stringify({ type: "ban", sessionId: session.sessionId, participantId }));
  await closed;
  const other = await joinRoom(session, session.guestKey, "Meera", { clientId: undefined });
  assert.equal(other.welcome.role, "GUEST");
  for (const member of [host, other]) member.ws.close();
});
