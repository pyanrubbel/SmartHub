import { test } from "node:test";
import assert from "node:assert/strict";
import worker, { VehicleRelay } from "../src/index.ts";

function setup() {
  const sent = [];
  const values = new Map();
  const sockets = {
    device: [{ send: (text) => sent.push(["device", JSON.parse(text)]) }],
    app: [{ send: (text) => sent.push(["app", JSON.parse(text)]) }],
  };
  const state = {
    getTags: (ws) => [ws.role],
    getWebSockets: (role) => sockets[role],
    storage: {
      get: async (key) => values.get(key),
      put: async (key, value) => values.set(key, value),
    },
  };
  return { relay: new VehicleRelay(state, { COMMANDS_ENABLED: "true" }), sent, values };
}

test("requires the correct role-specific credential", async () => {
  const appToken = "a".repeat(32);
  const deviceToken = "d".repeat(32);
  const env = {
    DEVICE_TOKEN: deviceToken,
    APP_TOKEN: appToken,
    VEHICLE: { idFromName: () => "id", get: () => ({ fetch: () => new Response("ok") }) },
  };
  assert.equal((await worker.fetch(new Request("https://example.com/v1/device", {
    headers: { Authorization: `Bearer ${appToken}` },
  }), env)).status, 401);
  assert.equal((await worker.fetch(new Request("https://example.com/v1/state", {
    headers: { Authorization: `Bearer ${appToken}` },
  }), env)).status, 200);
  assert.equal((await worker.fetch(new Request("https://example.com/v1/device", {
    headers: { Authorization: `Bearer ${deviceToken}` },
  }), { ...env, APP_TOKEN: deviceToken })).status, 503);
  assert.equal((await worker.fetch(new Request("https://example.com/v1/device"), {
    ...env, DEVICE_TOKEN: "short",
  })).status, 503);
});

test("persists telemetry and never forwards commands", async () => {
  const { relay, sent, values } = setup();
  await relay.webSocketMessage({ role: "device" }, JSON.stringify({
    type: "telemetry",
    phoneLocation: { latitude: -6.2, longitude: 106.8, accuracy_m: 12, time_ms: 1700000000000, source: "gps", extra: "discard" },
    extra: "discard",
  }));
  assert.equal(values.get("lastState").phoneLocation.latitude, -6.2);
  assert.equal(values.get("lastState").extra, undefined);
  assert.equal(values.get("lastState").phoneLocation.extra, undefined);
  assert.ok(values.get("lastState").receivedAt > 0);
  assert.equal(sent[0][0], "app");
  await relay.webSocketMessage({ role: "device" }, JSON.stringify({ type: "telemetry", wifiRssi: -50 }));
  assert.equal(values.get("lastState").phoneLocation.latitude, -6.2);
  const response = [];
  await relay.webSocketMessage({ role: "app", send: (text) => response.push(JSON.parse(text)) },
    JSON.stringify({ type: "command", action: "any" }));
  assert.equal(response[0].reason, "remote_commands_disabled");
  assert.equal(sent.filter(([role]) => role === "device").length, 0);
  const stateResponse = await relay.fetch(new Request("https://example.com/v1/state"));
  assert.equal(stateResponse.headers.get("Cache-Control"), "no-store");
});

test("rejects malformed telemetry without storing or broadcasting it", async () => {
  const { relay, sent, values } = setup();
  for (const payload of [
    { type: "telemetry", wifiRssi: 1 },
    { type: "telemetry", wifiRssi: -128 },
    { type: "telemetry", phoneLocation: { latitude: 0, longitude: 0, accuracy_m: -1, time_ms: 1, source: "gps" } },
    { type: "telemetry", phoneLocation: { latitude: 91, longitude: 0, accuracy_m: 1, time_ms: 1, source: "gps" } },
    { type: "telemetry", phoneLocation: { latitude: 0, longitude: 0, accuracy_m: 1, time_ms: 1, source: "unknown" } },
  ]) {
    let closed;
    await relay.webSocketMessage({ role: "device", close: (code) => { closed = code; } }, JSON.stringify(payload));
    assert.equal(closed, 1008);
  }
  assert.equal(values.has("lastState"), false);
  assert.equal(sent.length, 0);
});

test("rejects non-object JSON instead of crashing", async () => {
  const { relay } = setup();
  let closed;
  await relay.webSocketMessage({ role: "device", close: (code) => { closed = code; } }, "null");
  assert.equal(closed, 1003);
});
