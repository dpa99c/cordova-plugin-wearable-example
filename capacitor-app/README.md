# cordova-plugin-wearable — Capacitor Example App

This directory contains a complete Capacitor example application demonstrating the `cordova-plugin-wearable` plugin. The app shows how to communicate with companion watch apps on both Wear OS (Android) and watchOS (iOS) using a unified JavaScript API.

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->
**Table of Contents**

- [Overview](#overview)
- [Quick Summary](#quick-summary)
  - [Quick links](#quick-links)
- [Prerequisites](#prerequisites)
  - [General Requirements](#general-requirements)
  - [Android/Wear OS Requirements](#androidwear-os-requirements)
  - [iOS/watchOS Requirements](#ioswatchos-requirements)
- [Installation & Setup](#installation--setup)
  - [1. Clone the Repository](#1-clone-the-repository)
  - [2. Install Dependencies](#2-install-dependencies)
  - [3. Build Web Assets](#3-build-web-assets)
  - [4. Sync with Native Platforms](#4-sync-with-native-platforms)
  - [5. Apply Manual Plugin Configuration](#5-apply-manual-plugin-configuration)
- [Building the Example App](#building-the-example-app)
  - [Android](#android)
  - [iOS](#ios)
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
- [Development Workflow](#development-workflow)
  - [Making Changes to Web Assets](#making-changes-to-web-assets)
  - [Making Changes to Plugin Native Code](#making-changes-to-plugin-native-code)
  - [Making Changes to Watch Apps](#making-changes-to-watch-apps)
    - [Wear OS](#wear-os)
    - [watchOS](#watchos)
- [Available npm Scripts](#available-npm-scripts)
- [Debugging](#debugging)
  - [Android Debug Logging](#android-debug-logging)
  - [iOS Debug Logging](#ios-debug-logging)
  - [Chrome DevTools (Android)](#chrome-devtools-android)
  - [Safari Web Inspector (iOS)](#safari-web-inspector-ios)
  - [Common Issues](#common-issues)
    - [Android: "No paired WearOS device found"](#android-no-paired-wearos-device-found)
    - [Android: "Not connected to a WearOS device with watch app installed"](#android-not-connected-to-a-wearos-device-with-watch-app-installed)
    - [Android: Plugin not found](#android-plugin-not-found)
    - [iOS: watchOS app doesn't appear on watch](#ios-watchos-app-doesnt-appear-on-watch)
    - [iOS: State not syncing](#ios-state-not-syncing)
    - [iOS: Plugin not found](#ios-plugin-not-found)
    - [Build Errors After Plugin Update](#build-errors-after-plugin-update)
- [Bundle ID and App Identification](#bundle-id-and-app-identification)
- [Advanced Topics](#advanced-topics)
  - [Custom Message Handling](#custom-message-handling)
  - [State Sync API](#state-sync-api)
  - [Plugin Events](#plugin-events)
  - [Background Execution](#background-execution)
  - [Capacitor Plugins](#capacitor-plugins)
- [Differences from Cordova Example](#differences-from-cordova-example)
  - [Build System](#build-system)
  - [Plugin Installation](#plugin-installation)
  - [watchOS Integration](#watchos-integration)
  - [Platform Structure](#platform-structure)
  - [Native Development](#native-development)
- [Troubleshooting](#troubleshooting)
  - [Plugin Not Loaded](#plugin-not-loaded)
  - [Native Bridge Errors](#native-bridge-errors)
  - [Build Errors](#build-errors)
- [Resources](#resources)
- [License](#license)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

## Overview

The example app provides:

- **Message sending**: Send messages from phone to watch and receive messages from watch
- **State synchronization**: Two-way state sync for toggle buttons (Alpha/Beta) using the plugin's LWW CRDT state sync feature
- **Connectivity management**: Start/stop connectivity, monitor pairing and connection status
- **Event handling**: Listen for platform-specific lifecycle events (pairing changes, reachability changes)
- **Debug logging**: Real-time log display showing all plugin operations

The app demonstrates both callback-style and Promise-based API usage, making it a useful reference for integrating the plugin into your own Capacitor projects.

## Quick Summary

- **Application ID**: `uk.co.workingedge.cordova.plugin.wearable.example`
- **App Name**: Wearable Plugin example
- **Capacitor Version**: ^6.0.0
- **Platforms**: 
  - `@capacitor/android` ^6.0.0
  - `@capacitor/ios` ^6.0.0
- **Plugin**: `cordova-plugin-wearable` (installed via npm)
- **UI Framework**: Plain HTML/CSS with jQuery for DOM manipulation
- **Build System**: Vite (for web assets), Capacitor CLI (for native builds)

### Quick links

- **Native refresh**: After editing code under `node_modules/cordova-plugin-wearable/src/android` or `src/ios`, re-run `npx cap sync` followed by a clean build in Android Studio/Xcode so the updated sources are copied.
- **Watch companions**: Build/install the Wear OS app from `../wearos-app/` (`./gradlew :wear:installDebug`) and the watchOS app from `../watchos-app/` (`xcodebuild -scheme "Wearable Plugin watchOS example Watch App" ...`) before testing connectivity.
- **Automated tests**: Use the Cordova sample (`../cordova-app/`) for the paramedic suite; it shares a UI with this Capacitor project so behaviors map one-to-one.

## Prerequisites

### General Requirements

- **Node.js**: Version 18+ (required for Capacitor 6)
- **Capacitor CLI**: Install globally with `npm install -g @capacitor/cli`
- **Git**: To clone the repository

### Android/Wear OS Requirements

- **Java JDK**: Version 17 or later (required for Capacitor 6)
- **Android SDK**: 
  - Android SDK Platform-Tools
  - Android SDK Build-Tools (version matching your target SDK)
  - Android SDK Platform API 26 or later (minimum SDK for Wear OS)
- **Android Studio**: Recommended for easier SDK management and device debugging
- **Gradle**: Bundled with Android Studio (Gradle 8.x for Capacitor 6)
- **Physical Devices** (recommended for testing):
  - Android phone (API 26+)
  - Wear OS watch paired with the phone

### iOS/watchOS Requirements

- **macOS**: Required for iOS/watchOS development
- **Xcode**: Version 15 or later with Swift 5 toolchain
- **iOS SDK**: iOS 15.0 or later
- **watchOS SDK**: watchOS 9.0 or later
- **CocoaPods**: Required by Capacitor iOS (install with `sudo gem install cocoapods`)
- **Physical Devices** (recommended for testing):
  - iPhone (iOS 15+)
  - Apple Watch (watchOS 9+) paired with the iPhone

## Installation & Setup

### 1. Clone the Repository

```bash
git clone https://github.com/dpa99c/cordova-plugin-wearable-example.git
cd cordova-plugin-wearable-example/capacitor-app
```

### 2. Install Dependencies

```bash
npm install
```

This installs:
- Capacitor core and platform packages (`@capacitor/core`, `@capacitor/android`, `@capacitor/ios`)
- `cordova-plugin-wearable` from npm
- Vite for building web assets
- jQuery and other web dependencies

### 3. Build Web Assets

```bash
npm run build
```

This compiles the web assets (HTML, CSS, JS) from `src/` to `dist/` using Vite.

### 4. Sync with Native Platforms

```bash
npx cap sync
```

This copies the built web assets to the native platform projects and updates native dependencies.

**Note**: Unlike Cordova, Capacitor does not automatically apply plugin modifications. You must manually configure the native projects following the steps in the main plugin README under "Capacitor manual steps".

### 5. Apply Manual Plugin Configuration

Follow the detailed instructions in the main plugin README (at the repository root) under the **"Capacitor manual steps"** section to:

- Configure Android dependencies and manifest entries
- Add Swift source files and frameworks to iOS project
- Ensure proper native plugin integration

**Quick summary for Android:**
- Add Gradle dependencies to `android/app/build.gradle`
- Add permissions to `android/app/src/main/AndroidManifest.xml`
- Add foreground service declaration to manifest

**Quick summary for iOS:**
- Open `ios/App/App.xcworkspace` in Xcode
- Add `WatchConnectivity.framework` to the project
- The watchOS app is already embedded in the Xcode project

## Building the Example App

### Android

Open the project in Android Studio:

```bash
npx cap open android
```

Then build via Android Studio's **Build > Build Bundle(s) / APK(s) > Build APK(s)** menu.

Or build from command line:

```bash
cd android
./gradlew assembleDebug
cd ..
```

The APK will be generated at:
```
android/app/build/outputs/apk/debug/app-debug.apk
```

### iOS

Open the project in Xcode:

```bash
npx cap open ios
```

Then build via Xcode's **Product > Build** menu (`Cmd+B`).

**Important**: Always open the `.xcworkspace` file (not `.xcodeproj`) as it includes CocoaPods dependencies and the embedded watchOS app.

## Running the Example App

### Android/Wear OS

#### Run on Emulator

```bash
npx cap run android
```

Or open in Android Studio and press the Run button (green play icon).

Requirements:
- Android Emulator created via Android Studio AVD Manager
- Emulator running before executing the command

#### Run on Physical Device

```bash
npx cap run android --target <device-id>
```

Or use Android Studio:
1. Connect Android phone via USB with developer mode and USB debugging enabled
2. Select the device from the device dropdown
3. Press Run

#### Manual Installation

```bash
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

### iOS/watchOS

#### Run on Simulator

```bash
npx cap run ios
```

Or open in Xcode:

```bash
npx cap open ios
```

Then select an iPhone simulator and press `Cmd+R`.

#### Run on Physical Device

iOS requires code signing for physical device deployment.

**Using Xcode** (recommended):
1. Open the workspace: `npx cap open ios`
2. Select the iOS App target
3. Go to **Signing & Capabilities** tab
4. Select your development team
5. Connect your iPhone via USB
6. Select your device from the device dropdown
7. Press `Cmd+R` to build and run

**Note**: The watchOS app is already embedded in the iOS project under `ios/App/App.xcworkspace`. When you deploy the iOS app to a paired iPhone, the watch app will also be installed on the paired Apple Watch.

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

**Note**: Unlike the Cordova example, the Capacitor Android app and Wear OS app remain separate projects. There is no embedding step required.

### watchOS Watch App

The watchOS companion app is located at `../watchos-app/` and is **already embedded** in the Capacitor iOS project at `ios/App/App.xcworkspace`.

Unlike the Cordova example (which uses a hook script to embed the watch app dynamically), the Capacitor example has the watchOS app pre-configured in the Xcode workspace.

To modify the watchOS app:

1. Open the Capacitor iOS workspace: `npx cap open ios`
2. The watch app target is already present in the workspace
3. Make your changes to the watch app code
4. Build the iOS App target in Xcode — the watch app will build automatically

To rebuild the watchOS app standalone:

```bash
cd ../watchos-app/Wearable\ Plugin\ watchOS\ example/
xcodebuild -scheme "Wearable Plugin watchOS example Watch App" -configuration Debug -destination 'generic/platform=watchOS' build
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

1. Build and run the Capacitor app on your Android phone
2. Install and run the Wear OS app on your paired watch (see instructions above)
3. On the phone app, press **Connect**
4. Check the log for "Connectivity started" and "Connection state: connected"
5. Press **Alpha** or **Beta** on the phone — the watch should mirror the toggle
6. Press **Alpha** or **Beta** on the watch — the phone should mirror the toggle
7. Press **Send Message** on the phone — the watch should show a dismissible dialog
8. Press **Send** on the watch — the phone should show an alert dialog

#### iOS/watchOS

1. Build and run the iOS app on your iPhone (the watchOS app is already embedded)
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

The example app configures the plugin in `src/js/index.js`:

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
capacitor-app/
├── capacitor.config.ts     # Capacitor configuration
├── package.json            # Dependencies and scripts
├── vite.config.ts          # Vite build configuration
├── android/                # Android native project
│   ├── app/
│   │   ├── build.gradle
│   │   └── src/main/
│   │       ├── AndroidManifest.xml
│   │       └── java/cordova/plugin/wearable/  # Plugin Kotlin sources
│   └── build.gradle
├── ios/                    # iOS native project
│   └── App/
│       ├── App.xcworkspace  # Open this in Xcode (includes watch app)
│       └── Pods/
├── src/                    # Web app source
│   ├── index.html          # Main HTML page
│   ├── css/
│   │   └── index.css       # Styles
│   └── js/
│       └── index.js        # App logic and plugin usage examples
├── dist/                   # Compiled web assets (generated by Vite)
└── README.md               # This file
```

## Development Workflow

### Making Changes to Web Assets

1. Edit files in `src/` (HTML, CSS, JS)
2. Rebuild web assets:
   ```bash
   npm run build
   ```
3. Copy to native platforms:
   ```bash
   npx cap copy
   ```

### Making Changes to Plugin Native Code

When you make changes to the plugin's native code (in the main plugin repository):

1. Rebuild the plugin in the main repository
2. Update the plugin in this project:
   ```bash
   npm install cordova-plugin-wearable@latest
   ```
3. Re-apply manual configuration steps (if native files changed)
4. Sync platforms:
   ```bash
   npx cap sync
   ```

### Making Changes to Watch Apps

#### Wear OS

```bash
cd ../wearos-app
./gradlew :wear:assembleDebug
adb -s <watch-device-id> install -r wear/build/outputs/apk/debug/wear-debug.apk
```

#### watchOS

1. Open `ios/App/App.xcworkspace` in Xcode
2. Make changes to the watch app target
3. Build the iOS App target (watch app builds automatically)

## Available npm Scripts

```bash
# Build web assets with Vite
npm run build

# Start Vite dev server (for web-only development)
npm run dev

# Preview production build locally
npm run preview

# Sync all platforms
npx cap sync

# Sync specific platform
npx cap sync android
npx cap sync ios

# Open in native IDE
npx cap open android
npx cap open ios

# Run on device/emulator
npx cap run android
npx cap run ios
```

## Debugging

### Android Debug Logging

View logcat output filtered for the plugin:

```bash
adb logcat -s Wearable:V WearableFGService:V WearableClient:V WatchListener:V
```

For the watch app:

```bash
adb -s <watch-device-id> logcat -s RealWearableClient:V Wearable:V
```

### iOS Debug Logging

1. Open the workspace: `npx cap open ios`
2. Build and run on a device or simulator
3. View logs in the Xcode console (bottom pane)

Filter console output in Xcode:
- Search for "Wearable", "WCSession", "StateSync", "StateStore", etc.

### Chrome DevTools (Android)

For debugging web assets on Android:

1. Connect your Android device via USB
2. Enable USB debugging on the device
3. Open Chrome and navigate to `chrome://inspect`
4. Find your app in the device list and click "inspect"

### Safari Web Inspector (iOS)

For debugging web assets on iOS:

1. Enable Web Inspector on iOS: **Settings > Safari > Advanced > Web Inspector**
2. Connect your iPhone via USB
3. Open Safari on macOS
4. Go to **Develop > [Your iPhone] > [App Name]**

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

#### Android: Plugin not found

- Verify manual configuration was applied (Kotlin sources copied, dependencies added)
- Run `npx cap sync android` to update the platform
- Check `android/app/build.gradle` has the required dependencies
- Check `android/app/src/main/java/cordova/plugin/wearable/` contains the Kotlin source files

#### iOS: watchOS app doesn't appear on watch

- Ensure the watch is paired and unlocked
- Check that the iOS app was built with the embedded watchOS app
- Open `ios/App/App.xcworkspace` in Xcode and verify the watch app target exists
- Clean and rebuild the project in Xcode

#### iOS: State not syncing

- Check that `startConnectivity()` was called
- Verify both phone and watch apps are running
- Check Xcode console for "heartbeat" logs — should be every 1 second
- Ensure bundle IDs match the pattern: iOS app + `.watchkitapp` for watch app

#### iOS: Plugin not found

- Verify manual configuration was applied (Swift sources added to Xcode project)
- Check that `WatchConnectivity.framework` is linked
- Run `npx cap sync ios` to update the platform
- Open `ios/App/App.xcworkspace` and verify the Swift source files are in the project

#### Build Errors After Plugin Update

If you encounter build errors after updating the plugin:

1. Clean build folders:
   ```bash
   rm -rf android/build android/app/build
   rm -rf ios/App/build
   ```

2. Re-sync platforms:
   ```bash
   npx cap sync
   ```

3. Re-apply manual configuration steps from the main plugin README

4. Rebuild in the native IDE

## Bundle ID and App Identification

- **Capacitor App**: `uk.co.workingedge.cordova.plugin.wearable.example` (defined in `capacitor.config.ts`)
- **Wear OS App**: Must match Capacitor app ID exactly (see `wearos-app/wear/build.gradle`)
- **watchOS App**: Must be Capacitor app ID + `.watchkitapp` (e.g., `uk.co.workingedge.cordova.plugin.wearable.example.watchkitapp`)

**Important**: If you change the Capacitor app ID in `capacitor.config.ts`, you must also update:
1. Wear OS app ID in `wearos-app/wear/build.gradle` (`applicationId`)
2. watchOS app bundle ID in the Xcode project (must end with `.watchkitapp`)
3. The `WKCompanionAppBundleIdentifier` in watchOS app Info.plist

## Advanced Topics

### Custom Message Handling

See `src/js/index.js` for examples of:
- Registering message listeners: `Wearable.registerMessageListener(callback)`
- Sending messages: `Wearable.sendMessageToWatch(payload)`
- Filtering message types (heartbeat vs user messages)

### State Sync API

See `src/js/index.js` for examples of:
- Setting state: `Wearable.setState(key, value)`
- Listening for state changes: `Wearable.registerStateListener(callback)`
- Retrieving all state: `Wearable.getAllState()`

### Plugin Events

See `src/js/index.js` for examples of:
- Registering event listeners: `Wearable.registerEventListener(callback)`
- Handling Android events: `isPairedChanged`, `isConnectedChanged`
- Handling iOS events: `sessionReachabilityDidChange`, `sessionWatchStateDidChange`

### Background Execution

- **Android**: Uses a foreground service to keep the message listener active when the app is backgrounded
- **iOS**: State sync via applicationContext works when backgrounded; live messaging requires app to be in foreground or use `transferUserInfo` for delayed delivery

### Capacitor Plugins

This example uses Capacitor's native plugin bridge. The `cordova-plugin-wearable` plugin works with Capacitor but requires manual configuration of native projects.

Key differences from Cordova:
- No automatic plugin installation hooks
- Native projects are persistent (not regenerated)
- Uses Capacitor's `@capacitor/core` bridge instead of Cordova's exec bridge


## Differences from Cordova Example

This Capacitor example differs from the Cordova example in several ways:

### Build System

- **Cordova**: Uses Cordova CLI, platforms are regenerated
- **Capacitor**: Uses Vite for web assets, native projects are persistent

### Plugin Installation

- **Cordova**: Automatic via `plugin.xml` hooks
- **Capacitor**: Manual configuration required (native sources, dependencies, manifest)

### watchOS Integration

- **Cordova**: Hook script (`embed-watchos-app.js`) dynamically embeds watch app
- **Capacitor**: Watch app pre-configured in Xcode workspace

### Platform Structure

- **Cordova**: `platforms/` directory is volatile and regenerated
- **Capacitor**: `android/` and `ios/` directories are persistent and version-controlled

### Native Development

- **Cordova**: Avoid editing platform projects directly
- **Capacitor**: Native projects are the source of truth, edit them directly

## Troubleshooting

### Plugin Not Loaded

If you see "Wearable is not defined":

1. Check that the plugin JS is loaded in your `index.html`
2. Verify `npm install cordova-plugin-wearable` completed successfully
3. Ensure Vite is building and bundling the plugin correctly
4. Check browser console for import errors

### Native Bridge Errors

If you see "Plugin not found" or bridge errors:

1. Verify manual configuration was applied to native projects
2. Run `npx cap sync` to update platforms
3. Check that Capacitor version is compatible (^6.0.0)
4. Verify native source files are in the correct locations

### Build Errors

If you encounter build errors:

1. Clean build folders and reinstall:
   ```bash
   rm -rf node_modules package-lock.json
   npm install
   npm run build
   npx cap sync
   ```

2. Check Capacitor and platform versions:
   ```bash
   npx cap doctor
   ```

3. Ensure manual plugin configuration is complete

## Resources

- **Main Plugin Repo**: https://github.com/dpa99c/cordova-plugin-wearable
- **Example Repo**: https://github.com/dpa99c/cordova-plugin-wearable-example
- **Capacitor Docs**: https://capacitorjs.com/docs
- **Plugin Manual Setup**: See main plugin README "Capacitor manual steps" section

## License

This example app is provided as-is for demonstration purposes. The `cordova-plugin-wearable` plugin is licensed under the GNU General Public License v3.0 or later.
