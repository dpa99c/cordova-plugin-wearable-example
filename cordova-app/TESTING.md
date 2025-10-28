# Testing the Wearable Plugin

This document describes how to run the automated and manual tests for cordova-plugin-wearable.

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->
**Table of Contents**

- [Prerequisites](#prerequisites)
   - [iOS Testing](#ios-testing)
   - [Android Testing](#android-testing)
   - [Required Plugins](#required-plugins)
- [Switching Between Test Mode and Normal Mode](#switching-between-test-mode-and-normal-mode)
   - [Test Mode (Current Configuration)](#test-mode-current-configuration)
   - [Normal Mode](#normal-mode)
- [Running Automated Tests](#running-automated-tests)
   - [Using cordova-paramedic](#using-cordova-paramedic)
   - [Using VS Code Tasks](#using-vs-code-tasks)
   - [Manual Test Running](#manual-test-running)
- [Running Manual Tests](#running-manual-tests)
   - [Setup Tests](#setup-tests)
   - [Platform Tests](#platform-tests)
   - [Messaging Tests](#messaging-tests)
   - [State Sync Tests](#state-sync-tests)
- [Test Coverage](#test-coverage)
- [Debugging Test Failures](#debugging-test-failures)
   - [Check Prerequisites](#check-prerequisites)
   - [Enable Logging](#enable-logging)
   - [Platform Logs](#platform-logs)
   - [Platform Refresh](#platform-refresh)
   - [Common Issues](#common-issues)
- [Continuous Integration](#continuous-integration)
- [Switching Back to Normal App](#switching-back-to-normal-app)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

## Prerequisites

### iOS Testing
You need a paired iPhone + Apple Watch simulator named **"iPhone 17 Pro"**:

1. Open Xcode
2. Go to **Window > Devices and Simulators**
3. Select **Simulators** tab
4. Click the **+** button
5. Select **iPhone 17 Pro** and pair it with **Apple Watch 11**

### Android Testing
Pair a Wear OS emulator or physical device with your phone/emulator using the Wear OS companion app.

### Required Plugins
The test plugins should already be installed:
- `cordova-plugin-test-framework` (provides the Jasmine test harness)
- `cordova-plugin-wearable-tests` (contains the test suite)

If they're not installed:
```bash
cordova plugin add cordova-plugin-test-framework
cordova plugin add ../../tests
```

## Switching Between Test Mode and Normal Mode

The example app can run in two modes:

### Test Mode (Current Configuration)
In `config.xml`, the start page is set to the test harness:
```xml
<content src="cdvtests/index.html" />
```

This shows the test framework UI with "Auto Tests" and "Manual Tests" tabs.

### Normal Mode
To run the regular example app, change `config.xml`:
```xml
<content src="index.html" />
```

Then run `cordova prepare` to apply the change.

## Running Automated Tests

Automated tests validate the plugin API, state sync, and core functionality using Jasmine.

### Using cordova-paramedic

**Android:**
```bash
cordova-paramedic --platform android --plugin /path/to/cordova-plugin-wearable
```

**iOS:**
```bash
cordova-paramedic --platform ios --plugin /path/to/cordova-plugin-wearable --emulator --target="iPhone-17-Pro, 26.0"
```

**Both platforms:**
```bash
cordova-paramedic --platform android --plugin /path/to/cordova-plugin-wearable
cordova-paramedic --platform ios --plugin /path/to/cordova-plugin-wearable --emulator --target="iPhone-17-Pro, 26.0"
```

### Using VS Code Tasks

From VS Code, run:
- **Terminal > Run Task > test-plugin-android**
- **Terminal > Run Task > test-plugin-ios**
- **Terminal > Run Task > test-plugin-both** (runs both sequentially)

### Manual Test Running

1. Ensure `config.xml` has `<content src="cdvtests/index.html" />`
2. Build and run:
   ```bash
   cordova platform add android
   cordova run android
   ```
3. The app will show the test harness
4. Click **"Auto Tests"** tab
5. Click **"Run"** button

Tests will execute and show pass/fail results.

## Running Manual Tests

Manual tests provide interactive UI for testing real-world scenarios:

1. Ensure `config.xml` has `<content src="cdvtests/index.html" />`
2. Build and run the app (see above)
3. Click **"Manual Tests"** tab
4. Follow the test instructions:

### Setup Tests
- **Configure Plugin**: Initialize with platform-specific options
- **Start Connectivity**: Begin watch communication (Android shows notification)
- **Stop Connectivity**: End watch communication

### Platform Tests
- **Check isSupported**: Should return true on iOS and Android
- **Check isPaired**: Returns true if watch is paired
- **Check isConnected**: Returns true if watch is reachable

### Messaging Tests
- **Register Message Listener**: Listen for messages from watch
- **Send Message to Watch**: Send test message (check watch app receives it)
- **Register Event Listener**: Listen for connectivity events

### State Sync Tests
- **Register State Listener**: Receive state updates
- **Set Simple State**: Set a string value
- **Set Complex State**: Set an object with nested data
- **Get State Value**: Retrieve a specific key
- **Get All State**: View entire state object
- **Remove State Key**: Delete a key
- **Set JSON Pointer Path**: Create nested paths (e.g., `/user/name`)
- **Remove JSON Pointer Path**: Delete nested paths

All manual test results appear in the scrollable log area at the top of the screen.

## Test Coverage

The test suite validates:

- ✅ **API Surface**: All plugin methods exist with correct signatures
- ✅ **Configuration**: Platform-specific options (capability/path on Android)
- ✅ **Platform Support**: isSupported, isPaired, isConnected
- ✅ **State Sync**: Set/get/remove/has operations
- ✅ **JSON Pointers**: Nested path operations
- ✅ **State Listeners**: Real-time state update notifications
- ✅ **Callback API**: Legacy callback-style support
- ✅ **Promise API**: Modern async/await support
- ✅ **Error Handling**: Invalid inputs, empty keys, malformed paths

## Debugging Test Failures

### Check Prerequisites
- Paired simulators/devices are set up correctly
- Watch companion app is installed and running

### Enable Logging
Tests automatically configure `enableLogging: true` in the plugin.

### Platform Logs

**Android:**
```bash
adb logcat -s Wearable:V StateStore:V StateSync:V
```

**iOS:**
View the console in Xcode when running on simulator.

### Platform Refresh
If native code changed since installing the plugin:
```bash
cordova platform rm android --nosave && cordova platform add android
cordova platform rm ios --nosave && cordova platform add ios
```

### Common Issues

**Tests don't appear in the app:**
- Verify `config.xml` has `<content src="cdvtests/index.html" />`
- Run `cordova prepare` after changing config.xml

**Tests fail on isPaired/isConnected:**
- Ensure watch is paired and in range
- On iOS, ensure paired simulator is running
- On Android, check Wear OS app connection

**State sync tests fail:**
- Verify plugin is configured with correct options
- Check that startConnectivity() was called
- Ensure watch companion app is running

**iOS tests don't find simulator:**
- Verify simulator name matches "iPhone 17 Pro"
- Or update test tasks in `.vscode/tasks.json` to match your simulator

## Continuous Integration

For CI environments, use `cordova-paramedic` with appropriate flags:

```bash
# Example: Just build without running (for CI build verification)
cordova-paramedic --platform android --plugin ./ --justbuild

# Example: Run with specific timeout
cordova-paramedic --platform ios --plugin ./ --emulator --target="iPhone-17-Pro, 26.0" --timeout 600000
```

## Switching Back to Normal App

After testing, to restore the example app to normal mode:

1. Edit `config.xml`:
   ```xml
   <content src="index.html" />
   ```

2. Run:
   ```bash
   cordova prepare
   ```

3. Optionally remove test plugins:
   ```bash
   cordova plugin rm cordova-plugin-wearable-tests
   cordova plugin rm cordova-plugin-test-framework
   ```
