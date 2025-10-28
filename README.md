cordova-plugin-wearable-example
===============================

This repo contains example Cordova, Capacitor, Wear OS, and watchOS projects demonstrating the usage of the [cordova-plugin-wearable](https://github.com/dpa99c/cordova-plugin-wearable) plugin, along with instructions for running the included automated and manual test suites.

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->
**Table of Contents** 

- [Prerequisites](#prerequisites)
- [Example projects](#example-projects)
- [Running the example app](#running-the-example-app)
- [Testing the plugin](#testing-the-plugin)
  - [Installing test framework](#installing-test-framework)
  - [Running manual tests](#running-manual-tests)
- [iOS paired simulator notes](#ios-paired-simulator-notes)
- [Troubleshooting](#troubleshooting)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->


# Prerequisites

- Cordova development environment (Cordova CLI, Android SDK, Xcode for iOS)
- Paired watch devices or simulators:
  - iOS: Create a paired simulator in Xcode named exactly: "iPhone 17 Pro"
  - Android: Pair a Wear OS emulator or physical device with your phone/emulator using the Wear OS companion app

# Example projects

- `cordova-app/`: Cordova/PhoneGap example that exercises the entire plugin API, state sync flows, and embeds the watchOS companion via a Cordova hook.
- `capacitor-app/`: Capacitor example showcasing manual integration steps (adding JS shim, Kotlin/Swift sources, Gradle/Xcode tweaks) alongside a simple UI that mirrors the Cordova sample.
- `wearos-app/`: Standalone Wear OS companion app (Gradle project) used for testing capability discovery, messaging, and state sync.
- `watchos-app/`: Xcode workspace containing the watchOS companion app and shared Swift code used by the Cordova and Capacitor examples.

# Running the example app

1. Clone the repositories as siblings so you can add the plugin locally:

```bash
git clone https://github.com/dpa99c/cordova-plugin-wearable.git
git clone https://github.com/dpa99c/cordova-plugin-wearable-example.git

# work in the example app directory
cd cordova-plugin-wearable-example/cordova-app

# add the plugin from the sibling repo
cordova plugin add ../../cordova-plugin-wearable
```

2. Build and run the example app:

** Android & Wear OS **

- Wear OS: Open `wearos-app/` in Android Studio and build & run the Wear OS companion app on your paired Wear OS device or emulator.
- Android: `cd cordova-plugin-wearable-example/cordova-app && cordova platform add android && cordova run android `

** iOS & watchOS **

- `cd cordova-plugin-wearable-example/cordova-app && cordova platform add ios`
- Open the generated Xcode project `cordova-plugin-wearable-example/cordova-app/platforms/ios/Wearable Plugin example.xcworkspace` 
- Set the signing team and bundle identifier for both the iOS app (Wearable Plugin example) and the watchOS companion app (Wearable Plugin watchOS example Watch App) targets
- Set the run target as the watchOS app scheme (Wearable Plugin watchOS example Watch App) and select the paired Apple Watch simulator or device
- Press run: the app will build and install both the iOS app and the watchOS companion app
- The Apple Watch should launch the watchOS app automatically; the iPhone app can be launched manually once installed


# Testing the plugin

The plugin repository contains an automated test suite which uses [cordova-paramedic](https://github.com/apache/cordova-paramedic).
These tests can also be run manually via a test harness included in the example Cordova app.

## Installing test framework

To install the test framework and the tests into the example Cordova app:

```bash
cd cordova-plugin-wearable-example/cordova-app
cordova plugin add cordova-plugin-test-framework
# install the tests plugin from the plugin repo (assumes sibling clone)
cordova plugin add ../../cordova-plugin-wearable/tests

# Set the app start page to the test harness (edit config.xml):
# <content src="cdvtests/index.html" />
```

## Running manual tests

Manual testing is useful to exercise behavior that requires a paired device, UI flows, or real-world timing. Use these steps after installing the example app with the plugin and the watch companion app.

1. Build and run the example app with the tests installed.
   - Android: `cordova platform add android && cordova run android`
   - iOS: `cordova platform add ios && cordova run ios --emulator --target="iPhone-17-Pro, 26.0"` (ensure the paired simulator exists)
2. On the phone app, open the **Tests** menu.
3. Click the **Manual Tests** tab and follow the step-by-step instructions for each test.

Key manual checks:

- Setup: configure plugin options (enableLogging etc.), start/stop connectivity from the phone app
- Platform checks: verify `isSupported`, `isPaired`, `isConnected` results
- Messaging: register listeners on both phone and watch; send messages both directions and confirm receipt
- State sync: set/get/remove state keys, test JSON pointer access, and validate state listeners receive updates

Manual tests require the watch companion app to be installed and running for full coverage. For Wear OS, install the companion APK produced by the example `wear` module. For watchOS, build the iOS example and ensure the watch app is embedded (the example repo includes the embed hook to automate this).

These commands also have matching VS Code tasks (`test-plugin-android`, `test-plugin-ios`, `test-plugin-both`) and npm scripts (`npm run test:android`, `npm run test:ios`, `npm run test:both`) defined in `cordova-app/package.json`.

# iOS paired simulator notes

To create a paired simulator in Xcode:

1. Xcode → Window → Devices and Simulators
2. Select the **Simulators** tab
3. Click **+** and create an iPhone simulator paired with an Apple Watch simulator
4. Name the pair (the example tests reference "iPhone 17 Pro") or update task names to match your pair

# Troubleshooting

- If capability queries return empty, confirm the phone and watch app package identifiers and signing key match
- If messages don't arrive, try `DataClient` fallback tests in the example (a simple `/ping` DataItem)
- Use `adb logcat` (Android) and Xcode console (iOS) to capture logs; useful tags include: `RealWearableClient`, `WearableForegroundService`, `WatchConnect`, `ListenerBridge`

