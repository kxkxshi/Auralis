"use strict";

const assert = require("node:assert/strict");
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
