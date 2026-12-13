// SmartHub relay: the ESP32 and the phone both connect OUTBOUND over WSS, so the
// motorcycle never exposes an inbound port. One Durable Object per vehicle.

export interface Env {
  VEHICLE: DurableObjectNamespace;
  DEVICE_TOKEN: string;
  APP_TOKEN: string;
}

const MAX_MESSAGE_BYTES = 4096;

type Role = "device" | "app";

type PhoneLocation = {
  latitude: number;
  longitude: number;
  accuracy_m: number;
  time_ms: number;
  source: "gps" | "network";
};

function validToken(token: string | undefined): token is string {
  return typeof token === "string" && /^[A-Za-z0-9_-]{32,128}$/.test(token);
}

function parsePhoneLocation(value: unknown): PhoneLocation | null {
  if (typeof value !== "object" || value === null || Array.isArray(value)) return null;
  const fix = value as Record<string, unknown>;
  if (typeof fix.latitude !== "number" || !Number.isFinite(fix.latitude) ||
      fix.latitude < -90 || fix.latitude > 90 ||
      typeof fix.longitude !== "number" || !Number.isFinite(fix.longitude) ||
      fix.longitude < -180 || fix.longitude > 180 ||
      typeof fix.accuracy_m !== "number" || !Number.isFinite(fix.accuracy_m) ||
      fix.accuracy_m < 0 ||
      typeof fix.time_ms !== "number" || !Number.isSafeInteger(fix.time_ms) ||
      fix.time_ms <= 0 ||
      (fix.source !== "gps" && fix.source !== "network")) return null;
  return {
    latitude: fix.latitude,
    longitude: fix.longitude,
    accuracy_m: fix.accuracy_m,
    time_ms: fix.time_ms,
    source: fix.source,
  };
}

function bearer(request: Request): string {
  const header = request.headers.get("Authorization") ?? "";
  return header.startsWith("Bearer ") ? header.slice(7) : "";
}

// Avoids leaking token prefixes through timing differences.
function tokenMatches(provided: string, expected: string | undefined): boolean {
  if (!expected || provided.length !== expected.length) return false;
  let diff = 0;
  for (let i = 0; i < expected.length; i++) {
    diff |= provided.charCodeAt(i) ^ expected.charCodeAt(i);
  }
  return diff === 0;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const path = new URL(request.url).pathname;
    const role: Role | null = path === "/v1/device" ? "device" : path === "/v1/app" || path === "/v1/state" ? "app" : null;
    if (!role) return new Response("Not found", { status: 404 });

    if (!validToken(env.DEVICE_TOKEN) || !validToken(env.APP_TOKEN) ||
        tokenMatches(env.DEVICE_TOKEN, env.APP_TOKEN)) {
      return new Response("Relay credentials are not configured", { status: 503 });
    }
    const expected = role === "device" ? env.DEVICE_TOKEN : env.APP_TOKEN;
    if (!tokenMatches(bearer(request), expected)) {
      return new Response("Unauthorized", { status: 401 });
    }

    // Single-vehicle skeleton; use a per-vehicle id for multi-vehicle support.
    const stub = env.VEHICLE.get(env.VEHICLE.idFromName("default"));
    return stub.fetch(request);
  },
};

export class VehicleRelay implements DurableObject {
  constructor(private state: DurableObjectState, private env: Env) {}

  async fetch(request: Request): Promise<Response> {
    const path = new URL(request.url).pathname;

    if (path === "/v1/state") {
      if (request.method !== "GET") return new Response("Method not allowed", { status: 405 });
      const last = (await this.state.storage.get("lastState")) ?? null;
      return Response.json(
        { deviceOnline: this.sockets("device").length > 0, state: last },
        { headers: { "Cache-Control": "no-store" } },
      );
    }

    if (request.headers.get("Upgrade") !== "websocket") {
      return new Response("Expected WebSocket", { status: 426 });
    }

    const role: Role = path === "/v1/device" ? "device" : "app";
    // A new device connection replaces the old one (e.g. after a Wi-Fi reconnect).
    if (role === "device") {
      for (const old of this.sockets("device")) old.close(1000, "replaced");
    }

    const pair = new WebSocketPair();
    this.state.acceptWebSocket(pair[1], [role]);
    if (role === "app") {
      const last = (await this.state.storage.get("lastState")) ?? null;
      pair[1].send(JSON.stringify({ type: "hello", deviceOnline: this.sockets("device").length > 0, state: last }));
    } else {
      this.broadcast("app", { type: "presence", deviceOnline: true });
    }
    return new Response(null, { status: 101, webSocket: pair[0] });
  }

  async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    if (typeof message !== "string" || new TextEncoder().encode(message).byteLength > MAX_MESSAGE_BYTES) {
      ws.close(1009, "invalid message");
      return;
    }
    let data: unknown;
    try {
      data = JSON.parse(message);
    } catch {
      ws.close(1003, "invalid json");
      return;
    }

    if (typeof data !== "object" || data === null || Array.isArray(data)) {
      ws.close(1003, "invalid message");
      return;
    }
    const payload = data as Record<string, unknown>;
    const role = this.state.getTags(ws)[0];
    if (role === "device") {
      if (payload.type === "telemetry") {
        const rssi = payload.wifiRssi;
        const location = payload.phoneLocation;
        const parsedLocation = location == null ? null : parsePhoneLocation(location);
        if ((rssi !== undefined &&
             (typeof rssi !== "number" || !Number.isInteger(rssi) || rssi < -127 || rssi > 0)) ||
            (location != null && parsedLocation === null)) {
          ws.close(1008, "invalid telemetry");
          return;
        }
        const previous = await this.state.storage.get<Record<string, unknown>>("lastState");
        const previousLocation = previous?.phoneLocation;
        const retainedLocation = previousLocation == null ? null : parsePhoneLocation(previousLocation);
        if (previousLocation != null && retainedLocation === null) {
          console.warn("Discarding invalid stored phone location");
        }
        const telemetry = {
          type: "telemetry",
          ...(rssi === undefined ? {} : { wifiRssi: rssi }),
          phoneLocation: parsedLocation ?? retainedLocation,
          receivedAt: Date.now(),
        };
        await this.state.storage.put("lastState", telemetry);
        this.broadcast("app", telemetry);
      }
      return;
    }

    if (role === "app" && payload.type === "command") {
      ws.send(JSON.stringify({ type: "command_rejected", reason: "remote_commands_disabled" }));
    }
  }

  async webSocketClose(ws: WebSocket): Promise<void> {
    if (this.state.getTags(ws)[0] === "device" && this.sockets("device").filter((s) => s !== ws).length === 0) {
      this.broadcast("app", { type: "presence", deviceOnline: false });
    }
  }

  private sockets(role: Role): WebSocket[] {
    return this.state.getWebSockets(role);
  }

  private broadcast(role: Role, payload: unknown): void {
    const text = JSON.stringify(payload);
    for (const ws of this.sockets(role)) ws.send(text);
  }
}
