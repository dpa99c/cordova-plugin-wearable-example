# cordova-plugin-wearable — Cordova Example App

This directory contains a complete Cordova/PhoneGap example application demonstrating the `cordova-plugin-wearable` plugin. The app shows how to communicate with companion watch apps on both Wear OS (Android) and watchOS (iOS) using a unified JavaScript API.

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->
**Table of Contents** 

- [Overview](#overview)
  - [Quick links](#quick-links)
- [Quick Summary](#quick-summary)
- [Prerequisites](#prerequisites)
  - [General Requirements](#general-requirements)
  - [Android/Wear OS Requirements](#androidwear-os-requirements)
  - [iOS/watchOS Requirements](#ioswatchos-requirements)
- [Installation & Setup](#installation--setup)
  - [1. Clone the Repository](#1-clone-the-repository)
  - [2. Install Dependencies](#2-install-dependencies)
  - [3. Add Platforms](#3-add-platforms)
    - [Android](#android)
    - [iOS](#ios)
    - [Both Platforms](#both-platforms)
- [Building the Example App](#building-the-example-app)
  - [Android](#android-1)
  - [iOS](#ios-1)
  - [Build Both Platforms](#build-both-platforms)
- [Running the Example App](#running-the-example-app)
  - [Android/Wear OS](#androidwear-os)
    - [Run on Emulator](#run-on-emulator)
    - [Run on Physical Device](#run-on-physical-device)
    - [Manual Installation](#manual-installation)
  - [iOS/watchOS](#ioswatchos)
    - [Run on Simulator](#run-on-simulator)
    - [Run on Physical Device](#run-on-physical-device-1)
- [Setting Up Watch Apps](#setting-up-watch-apps)
  - [Wear OS Watch App](#wear-os-watch-app)
  - [watchOS Watch App](#watchos-watch-app)
- [Using the Example App](#using-the-example-app)
  - [UI Components](#ui-components)
    - [Connection Controls](#connection-controls)
    - [State Sync Buttons](#state-sync-buttons)
    - [Message Button](#message-button)
    - [Log Display](#log-display)
  - [Testing Workflow](#testing-workflow)
    - [Android/Wear OS](#androidwear-os-1)
    - [iOS/watchOS](#ioswatchos-1)
  - [Expected Behavior](#expected-behavior)
- [Plugin Configuration](#plugin-configuration)
  - [Configuration Options](#configuration-options)
- [Project Structure](#project-structure)
- [Rebuilding Platforms](#rebuilding-platforms)
  - [Android](#android-2)
  - [iOS](#ios-2)
- [Running Tasks](#running-tasks)
  - [Available Tasks](#available-tasks)
  - [Using npm Scripts](#using-npm-scripts)
  - [Using VS Code Tasks](#using-vs-code-tasks)
- [Debugging](#debugging)
  - [Android Debug Logging](#android-debug-logging)
  - [iOS Debug Logging](#ios-debug-logging)
  - [Common Issues](#common-issues)
    - [Android: "No paired WearOS device found"](#android-no-paired-wearos-device-found)
    - [Android: "Not connected to a WearOS device with watch app installed"](#android-not-connected-to-a-wearos-device-with-watch-app-installed)
    - [iOS: watchOS app doesn't appear on watch](#ios-watchos-app-doesnt-appear-on-watch)
    - [iOS: State not syncing](#ios-state-not-syncing)
    - [Messages show as alerts when they shouldn't](#messages-show-as-alerts-when-they-shouldnt)
- [Bundle ID and App Identification](#bundle-id-and-app-identification)
- [Advanced Topics](#advanced-topics)
  - [Custom Message Handling](#custom-message-handling)
  - [State Sync API](#state-sync-api)
  - [Plugin Events](#plugin-events)
  - [Background Execution](#background-execution)
- [Troubleshooting](#troubleshooting)
  - [Build Errors](#build-errors)
  - [Plugin Not Found](#plugin-not-found)
  - [Hook Script Errors (iOS)](#hook-script-errors-ios)
- [Additional Resources](#additional-resources)
- [License](#license)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

## Overview

### Quick links

- **Automated tests**: Use the VS Code tasks (`test-plugin-android`, `test-plugin-ios`, `test-plugin-both`) or npm scripts (`npm run test:android`, `npm run test:ios`, `npm run test:both`) to execute the cordova-paramedic suite bundled with this project.
- **Manual test harness**: Install `cordova-plugin-test-framework` and the plugin tests (`../../tests`) then set `<content src="cdvtests/index.html" />` to launch the interactive UI.
- **Platform refresh**: Any edits to `src/android`, `src/ios`, or watch companion sources require re-running `cordova platform rm <platform> --nosave && cordova platform add <platform>` before rebuilding so the latest plugin files copy into `platforms/`.

The example app provides:

- **Message sending**: Send messages from phone to watch and receive messages from watch
- **State synchronization**: Two-way state sync for toggle buttons (Alpha/Beta) using the plugin's LWW CRDT state sync feature
- **Connectivity management**: Start/stop connectivity, monitor pairing and connection status
- **Event handling**: Listen for platform-specific lifecycle events (pairing changes, reachability changes)
- **Debug logging**: Real-time log display showing all plugin operations

The app demonstrates both callback-style and Promise-based API usage, making it a useful reference for integrating the plugin into your own Cordova projects.

## Quick Summary

- **Application ID**: `uk.co.workingedge.cordova.plugin.wearable.example`
- **App Name**: Wearable Plugin example
- **Cordova Platforms**: 
  - `cordova-android` ^14.0.1
  - `cordova-ios` ^7.1.1
- **Plugin**: `cordova-plugin-wearable` (referenced as `file:../` from this directory)
- **UI Framework**: Plain HTML/CSS with jQuery for DOM manipulation
- **Build System**: Cordova CLI

## Prerequisites

### General Requirements

- **Node.js**: Version compatible with Cordova 11+ (Node 16+ recommended)
- **Cordova CLI**: Install globally with `npm install -g cordova`
- **Git**: To clone the repository

### Android/Wear OS Requirements

- **Java JDK**: Version 11 or later
- **Android SDK**: 
  - Android SDK Platform-Tools
  - Android SDK Build-Tools (matching cordova-android@14 requirements)
  - Android SDK Platform API 34 (target SDK)
  - Android SDK Platform API 26 or later (minimum SDK for Wear OS)
- **Android Studio**: Recommended for easier SDK management and device debugging
- **Gradle**: Bundled with cordova-android (no separate install needed)
- **Physical Devices** (recommended for testing):
  - Android phone (API 26+)
  - Wear OS watch paired with the phone

### iOS/watchOS Requirements

- **macOS**: Required for iOS/watchOS development
- **Xcode**: Version 15 or later with Swift 5 toolchain
- **iOS SDK**: iOS 15.0 or later (as specified in config.xml)
- **watchOS SDK**: watchOS 9.0 or later
- **CocoaPods**: May be required for some Cordova plugins (not currently used by this example)
- **Physical Devices** (recommended for testing):
  - iPhone (iOS 15+)
  - Apple Watch (watchOS 9+) paired with the iPhone

## Installation & Setup

### 1. Clone the Repository

```bash
git clone https://github.com/dpa99c/cordova-plugin-wearable-example.git
cd cordova-plugin-wearable-example/cordova-app
```

### 2. Install Dependencies

```bash
npm install
```

This installs:
- `cordova-android` and `cordova-ios` as dev dependencies
- `cordova-plugin-wearable` from the parent directory (`file:../`)
- Other dependencies needed by the embed hook script

### 3. Add Platforms

#### Android

```bash
cordova platform add android
```

#### iOS

```bash
cordova platform add ios
```

**Important**: Always open the `.xcworkspace` file (not `.xcodeproj`) in Xcode, as it includes the watchOS app embedded by the Cordova hook.

#### Both Platforms

```bash
cordova platform add android ios
```

The platforms will be added to the `platforms/` directory. The plugin is automatically installed during platform addition (referenced in `config.xml` and `package.json`).

## Building the Example App

### Android

```bash
cordova build android
```

The APK will be generated at:
```
platforms/android/app/build/outputs/apk/debug/app-debug.apk
```

### iOS

```bash
cordova build ios
```

This generates the IPA at:
```
platforms/ios/build/device/Wearable Plugin example.ipa
```

### Build Both Platforms

```bash
cordova build
```

## Running the Example App

### Android/Wear OS

#### Run on Emulator

```bash
cordova run android --emulator
```

Requirements:
- Android Emulator created via Android Studio AVD Manager
- Emulator running before executing the command

#### Run on Physical Device

```bash
cordova run android --device
```

Requirements:
- Android phone connected via USB with developer mode and USB debugging enabled
- ADB recognizes the device (`adb devices` should list it)

#### Manual Installation

```bash
adb install -r platforms/android/app/build/outputs/apk/debug/app-debug.apk
```

### iOS/watchOS

#### Run on Simulator

```bash
cordova run ios --emulator
```

Or open in Xcode:

```bash
open platforms/ios/Wearable\ Plugin\ example.xcworkspace
```

Then select an iPhone simulator and press `Cmd+R`.

#### Run on Physical Device

iOS requires code signing for physical device deployment. Options:

1. **Xcode**:
   - Open `platforms/ios/Wearable Plugin example.xcworkspace` in Xcode
   - Select your development team in the project settings → Signing & Capabilities
   - Connect your iPhone via USB
   - Select the iPhone as the run destination
   - Press `Cmd+R` to build and run

2. **Command Line** (requires provisioning profile):
   ```bash
   cordova run ios --device
   ```

**Note**: The watchOS app is automatically embedded into the iOS app via a Cordova hook (`hooks/after_prepare/embed-watchos-app.js`). When you deploy the iOS app to a paired iPhone, the watch app will also be installed on the paired Apple Watch.

## Setting Up Watch Apps

### Wear OS Watch App

The Wear OS companion app is located at `../wearos-app/`. You must build and install it separately:

```bash
cd ../wearos-app
./gradlew :wear:assembleDebug
adb -s <watch-device-id> install -r wear/build/outputs/apk/debug/wear-debug.apk
```

**Finding your watch device ID:**
```bash
adb devices
```

Look for the device labeled as a watch (e.g., `192.168.1.x:5555` for Wi-Fi debugging).

See `../wearos-app/README.md` for complete instructions.

### watchOS Watch App

The watchOS companion app is located at `../watchos-app/`. It is automatically embedded into the iOS app during `cordova prepare ios` via the hook script.

To build the watchOS app manually (useful for testing changes):

```bash
cd ../watchos-app/Wearable\ Plugin\ watchOS\ example/
xcodebuild -scheme "Wearable Plugin watchOS example Watch App" -configuration Debug -destination 'generic/platform=watchOS' build
```

Then rebuild the iOS platform to embed the updated watchOS app:

```bash
cd ../../cordova-app
cordova prepare ios
```

See `../watchos-app/README.md` for complete instructions.

## Using the Example App

### UI Components

The example app has a simple UI with the following elements:

#### Connection Controls

- **Connect Button**: Calls `Wearable.startConnectivity()` to begin watch communication
- **Disconnect Button**: Calls `Wearable.stopConnectivity()` to stop watch communication

**Note**: You must press "Connect" before the app can send/receive messages or sync state.

#### State Sync Buttons

- **Alpha Button**: Toggle button that syncs state with the watch using `Wearable.setState("alpha", value)`
- **Beta Button**: Toggle button that syncs state with the watch using `Wearable.setState("beta", value)`

When you press a button:
1. The button toggles visually (blue background = selected)
2. The state is sent to the watch via the state sync mechanism
3. The watch receives the state update and toggles its corresponding button
4. If the watch toggles its button, the phone receives the update and mirrors it

#### Message Button

- **Send Message**: Sends a simple message to the watch using `Wearable.sendMessageToWatch({ message: "..." })`

#### Log Display

- Real-time scrolling log showing all plugin operations, messages, and events
- Color-coded: errors in red, info messages in default color

### Testing Workflow

#### Android/Wear OS

1. Install and run the Cordova app on your Android phone
2. Install and run the Wear OS app on your paired watch (see instructions above)
3. On the phone app, press **Connect**
4. Check the log for "Connectivity started" and "Connection state: connected"
5. Press **Alpha** or **Beta** on the phone — the watch should mirror the toggle
6. Press **Alpha** or **Beta** on the watch — the phone should mirror the toggle
7. Press **Send Message** on the phone — the watch should show a dismissible dialog
8. Press **Send** on the watch — the phone should show an alert dialog

#### iOS/watchOS

1. Deploy the iOS app to your iPhone (the watchOS app embeds automatically)
2. Launch the app on your iPhone
3. The watchOS app should appear on your paired Apple Watch
4. Launch the watchOS app on the watch
5. On the phone app, press **Connect**
6. Check the log for "Connectivity started" and connectivity indicators
7. Follow the same testing steps as Android above

### Expected Behavior

- **State Sync**: Toggle buttons should remain in sync across phone and watch in both directions
- **Heartbeat**: Every 1 second the watch sends a heartbeat; the phone responds (visible in debug logs if verbose logging enabled)
- **Messages**: User messages show as alerts; internal heartbeat/state messages are filtered
- **Persistence**: State persists across app restarts (stored in SharedPreferences/UserDefaults)
- **Background**: Android service keeps running in background; iOS state sync works when app is backgrounded

## Plugin Configuration

The example app configures the plugin in `www/js/index.js`:

```javascript
var pluginConfig = {
    enableLogging: true,

    // Android only:
    capability: "cordova_wearable_wearos",
    path: "/data",
    notificationTitle: 'Wearable example',
    notificationText: 'Listening for watch messages'
};

await Wearable.configure(pluginConfig);
```

### Configuration Options

- **`enableLogging`**: Enable debug logging (both Android and iOS)
- **`capability`** (Android only): Must match the watch app's capability string (see `wearos-app/wear/src/main/res/values/wearable_capability.xml`)
- **`path`** (Android only): Must match the message path the watch app uses (see `wearos-app` README)
- **`notificationTitle`** (Android only): Foreground service notification title
- **`notificationText`** (Android only): Foreground service notification text

**Note**: iOS ignores the Android-specific options (`capability`, `path`, notification settings) as it uses WatchConnectivity framework which has different semantics.

## Project Structure

```
example/cordova-app/
├── config.xml              # Cordova configuration
├── package.json            # Dependencies and Cordova platform/plugin references
├── hooks/
│   └── after_prepare/
│       └── embed-watchos-app.js  # Hook to embed watchOS app into iOS platform
├── platforms/              # Generated platform code (Android/iOS)
│   ├── android/
│   └── ios/
├── plugins/                # Installed Cordova plugins
│   └── cordova-plugin-wearable/
├── www/                    # Web app source
│   ├── index.html          # Main HTML page
│   ├── css/
│   │   └── index.css       # Styles
│   └── js/
│       ├── index.js        # App logic and plugin usage examples
│       └── jquery-2.1.3.min.js
└── README.md               # This file
```

## Rebuilding Platforms

When you make changes to the plugin's native code, you must rebuild the platform to pick up the changes:

### Android

```bash
cordova platform rm android --nosave
cordova platform add android
cordova build android
```

Or use npm: `npm run platform:rebuild:android`

### iOS

```bash
cordova platform rm ios --nosave
cordova platform add ios
cordova prepare ios
```

Or use npm: `npm run platform:rebuild:ios`

**Important**: Always use `--nosave` flag to avoid modifying `package.json` when removing platforms temporarily.

## Running Tasks

The repository includes both npm scripts and VS Code tasks for common development operations. You can use either method:

### Available Tasks

**Build and platform management:**
- `prepare` / `cordova-prepare`: Run `cordova prepare` to update www assets
- `platform:readd:android` / `readd-android-platform`: Remove and re-add Android platform
- `platform:rebuild:android` / `rebuild-android-platform`: Rebuild Android platform completely
- `platform:readd:ios` / `readd-ios-platform`: Remove and re-add iOS platform
- `platform:rebuild:ios` / `rebuild-ios-platform`: Rebuild iOS platform completely
- `platform:readd:both` / `readd-both-platforms`: Re-add both platforms sequentially
- `platform:rebuild:both` / `rebuild-both-platforms`: Rebuild both platforms sequentially

**Watch app builds:**
- `build:wearos` / `build-wearos-app`: Build Wear OS watch app
- `build:watchos` / `build-watchos-app`: Build watchOS watch app
- `build:watchos:clean` / `build-watchos-app-clean`: Clean build watchOS watch app

**Testing:**
- `test:wearos` / `test-wearos-app`: Run Wear OS unit tests
- `test:watchos` / `test-watchos-app`: Run watchOS unit tests
- `test:install-plugins` / `install-test-plugins`: Install test framework plugins
- `test:manual:android` / `test-plugin-android-manual`: Run manual tests on Android
- `test:manual:ios` / `test-plugin-ios-manual`: Run manual tests on iOS

### Using npm Scripts

```bash
# Examples:
npm run prepare
npm run platform:rebuild:android
npm run build:wearos
npm run test:wearos
```

### Using VS Code Tasks

Run tasks via:
- Command Palette: `Cmd+Shift+P` / `Ctrl+Shift+P` > `Tasks: Run Task`
- Terminal menu: `Terminal > Run Task...`
- Keyboard shortcut: `Cmd+Shift+B` / `Ctrl+Shift+B` (macOS / Windows/Linux)

Then select from the task list (e.g., `rebuild-android-platform`, `build-wearos-app`, etc.)

## Debugging

### Android Debug Logging

View logcat output filtered for the plugin:

```bash
adb logcat -s Wearable:V WearableFGService:V WearableClient:V WatchListener:V CordovaPlugin:V
```

For the watch app:

```bash
adb -s <watch-device-id> logcat -s RealWearableClient:V Wearable:V
```

### iOS Debug Logging

Open the Xcode workspace and view the console output while the app is running:

```bash
open platforms/ios/Wearable\ Plugin\ example.xcworkspace
```

Then:
1. Select the iPhone or simulator as the run destination
2. Press `Cmd+R` to run
3. View logs in the Xcode console (bottom pane)

Filter console output in Xcode:
- Search for "Wearable", "WCSession", "StateSync", "StateStore", etc.

### Common Issues

#### Android: "No paired WearOS device found"

- Ensure the watch is paired with the phone via the Wear OS companion app
- Check Bluetooth is enabled on both devices
- Install the watch app (`wear-debug.apk`) on the watch
- Verify the capability string matches in both apps

#### Android: "Not connected to a WearOS device with watch app installed"

- Ensure the watch app is installed and has the correct capability declared
- Check `wearos-app/wear/src/main/res/values/wearable_capability.xml` has `cordova_wearable_wearos`
- Rebuild the watch app after capability changes

#### iOS: watchOS app doesn't appear on watch

- Ensure the watch is paired and unlocked
- Check that the iOS app was built with the embedded watchOS app (via the hook)
- Rebuild the iOS platform: `cordova platform rm ios --nosave && cordova platform add ios`
- Check Xcode build logs for embedding errors

#### iOS: State not syncing

- Check that `startConnectivity()` was called
- Verify both phone and watch apps are running
- Check Xcode console for "heartbeat" logs — should be every 1 second
- Ensure bundle IDs match the pattern: iOS app + `.watchkitapp` for watch app

#### Messages show as alerts when they shouldn't

- Check the message payload structure
- The example app shows alerts for `{ type: "message", message: "..." }` payloads or plain text
- Internal heartbeat messages (`{ heartbeat: "..." }`) are filtered out

## Bundle ID and App Identification

- **Cordova App**: `uk.co.workingedge.cordova.plugin.wearable.example` (defined in `config.xml`)
- **Wear OS App**: Must match Cordova app ID exactly (see `wearos-app/wear/build.gradle`)
- **watchOS App**: Must be Cordova app ID + `.watchkitapp` (e.g., `uk.co.workingedge.cordova.plugin.wearable.example.watchkitapp`)

**Important**: If you change the Cordova app ID in `config.xml`, you must also update:
1. Wear OS app ID in `wearos-app/wear/build.gradle` (`applicationId`)
2. watchOS app bundle ID in the Xcode project (must end with `.watchkitapp`)
3. The `WKCompanionAppBundleIdentifier` in watchOS app Info.plist

## Advanced Topics

### Custom Message Handling

See `www/js/index.js` for examples of:
- Registering message listeners: `Wearable.registerMessageListener(callback)`
- Sending messages: `Wearable.sendMessageToWatch(payload)`
- Filtering message types (heartbeat vs user messages)

### State Sync API

See `www/js/index.js` for examples of:
- Setting state: `Wearable.setState(key, value)`
- Listening for state changes: `Wearable.registerStateListener(callback)`
- Retrieving all state: `Wearable.getAllState()`

### Plugin Events

See `www/js/index.js` for examples of:
- Registering event listeners: `Wearable.registerEventListener(callback)`
- Handling Android events: `isPairedChanged`, `isConnectedChanged`
- Handling iOS events: `sessionReachabilityDidChange`, `sessionWatchStateDidChange`

### Background Execution

- **Android**: Uses a foreground service to keep the message listener active when the app is backgrounded
- **iOS**: State sync via applicationContext works when backgrounded; live messaging requires app to be in foreground or use `transferUserInfo` for delayed delivery

## Troubleshooting

### Build Errors

If you encounter build errors:

1. Remove and re-add platforms:
   ```bash
   cordova platform rm android ios --nosave
   cordova platform add android ios
   ```

2. Clean npm cache and reinstall:
   ```bash
   rm -rf node_modules platforms plugins
   npm install
   cordova platform add android ios
   ```

3. Check Cordova and platform versions:
   ```bash
   cordova --version
   cordova platform ls
   ```

4. Ensure plugin is correctly installed:
   ```bash
   cordova plugin ls
   ```

### Plugin Not Found

If the plugin is not found:

```bash
cordova plugin rm cordova-plugin-wearable --nosave
cordova plugin add file:../
```

### Hook Script Errors (iOS)

If the watchOS embedding hook fails:

1. Check hook script permissions:
   ```bash
   chmod +x hooks/after_prepare/embed-watchos-app.js
   ```

2. Verify watchOS app is built:
   ```bash
   cd ../watchos-app/Wearable\ Plugin\ watchOS\ example/
   xcodebuild -scheme "Wearable Plugin watchOS example Watch App" -configuration Debug -destination 'generic/platform=watchOS' build
   ```

3. Check hook output in Cordova logs (run with `--verbose` flag):
   ```bash
   cordova prepare ios --verbose
   ```

## Additional Resources

- **Main Plugin README**: `../../README.md`
- **Wear OS App README**: `../wearos-app/README.md`
- **watchOS App README**: `../watchos-app/README.md`
- **Plugin Development Guide**: `../../.github/copilot-instructions.md`
- **Plugin API Documentation**: See main README for full JavaScript API reference

## License

This example app is part of the `cordova-plugin-wearable` project and is licensed under the GNU General Public License v3.0 or later. See the `LICENSE` file at the repository root for details.
