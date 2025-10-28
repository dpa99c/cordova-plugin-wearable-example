//
//  Wearable_Plugin_watchOS_exampleApp.swift
//  Wearable Plugin watchOS example Watch App
//
//  Created by Dave Alden on 13/10/2025.
//

import SwiftUI

@main
struct Wearable_Plugin_watchOS_example_Watch_AppApp: App {
    @StateObject private var appModel = AppViewModel()
    @Environment(\.scenePhase) private var scenePhase
    @WKExtensionDelegateAdaptor private var extensionDelegate: ExtensionDelegate

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(appModel)
                .onAppear {
                    // Activate the WatchConnectivity client when the app appears
                    WatchConnectClient.shared.activate()
                    Logger.info("WatchConnectClient activated")
                    // Schedule background refresh
                    extensionDelegate.scheduleBackgroundRefresh()
                }
                .onDisappear {
                    // Stop heartbeat when app is backgrounded/removed (best-effort)
                    WatchConnectClient.shared.deactivate()
                    Logger.info("WatchConnectClient deactivated")
                }
                .onChange(of: scenePhase) { newPhase in
                    if newPhase == .active {
                        Logger.debug("Scene became active - posting AppResumed notification")
                        NotificationCenter.default.post(name: Notification.Name("AppResumed"), object: nil)
                    }
                }
        }
    }
}
