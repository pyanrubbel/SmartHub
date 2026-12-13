import assert from "node:assert/strict";
import WebSocket from "ws";

const origin = process.env.RELAY_TEST_ORIGIN ?? "http://127.0.0.1:18789";
const appToken = "a".repeat(32);
const deviceToken = "d".repeat(32);
const sockets = [];

function connect(path, token) {
  const ws = new WebSocket(`${origin.replace(/^http/, "ws")}${path}`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  sockets.push(ws);
  const pending = [];
  const waiters = [];
  ws.on("message", (data) => {
    const message = JSON.parse(data.toString());
    const waiter = waiters.shift();
    if (waiter) waiter(message); else pending.push(message);
  });
  return {
    ws,
    open: new Promise((resolve, reject) => {
      ws.once("open", resolve);
      ws.once("error", reject);
    }),
    next: () => pending.length
      ? Promise.resolve(pending.shift())
      : new Promise((resolve) => waiters.push(resolve)),
  };
}

const timeout = setTimeout(() => {
  console.error("Integration test timed out");
  for (const ws of sockets) ws.terminate();
  process.exitCode = 1;
}, 15_000);

try {
  const unauthorized = await fetch(`${origin}/v1/state`);
  assert.equal(unauthorized.status, 401);

  const app = connect("/v1/app", appToken);
  await app.open;
  assert.equal((await app.next()).type, "hello");

  const device = connect("/v1/device", deviceToken);
  await device.open;
  const presence = await app.next();
  assert.equal(presence.type, "presence");
  assert.equal(presence.deviceOnline, true);

  device.ws.send(JSON.stringify({
    type: "telemetry",
    phoneLocation: { latitude: -6.2, longitude: 106.8, accuracy_m: 10, time_ms: 1700000000000, source: "gps" },
    extra: "discard",
  }));
  const telemetry = await app.next();
  assert.equal(telemetry.type, "telemetry");
  assert.equal(telemetry.phoneLocation.latitude, -6.2);
  assert.equal(telemetry.extra, undefined);
  assert.ok(telemetry.receivedAt > 0);

  app.ws.send(JSON.stringify({ type: "command", action: "any" }));
  assert.equal((await app.next()).reason, "remote_commands_disabled");
  const response = await fetch(`${origin}/v1/state`, { headers: { Authorization: `Bearer ${appToken}` } });
  assert.equal(response.headers.get("Cache-Control"), "no-store");
  const state = await response.json();
  assert.equal(state.deviceOnline, true);
  assert.equal(state.state.phoneLocation.latitude, -6.2);

  const closed = new Promise((resolve) => device.ws.once("close", resolve));
  device.ws.send(JSON.stringify({ type: "telemetry", wifiRssi: 1 }));
  assert.equal(await closed, 1008);
  const offline = await app.next();
  assert.equal(offline.type, "presence");
  assert.equal(offline.deviceOnline, false);
  console.log("Local relay WebSocket integration passed");
} finally {
  clearTimeout(timeout);
  for (const ws of sockets) ws.terminate();
}
