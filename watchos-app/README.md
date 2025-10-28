cordova-plugin-wearable — watchOS companion (example)
=====================================================

This `Wearable Plugin watchOS example Watch App` target contains the watchOS companion/demo app for the `cordova-plugin-wearable` example mobile app. It demonstrates a minimal watchOS client that can exchange small messages with the Cordova mobile example over WatchConnectivity framework.

The Swift code in this target contains a small wearable client (`WatchConnectClient`) used by the example to demonstrate messaging and state sync semantics.

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->
**Table of Contents**

- [Quick summary](#quick-summary)
- [Quick links](#quick-links)
- [Contract with the mobile example](#contract-with-the-mobile-example)
  - [Message contract](#message-contract)
  - [State sync contract](#state-sync-contract)
- [Prerequisites (developer)](#prerequisites-developer)
- [Build & install](#build--install)
- [Run / debug](#run--debug)
- [Tests](#tests)
- [Notes for plugin developers](#notes-for-plugin-developers)
- [Runtime behaviors](#runtime-behaviors)
  - [UI Screens](#ui-screens)
  - [Connectivity Indicator](#connectivity-indicator)
  - [Received Message Dialog](#received-message-dialog)
  - [Connectivity Polling](#connectivity-polling)
  - [Heartbeat Mechanism](#heartbeat-mechanism)
  - [State Synchronization](#state-synchronization)
- [UI tests](#ui-tests)
- [Architecture](#architecture)
  - [Key Components](#key-components)
  - [Data Flow](#data-flow)
- [Debugging](#debugging)
  - [Logging](#logging)
  - [Common Issues](#common-issues)
  - [Useful Log Filters](#useful-log-filters)
  - [Simulator vs. Physical Device](#simulator-vs-physical-device)
  - [Known Limitations](#known-limitations)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

# Quick summary

- Target: `Wearable Plugin watchOS example Watch App`
- Application ID: `uk.co.workingedge.cordova.plugin.wearable.example.watchkitapp` (matches companion app bundle ID pattern)
- Language: Swift
- Platform: watchOS (Apple Watch)
- Min watchOS version: 9.0
- Build system: Xcode / xcodebuild
- UI Framework: SwiftUI

# Quick links

- **Shared constants**: Ensure message path (`/data`), heartbeat keys (`heartbeat`), and state keys (`alpha`, `beta`) stay aligned with the Cordova/Capacitor samples and the Wear OS companion.
- **Embed workflow**: After `xcodebuild`/Xcode builds, rerun `cordova prepare ios` in the Cordova sample so the hook re-embeds the updated watch app bundle.
- **Automation**: Run `xcodebuild test -scheme "Wearable Plugin watchOS example Watch App" ...` prior to executing iOS paramedic runs so watch connectivity is exercised and simulator caches are warm.

# Contract with the mobile example

This companion is intentionally minimal to keep the example focused. The mobile example and the watchOS companion use the following runtime contract:

- Communication mechanism: WatchConnectivity framework (`WCSession`)
- Message path: `/data` (wrapped under `data` key in payload)
- Payload: a small JSON object with a `type` and `message` string property — e.g. `{ "type": "message", "message": "Hello" }`.
- State sync: applicationContext-based Last-Writer-Wins (LWW) CRDT with per-path versioning
- Heartbeat mechanism: 1-second timer sending `{ "heartbeat": "watch" }` payload, expects `{ "heartbeat": "phone" }` responses

## Message contract

- Watch→Phone: Messages sent via `WCSession.sendMessage(_:replyHandler:errorHandler:)` when reachable, otherwise `transferUserInfo(_:)`
- Phone→Watch: Messages received via `session(_:didReceiveMessage:)`, `session(_:didReceiveUserInfo:)`, and applicationContext updates
- Heartbeat filtering: Internal heartbeat messages (`{ "heartbeat": "..." }`) are filtered out and not shown in UI
- User messages: Only messages with `type: "message"` or plain text payloads are displayed in the received message dialog

## State sync contract

- Mechanism: WCSession applicationContext (single dictionary shared between phone and watch)
- Paths: `/alpha` and `/beta` for toggle button states
- Values: Boolean (`true`/`false`)
- Versioning: Each path has a version `{ c: Int, r: String }` where `c` is a monotonic counter and `r` is the replica ID (device UUID)
- Conflict resolution: Last-Writer-Wins based on lexicographic version ordering `(c, r)`
- Persistence: State persisted to UserDefaults on both devices
- Operations: Three operation types: `set` (update value), `del` (tombstone/delete), `ack` (acknowledge receipt)
- Snapshots: Full state snapshots sent periodically or on request to ensure convergence

# Prerequisites (developer)

- macOS with Xcode 15 or later
- watchOS SDK (watchOS 9.0+)
- Apple Watch simulator or physical device for testing
- Paired iPhone (physical device testing requires paired iPhone running the Cordova example app)

# Build & install

From the repository root (command line):

```bash
cd cordova-plugin-wearable-example/watchos-app/Wearable\ Plugin\ watchOS\ example/
xcodebuild -scheme "Wearable Plugin watchOS example Watch App" -configuration Debug -destination 'generic/platform=watchOS' build
```

For a clean build (recommended after project/target changes):

```bash
xcodebuild -scheme "Wearable Plugin watchOS example Watch App" -configuration Debug -destination 'generic/platform=watchOS' clean build
```

Open the project in Xcode for the easiest debug flow:

```bash
cd cordova-plugin-wearable-example/watchos-app/Wearable\ Plugin\ watchOS\ example/
open Wearable\ Plugin\ watchOS\ example.xcodeproj
```

Then select the watch target scheme and run on a watchOS simulator or device.

# Run / debug

- Use Xcode with a watchOS simulator or a paired physical Apple Watch
- Select the `Wearable Plugin watchOS example Watch App` scheme
- Choose a watchOS simulator or device as the run destination
- Press `Cmd+R` to build and run

For physical device testing:
- Ensure your Apple Watch is paired with an iPhone running the Cordova example app
- Install and run the Cordova app on the iPhone first
- Then install and run the watchOS app on the paired watch
- Both apps must be running for live messaging; state sync works even when backgrounded

# Tests

Run unit tests with:

```bash
cd cordova-plugin-wearable-example/watchos-app/Wearable\ Plugin\ watchOS\ example/
xcodebuild test -scheme "Wearable Plugin watchOS example Watch App" -destination 'platform=watchOS Simulator,name=Apple Watch Series 10 (46mm)'
```

Or run tests in Xcode by pressing `Cmd+U`.

## Developer tasks & common commands

- Clean and rebuild:

```bash
xcodebuild -scheme "Wearable Plugin watchOS example Watch App" -configuration Debug -destination 'generic/platform=watchOS' clean build
```

- Build for release:

```bash
xcodebuild -scheme "Wearable Plugin watchOS example Watch App" -configuration Release -destination 'generic/platform=watchOS' build
```

- Run tests:

```bash
xcodebuild test -scheme "Wearable Plugin watchOS example Watch App" -destination 'platform=watchOS Simulator,name=Apple Watch Series 10 (46mm)'
```

# Notes for plugin developers

- The watchOS app is embedded into the Cordova iOS platform via a Cordova hook (`cordova-plugin-wearable-example/cordova-app/hooks/after_prepare/embed-watchos-app.js`). This hook copies the built watchOS app bundle into the iOS app's Watch folder during the `cordova prepare ios` step.
- To rebuild the watchOS app and embed it in the Cordova iOS platform, follow the build instructions in `.github/copilot-instructions.md` section "If making changes to the watchOS example app".
- The bundle ID pattern must match the iOS companion app: if the iOS app is `uk.co.workingedge.cordova.plugin.wearable.example`, the watch app should be `uk.co.workingedge.cordova.plugin.wearable.example.watchkitapp`.
- The watch app is configured as a paired watch app (not standalone), meaning it requires the companion iOS app to be installed.

# Runtime behaviors

## UI Screens

The app uses a `TabView` with two screens:

1. **State Screen** (StateView):
   - Two toggle buttons: "Alpha" and "Beta"
   - Button appearance: Blue border with blue fill when selected, clear fill when unselected
   - Tapping a button toggles its state and sends the update to the phone via StateSync
   - Incoming state updates from the phone automatically update button appearance
   - State is persisted locally in UserDefaults and synchronized with the phone

2. **Message Screen** (MessageView):
   - Single "Send" button
   - Sends a message payload: `{ "type": "message", "message": "Message from watch (N)" }` where N increments on each send
   - Shows a brief checkmark confirmation after sending
   - Uses `WCSession.sendMessage` when phone is reachable, falls back to `transferUserInfo` when not

## Connectivity Indicator

- **Top-right status indicator**: Small circle in the top-right corner
  - Green: Connected (heartbeat fresh)
  - Red: Disconnected (heartbeat stale or no phone response)
  - Connectivity is determined by heartbeat freshness (not native WCSession reachability)
  - This ensures the watch respects the phone's `stopConnectivity()` call

## Received Message Dialog

- When a user message is received from the phone, a full-screen dismissible alert is shown
- Only messages with `type: "message"` or plain text payloads are displayed
- Internal heartbeat messages (`{ "heartbeat": "phone" }`) are filtered out
- The dialog shows the message text and a "Dismiss" button

## Connectivity Polling

The `AppViewModel` polls connectivity state every second:
- Subscribes to `WatchConnectClient.connectivityPublisher`
- Updates the `connected` property which drives the UI status indicator
- Connectivity is based purely on heartbeat freshness (phone must be sending heartbeats)

## Heartbeat Mechanism

- **Watch→Phone**: 1-second timer sends `{ "heartbeat": "watch" }` payload via `sendMessage`
- **Phone→Watch**: Phone responds with `{ "heartbeat": "phone" }` embedded in applicationContext
- **Freshness threshold**: 4 seconds (if no phone heartbeat received in 4s, mark as disconnected)
- **Backoff**: If live messaging (`sendMessage`) fails, backs off for 5 seconds and uses `transferUserInfo`

## State Synchronization

The watch uses a StateSync implementation that mirrors the iOS plugin's StateSync:

- **StateStore**: LWW CRDT with per-path versioning, persisted to UserDefaults
- **StateSync**: Manages operations (set/del/ack), snapshots, and applicationContext updates
- **Operations**:
  - `set`: Update a path to a new value with incremented version
  - `del`: Tombstone a path (remove value) with incremented version
  - `ack`: Acknowledge receipt of a remote operation
- **Snapshots**: Full state snapshots sent on state changes or periodically
- **Convergence**: Uses version ordering `(c, r)` to resolve conflicts; highest version wins

When you toggle Alpha or Beta:
1. `StateViewModel` calls `StateSync.setPath("/alpha", true/false)`
2. StateSync increments the local version counter for that path
3. StateSync generates a `set` operation and updates applicationContext
4. Phone receives the applicationContext update and applies the operation to its StateStore
5. Phone sends acknowledgment (`ack` operation) back to watch
6. Both devices converge on the same state

When the phone toggles a button:
1. Phone sends a `set` operation via applicationContext
2. Watch receives the applicationContext update in `didReceiveApplicationContext`
3. StateSync applies the operation to the local StateStore
4. StateStore publishes the updated materialized state
5. `StateViewModel` observes the materialized state and updates button UI
6. Watch sends acknowledgment back to phone

# UI tests

Unit tests are included under `Wearable Plugin watchOS example Watch AppTests/`:

- Tests can be extended to mock `WatchConnectClient` behavior
- Currently minimal; extend to cover StateSync end-to-end scenarios

Run tests locally:

```bash
# Run unit tests
xcodebuild test -scheme "Wearable Plugin watchOS example Watch App" -destination 'platform=watchOS Simulator,name=Apple Watch Series 10 (46mm)'
```

The tests are intentionally small smoke tests and can be extended to verify state synchronization, message handling, and connectivity state transitions.

# Architecture

## Key Components

- **WatchConnectClient.swift**: WCSession wrapper providing:
  - Session activation and lifecycle management
  - Message sending (live + fallback to transferUserInfo)
  - Heartbeat timer (1s interval)
  - Combine publishers for received messages, applicationContext updates, and connectivity state
  - Heartbeat freshness tracking and connectivity state management

- **StateStore.swift**: LWW CRDT state store:
  - Per-path versioning with `(c, r)` tuples
  - Persistence to UserDefaults
  - Materialized state view (non-deleted paths)
  - Peer version tracking for ack management
  - Tombstone handling for deletions

- **StateSync.swift**: State synchronization protocol:
  - Operation generation (set/del/ack)
  - Snapshot management
  - ApplicationContext updates
  - Operation processing and conflict resolution
  - Combine publishers for materialized state updates

- **StateModels.swift**: Data models for versioning and operations:
  - `Version`: Comparable version tuple `(c, r)`
  - `StateEntry`: Versioned state entry with value and operation type
  - `StateOp`: Operation payload for set/del/ack
  - `CodableValue`: Type-safe JSON value representation

- **AppViewModel.swift**: Main app view model:
  - Connectivity state management
  - Received message handling
  - Combine subscriptions to WatchConnectClient publishers

- **StateViewModel.swift**: State screen view model:
  - Alpha/Beta button selection state
  - State synchronization with StateSync
  - Combine subscriptions to materialized state updates

- **Views**:
  - `ContentView.swift`: TabView with State and Message screens, connectivity indicator
  - `StateView.swift`: Toggle buttons for Alpha/Beta with custom ButtonStyle
  - `MessageView.swift`: Send message button with confirmation animation
  - `ErrorView.swift`: Error state UI (optional, for debugging)
  - `DisconnectedOverlay.swift`: Flashing plug icon overlay (optional)
  - `ReceivedMessageAlert.swift`: Dismissible alert for received messages

- **Utilities**:
  - `Logger.swift`: Multi-level logging (verbose, debug, info, warn, error)
  - `JsonPointer.swift`: JSON Pointer (RFC 6901) path resolution utility

## Data Flow

1. **User interaction** (tap Alpha button):
   - `StateView` → `StateViewModel.setAlpha(!alphaSelected)`
   - `StateViewModel` → `StateSync.setPath("/alpha", newValue)`
   - `StateSync` → generates `set` operation, updates applicationContext
   - `WatchConnectClient` → `updateApplicationContext(_:)` sends to phone

2. **Incoming state update** (phone toggled Beta):
   - `WCSession` → `didReceiveApplicationContext(_:)`
   - `WatchConnectClient` → `applicationContextPublisher.send(context)`
   - `StateSync` → processes operations, updates StateStore
   - `StateStore` → publishes materialized state
   - `StateViewModel` → observes materialized state, updates `betaSelected`
   - `StateView` → UI updates automatically via `@Published` property

3. **Sending message**:
   - `MessageView` → `WatchConnectClient.sendMessage(payload)`
   - `WatchConnectClient` → `WCSession.sendMessage` (or `transferUserInfo` fallback)
   - Phone receives message, displays in UI

4. **Receiving message**:
   - `WCSession` → `didReceiveMessage(_:)`
   - `WatchConnectClient` → filters heartbeat, publishes user message
   - `AppViewModel` → observes receivedMessagePublisher, sets `receivedMessage` property
   - `ContentView` → `.receivedMessageAlert` modifier shows dialog

# Debugging

## Logging

All components use the `Logger` utility for consistent logging. To enable verbose logging:

1. Set breakpoint in `Wearable_Plugin_watchOS_exampleApp.swift`
2. Modify `Logger.enableDebugLogging = true` (currently defaults to true in example app)
3. Check Xcode console for log output with prefixes:
   - `[VERBOSE]`: Low-level details (heartbeats, connectivity polls)
   - `[DEBUG]`: Development information (state operations, message sends)
   - `[INFO]`: General information (session activation, connectivity changes)
   - `[WARN]`: Warnings (backoff, fallback to transferUserInfo)
   - `[ERROR]`: Errors (send failures, applicationContext errors)

## Common Issues

1. **Watch shows red status indicator (disconnected)**:
   - Ensure the Cordova iOS app is running on the paired iPhone
   - Ensure the iOS app called `Wearable.startConnectivity()`
   - Check that both devices have Bluetooth enabled
   - Check Xcode console for "heartbeat" logs — watch should send every 1s, phone should respond

2. **State buttons don't sync**:
   - Check applicationContext logs: `didReceiveApplicationContext` should fire when phone toggles
   - Verify both devices are using the same bundle ID pattern
   - Check StateStore logs: operations should be applied with increasing version numbers
   - Verify UserDefaults persistence: check logs for "Loaded state from UserDefaults"

3. **Messages not received**:
   - Check WCSession reachability: `isReachable=true` means live messaging is possible
   - If `isReachable=false`, messages fall back to `transferUserInfo` (delayed delivery)
   - Check message filtering: ensure payload has `type: "message"` or is plain text
   - Verify both apps are configured with matching bundle IDs

4. **Watch app doesn't install on physical device**:
   - Ensure the iOS companion app is installed first
   - Verify bundle ID matches the pattern: `<ios-bundle-id>.watchkitapp`
   - Check that the watch app is embedded in the iOS app via the Cordova hook
   - Rebuild the iOS platform completely if the hook didn't run

## Useful Log Filters

When debugging, filter Xcode console output by component:

- **Connectivity**: Search for "WCSession snapshot", "heartbeat", "connectivity"
- **State sync**: Search for "StateSync", "StateStore", "materialize"
- **Messages**: Search for "sendMessage", "didReceiveMessage", "receivedMessagePublisher"
- **ApplicationContext**: Search for "didReceiveApplicationContext", "updateApplicationContext"

## Simulator vs. Physical Device

- **Simulator**: Faster iteration, easier debugging, but WCSession behavior may differ from physical devices
- **Physical device**: More accurate WCSession behavior, but requires paired iPhone and takes longer to deploy
- **Recommendation**: Use simulator for UI development, physical device for connectivity/sync testing

## Known Limitations

- **No background refresh**: The watch app does not use `WKApplicationRefreshBackgroundTask`, so state updates may be delayed when the app is backgrounded
- **No complications**: The app does not provide watch face complications
- **Single companion**: The watch app is paired with a single iPhone running the Cordova app
- **Heartbeat required**: Connectivity is determined by heartbeat freshness, not native WCSession reachability; if the phone stops sending heartbeats, the watch marks as disconnected even if WCSession is reachable
