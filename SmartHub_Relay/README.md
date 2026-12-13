# SmartHub cloud relay

Single-vehicle, read-only Cloudflare Worker and SQLite-backed Durable Object.
The ESP32 and Android connect outbound using TLS. No vehicle-control commands
are accepted or forwarded, regardless of environment variables.

## What works in the code

- ESP32 reconnects over WSS while Wi-Fi is available and sends Wi-Fi RSSI and,
  when available, the last phone location it received. The relay stores the
  latest telemetry and preserves the last phone location across ESP32 reboots.
- Android connects to the relay while the app is in the foreground, shows cloud
  and ESP32 connectivity, and labels the stored location as a **phone**
  location, with its original timestamp. BLE and local Wi-Fi remain unchanged.
- `/v1/device` and `/v1/app` are authenticated WebSockets. `/v1/state` is an
  authenticated GET. Device and app use separate bearer tokens.
- The relay requires two distinct URL-safe 32–128 character tokens. It rejects
  invalid telemetry and stores only the supported fields, not arbitrary fields
  supplied by a device. State responses are marked `Cache-Control: no-store`.
  Token length/format alone does not ensure randomness.

This is **not live vehicle tracking**. There is no GPS receiver on the ESP32.
The displayed point may be old or may have come from a phone away from the
motorcycle. An ESP32 reboot clears its in-memory phone location; the relay keeps
the previous one until replaced. Cloud storage keeps it indefinitely unless the
Durable Object's storage is explicitly cleared. This has privacy implications.
Android does not receive updates while the app is in the background.

## Local checks

From this directory, install dependencies with `npm install`, then run
`npm test` and `npm run typecheck`. These do not deploy anything. Node 24 is
needed for the current test command.

## Setup still required

No Worker, account, secrets or device has been provisioned by this project.
Free-plan quotas and availability apply; check Cloudflare's current limits.

1. Create a Cloudflare account and deploy this Worker with Wrangler. Set
   `DEVICE_TOKEN` and `APP_TOKEN` as separate high-entropy secrets (for example
   32 random bytes, base64url encoded without padding). Never put them in
   `wrangler.toml`, source control, URLs, screenshots or logs.
2. On Android, open Wi-Fi, then **More → Cloud relay**, enter the HTTPS origin
   of your deployed Worker and `APP_TOKEN`, and save. Android stores these
   settings encrypted with a key in Android Keystore.
3. Install Arduino library `WebSockets` by Markus Sattler (tested version
   2.7.1). Copy `SmartHub_TFT_BLE/relay_config.example.h` to
   `SmartHub_TFT_BLE/relay_config.h`, and set the Worker hostname, device token
   and a trusted root CA PEM for that hostname. Keep this file private and
   maintain its CA when the server's certificate chain changes. Compile and
   flash only after reviewing the configuration.
4. Configure the ESP32's Wi-Fi and make sure it has Internet access and can
   reach an NTP server. Its TLS client checks the certificate using the supplied
   CA; it does not fall back to insecure TLS. Serial output reports configuration
   and connection events; some network failures may not include a reason.

The device token is compiled into the existing Arduino-sketch firmware and can
be extracted from the flash or firmware image. The firmware currently used on
the device does not enable flash/NVS encryption. A separate
[ESP-IDF secure-build target](../SmartHub_TFT_BLE/idf_secure/README.md) enables
those build options, but it is build-only, has not been flashed, and is
currently on hold; its partition layout also differs from the active firmware.
Do not deploy with valuable secrets until device provisioning, token rotation,
physical security, revocation and abuse/rate controls are addressed. The relay
supports only one vehicle and one device token; this is not multi-user
authorization. Do not enable WebSockets library debug logging: it can print
authorization headers to the serial console.

The ESP32 needs its own Internet connection, such as a suitable mobile hotspot,
whenever it is outside the range of its saved Wi-Fi network. BLE remains the
existing local connection; cloud does not yet carry navigation, phone-to-ESP32
updates, or vehicle control.
