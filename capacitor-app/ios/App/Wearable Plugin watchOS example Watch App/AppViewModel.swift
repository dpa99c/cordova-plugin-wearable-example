//
//  ContentView.swift
//  Wearable Plugin watchOS example Watch App
//
//  Created by Dave Alden on 13/10/2025.
//

import SwiftUI
import Combine

final class AppViewModel: ObservableObject {
    @Published var connected: Bool = false
    @Published var receivedMessage: String?

    private var cancellables = Set<AnyCancellable>()

    init() {
        Logger.info("AppViewModel initialized")
        WatchConnectClient.shared.connectivityPublisher
            .removeDuplicates()
            .receive(on: DispatchQueue.main)
            .sink { [weak self] connected in
                self?.connected = connected
                Logger.debug("AppViewModel connectivity updated: connected=\(connected)")
            }
            .store(in: &cancellables)

        WatchConnectClient.shared.receivedMessagePublisher
            .receive(on: DispatchQueue.main)
            .sink { [weak self] msg in
                let payload = (msg["data"] as? [String: Any]) ?? msg
                // Prefer a "message" key if present
                if let text = payload["message"] as? String {
                    self?.receivedMessage = text
                    Logger.verbose("Received message: \(text)")
                } else if let json = try? JSONSerialization.data(withJSONObject: payload, options: [.prettyPrinted]),
                    let str = String(data: json, encoding: .utf8) {
                    self?.receivedMessage = str
                    Logger.verbose("Received message: \(str)")
                } else {
                    self?.receivedMessage = "<binary>"
                    Logger.verbose("Received binary message")
                }
            }
            .store(in: &cancellables)
    }
}
