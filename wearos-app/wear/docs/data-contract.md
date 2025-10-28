# cordova-plugin-wearable example data contract

This document describes the simple, intentionally small message contract used by the example Cordova mobile app
(`example/cordova-app/www/js/index.js`) and the Wear OS companion (`RealWearableClient.kt`). It documents the
capability and path used to discover and exchange messages, the expected payload shape and examples, and notes on
how the plugin and wear client treat DataItems vs Messages.

Summary (contract)
- Capability: `cordova_wearable_wearos` — used by the mobile app to find paired Wear OS devices running the companion.
- Message path: `/data` — both the mobile app and the wear client send and listen on this path.
- Payload: a small JSON object with a `message` string property. The example code accepts either a raw text payload
  or a JSON string which contains the `message` key. Example: `{ "message": "Hello watch" }`.

Heartbeat messages (bidirectional)
- The example apps exchange lightweight heartbeat messages in both directions to probe and indicate liveness.
- Watch -> Phone: the watch sends a heartbeat message to request a reply when the watch UI wants to verify the phone/app is reachable. The watch heartbeat payload is a small JSON object: `{ "heartbeat": "watch" }` (see `RealWearableClient.sendHeartbeat`). The phone (or phone-side foreground service) should respond with `{ "heartbeat": "phone" }`.
- Phone -> Watch: the phone (foreground service or app) periodically sends a heartbeat message `{ "heartbeat": "phone" }` to the watch to indicate the phone-side companion is running and reachable. The watch code listens and updates its liveness state when it receives this payload (see `WearableForegroundService` and `RealWearableClient`).

These heartbeat messages are exchanged on the same `/data` path and use the same capability discovery rules as other messages. The watch-side `RealWearableClient` explicitly handles these heartbeat payloads: when it sends `{ "heartbeat": "watch" }` it awaits a `{ "heartbeat": "phone" }` reply within a timeout and treats that as proof the phone app is reachable. When the watch receives a `{ "heartbeat": "phone" }` (for example from the phone's foreground service ticker) it completes any pending heartbeat waiters and updates internal state.

Why this design
- Keeps the example minimal and easy to follow.
- Uses the same path for both MessageClient (transient events) and DataClient/DataItem (stateful sync) to simplify
  the demo client code. The example clients treat DataItems that contain a string under key `message` the same as
  Messages with payload bytes containing either plain text or a JSON string with `message`.

Payload details
- Field: `message` (string) — free-form text that the sender wants to deliver to the peer app.

Examples
- JSON message payload (preferred):

  { "message": "Sent from phone to watch" }

- Plain text message payload (also accepted by the example watch client):

  Hello watch

How the example apps handle incoming data
- The Cordova mobile app (`index.js`) sends a DataItem or Message where the example plugin serializes an object like
  `{ message: text }`. When receiving, the watch-side `RealWearableClient`:
  - Listens for MessageEvents on path `/data` and tries to parse the payload as UTF-8 text. It first attempts to parse
    the payload as JSON and extract the `message` key. If parsing fails, it treats the whole payload as a text message.
  - Listens for DataItem changes on the same path and looks for a DataMap string under key `message`. If present it
    tries to parse that string as JSON and extract `message`, otherwise treats it as the string itself.

Notes and recommendations
- Use the capability name `cordova_wearable_wearos` — it must match on both sides for the mobile app to find the watch.
- Use path `/data` in both apps to match the example. If you change the path or capability, update both the plugin
  configuration and `RealWearableClient`.
- Prefer sending small JSON objects with a `message` field for clarity and forward compatibility. The watch client is
  tolerant and will accept plain text payloads too.
- For stateful, larger or repeated updates consider using DataItems (DataClient) with clearly versioned keys. For
  transient events use MessageClient (sendMessage). The example keeps both supported but demonstrates a tiny,
  text-focused contract.

Compatibility checklist
- Cordova example JS (`example/cordova-app/www/js/index.js`): sends/receives `{ message: string }` on path `/data`.
- Wear client (`RealWearableClient.kt`): listens on path `/data`, capability `cordova_wearable_wearos`, extracts the
  `message` string from either JSON payload or plain text.

If you change any of these pieces, update this document and the corresponding code in the mobile or wear app so they
remain aligned.
