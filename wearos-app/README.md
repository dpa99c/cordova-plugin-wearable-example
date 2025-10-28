# cordova-plugin-wearable — Wear OS companion (example)

This `wear` module contains the Wear OS companion/demo app for the
`cordova-plugin-wearable` example mobile app. It demonstrates a minimal Wear OS
client that can exchange small messages with the Cordova mobile example over the
Wearable Data Layer.

This repository ships two example projects: the Cordova mobile example app and this
Wear OS companion. The Java/Kotlin code in this module contains a small wearable
client (`RealWearableClient`) used by the example to demonstrate messaging and
DataItem semantics.

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->
**Table of Contents**

- [Quick summary](#quick-summary)
- [Quick links](#quick-links)
- [Contract with the mobile example](#contract-with-the-mobile-example)
- [Prerequisites (developer)](#prerequisites-developer)
- [Build & install](#build--install)
- [Run / debug](#run--debug)
- [Tests](#tests)
- [Notes for plugin developers](#notes-for-plugin-developers)
- [Runtime behaviors](#runtime-behaviors)
- [UI tests](#ui-tests)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

# Quick summary

- Module: `wear`
- Application ID: `uk.co.workingedge.cordova.plugin.wearable.example` (must match the mobile app's app ID)
- Language: Kotlin
- Platform: Wear OS (Android)
- Min SDK: 26
- Target SDK: 34
- Current version: `0.1` (versionCode `1`)
- Build system: Gradle (Groovy)

# Quick links

- **Message + state constants**: Keep `CAPABILITY_COMPANION = "cordova_wearable_wearos"`, `PATH_MESSAGES = "/data"`, and state keys (`heartbeat`, `alpha`, `beta`) aligned with the Cordova and Capacitor examples.
- **Automated build**: Run `./gradlew :wear:assembleDebug` (or the matching VS Code task) after editing code to produce `wear/build/outputs/apk/debug/wear-debug.apk` for installation via `adb`.
- **Paramedic pairing**: When executing phone-side automated tests, build/install this companion first so `CapabilityClient` discovery succeeds on Wear OS.

# Contract with the mobile example

This companion is intentionally minimal to keep the example focused. The mobile
example and the wear companion use the following runtime contract:

- Capability: `cordova_wearable_wearos`
- Message path: `/data`
- Payload: a small JSON object with a `message` string property — e.g. `{ "message": "Hello" }`.
	The wear client also accepts plain text payloads and will treat them as `message` text.

See `cordova-plugin-wearable-example/wearos-app/wear/docs/data-contract.md` for the full contract and examples.

# Prerequisites (developer)

- JDK 17 or later
- Android SDK with Wear OS emulator/system images (API 26+ / 34)
- Android Studio (recommended) or the command-line Gradle wrapper
- A Wear OS physical device or emulator for manual testing

# Build & install

From the repository root on Windows (PowerShell):

```powershell
.\gradlew.bat assembleDebug
# APK path (typical): wear\build\outputs\apk\debug\wear-debug.apk
adb install -r wear\build\outputs\apk\debug\wear-debug.apk
```

On macOS / Linux:

```bash
./gradlew assembleDebug
adb install -r wear/build/outputs/apk/debug/wear-debug.apk
```

Open the project in Android Studio and run the `:wear` module on a Wear OS emulator
or device for the easiest debug flow.

# Run / debug

- Use Android Studio with a Wear OS emulator image or a connected Wear device.
- Install via `adb` and launch the app on the device.

# Tests

Run unit tests (if any) with:

```powershell
.\gradlew.bat test
```

## Developer tasks & common commands

- Clean and rebuild:

```powershell
.\gradlew.bat clean
.\gradlew.bat assembleDebug
```

- Lint (if configured):

```powershell
.\gradlew.bat lint
```

# Notes for plugin developers

- The capability string `cordova_wearable_wearos` must match the value used by the
	Cordova mobile example's `Wearable.configure(...)` call. If you change it, update
	both sides.
- The example uses path `/data` for both MessageClient messages and DataItems to
	keep the demo focused; you can change this but keep both sides aligned.
- The wear client code is tolerant of either a JSON object payload containing
	`message` or plain text — it extracts and surfaces `message` to the mobile app.

# Runtime behaviors

- MessageScreen: The Message screen contains a button labeled "Send message to phone" which sends a short text payload ("message from watch") to the paired phone via `RealWearableClient`.

- State synchronization: Persistent UI state for the Alpha/Beta toggles is synchronized using a StateSync contract implemented over DataItems. The watch ViewModel publishes state using `client.setState(key, value)` and observes `client.materializedStateStream()` to receive authoritative snapshots.

- Incoming messages: Plain message payloads received from the phone are presented in a full-screen, dismissible dialog. Messages corresponding to StateSync DataItems or internal heartbeat payloads are filtered and are not shown in the dialog.

# UI tests

Two Compose-based UI tests are included as smoke tests:

- `ReceivedMessageDialogTest` (under `wear/src/test/java/.../ui/components`) asserts the dialog displays the provided message text and that the dismiss callback is invoked when the Dismiss button is pressed.
- `StateScreenButtonSyncTest` (under `wear/src/test/java/.../ui/screens`) asserts that clicking the Alpha toggle in the screen composable toggles local selection state.

Run tests locally (unit/compose):

```bash
# Run unit tests
./gradlew :wear:testDebugUnitTest

# Run connected instrumentation tests (requires device/emulator)
./gradlew :wear:connectedAndroidTest
```

The tests are intentionally small smoke tests and can be extended to mock `RealWearableClient` behavior and exercise StateSync end-to-end.