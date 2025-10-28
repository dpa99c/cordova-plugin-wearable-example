import Foundation
import WatchConnectivity
import Combine

/// Minimal WCSession wrapper for the watch app.
/// - Provides: activation, sendMessage/transferUserInfo, heartbeat, and Combine publishers for
///   received messages, materialized state updates, and connectivity state.
final class WatchConnectClient: NSObject {
    static let shared = WatchConnectClient()

    private let session: WCSession? = WCSession.isSupported() ? WCSession.default : nil

    // Publishers
    let receivedMessagePublisher = PassthroughSubject<[String: Any], Never>()
    let applicationContextPublisher = PassthroughSubject<[String: Any], Never>()
    let connectivityPublisher = CurrentValueSubject<Bool, Never>(false)

    // Heartbeat
    private var heartbeatTimer: Timer?
    private var heartbeatArmed = false
    private var lastPhoneHeartbeat: Date?
    private var lastLiveMessageError: Date?
    private let liveMessageBackoff: TimeInterval = 5.0
    private let heartbeatInterval: TimeInterval = 1.0
    private let heartbeatStaleThreshold: TimeInterval = 4.0

    // Session state
    private var activationState: WCSessionActivationState = .notActivated
    private var latestApplicationContext: [String: Any] = [:]

    private override init() {
        super.init()
        session?.delegate = self
    }

    func activate() {
        guard let session = session, activationState != .activated else { return }
        session.activate()
        logSessionSnapshot(reason: "activate")
        updateConnectivityState()

        if activationState == .activated {
            startHeartbeatIfNeeded()
            let context = session.receivedApplicationContext
            if !context.isEmpty {
                handleApplicationContext(context)
            }
        }
    }

    func deactivate() {
        stopHeartbeat()
        Logger.verbose("WatchConnectClient deactivated")
    }

    // MARK: - Sending

    /// Send an immediate message if possible, otherwise fall back to transferUserInfo.
    /// Wraps payload under `data` to match the iOS plugin expectations.
    func sendMessage(_ message: [String: Any]) {
        guard let session = session else { return }

        let payload: [String: Any] = ["data": message]

        let inBackoff: Bool
        if let lastError = lastLiveMessageError {
            inBackoff = Date().timeIntervalSince(lastError) < liveMessageBackoff
        } else {
            inBackoff = false
        }

        if session.isReachable && !inBackoff {
            Logger.verbose("Sending message via sendMessage: \(message)")
            session.sendMessage(payload, replyHandler: nil) { [weak self] error in
                Logger.error("sendMessage error: \(error), falling back to transferUserInfo")
                self?.lastLiveMessageError = Date()
                _ = session.transferUserInfo(payload)
                self?.logSessionSnapshot(reason: "sendMessageErrorFallback")
            }
        } else {
            if inBackoff {
                Logger.verbose("Live messaging in backoff, using transferUserInfo: \(message)")
            } else {
                Logger.verbose("Sending message via transferUserInfo: \(message)")
            }
            _ = session.transferUserInfo(payload)
        }
    }

    /// Update applicationContext (best-effort). Use small payloads.
    func updateApplicationContext(_ context: [String: Any]) {
        latestApplicationContext = context
        guard let session = session else { return }
        do {
            Logger.verbose("Updating application context: \(context)")
            try session.updateApplicationContext(context)
        } catch {
            Logger.error("updateApplicationContext error: \(error)")
            logSessionSnapshot(reason: "updateContextError")
        }
    }

    func currentApplicationContext() -> [String: Any] {
        if !latestApplicationContext.isEmpty {
            return latestApplicationContext
        }
        if let session = session {
            let received = session.receivedApplicationContext
            if !received.isEmpty { return received }
        }
        return [:]
    }

    // MARK: - Context management

    private func emitCachedApplicationContext() {
        guard !latestApplicationContext.isEmpty else { return }
        applicationContextPublisher.send(latestApplicationContext)
    }

    private func handleApplicationContext(_ context: [String: Any]) {
        Logger.debug("WatchConnectClient handleApplicationContext processing keys: \(Array(context.keys))")
        var payload = context
        if let hb = payload["heartbeat"] as? String, hb == "phone" {
            lastPhoneHeartbeat = Date()
            payload.removeValue(forKey: "heartbeat")
            updateConnectivityState()
        }

        if !payload.isEmpty {
            Logger.debug("WatchConnectClient publishing applicationContext with \(payload.count) keys")
            latestApplicationContext = payload
            applicationContextPublisher.send(payload)
        } else {
            Logger.verbose("WatchConnectClient skipping empty applicationContext publish")
        }
    }

    // MARK: - Heartbeat

    private func startHeartbeatIfNeeded() {
        guard activationState == .activated, !heartbeatArmed else { return }
        heartbeatArmed = true
        DispatchQueue.main.async {
            Logger.verbose("Starting heartbeat")
            self.heartbeatTimer?.invalidate()
            self.heartbeatTimer = Timer.scheduledTimer(withTimeInterval: self.heartbeatInterval, repeats: true) { [weak self] _ in
                self?.sendHeartbeat()
                self?.updateConnectivityState()
            }
        }
    }

    private func stopHeartbeat() {
        heartbeatArmed = false
        Logger.verbose("Stopping heartbeat")
        DispatchQueue.main.async {
            self.heartbeatTimer?.invalidate()
            self.heartbeatTimer = nil
        }
    }

    private func sendHeartbeat() {
        sendMessage(["heartbeat": "watch"])
    }

    private func updateConnectivityState() {
        guard let session = session else {
            connectivityPublisher.send(false)
            return
        }

        let reachable = session.isReachable
        let heartbeatFresh = (lastPhoneHeartbeat != nil) && (abs(lastPhoneHeartbeat!.timeIntervalSinceNow) < heartbeatStaleThreshold)

        // Connectivity is based purely on heartbeat freshness, not native reachability
        // This ensures we respect the phone's stopConnectivity call
        let connected = heartbeatFresh
        connectivityPublisher.send(connected)
        Logger.debug("Connectivity state updated: reachable=\(reachable), heartbeatFresh=\(heartbeatFresh), connected=\(connected)")
    }
}

// MARK: - WCSessionDelegate
extension WatchConnectClient: WCSessionDelegate {
    func session(_ session: WCSession, activationDidCompleteWith activationState: WCSessionActivationState, error: Error?) {
        self.activationState = activationState
        if let error = error {
            Logger.error("activationDidComplete error: \(error)")
        }
        logSessionSnapshot(reason: "activationDidComplete")
        updateConnectivityState()

        if activationState == .activated {
            startHeartbeatIfNeeded()
            let context = session.receivedApplicationContext
            if !context.isEmpty {
                handleApplicationContext(context)
            } else {
                emitCachedApplicationContext()
            }
        }
    }

    func sessionReachabilityDidChange(_ session: WCSession) {
        updateConnectivityState()
    }

    func session(_ session: WCSession, didReceiveMessage message: [String: Any]) {
        // Filter out internal heartbeats
        let payload = normalizeInbound(message)
        if let hb = payload["heartbeat"] as? String, hb == "phone" {
            lastPhoneHeartbeat = Date()
            updateConnectivityState()
            return
        }
        receivedMessagePublisher.send(payload)
    }

    func session(_ session: WCSession, didReceiveMessage message: [String: Any], replyHandler: @escaping ([String: Any]) -> Void) {
        // Handle same as above, then optionally reply
        let payload = normalizeInbound(message)
        if let hb = payload["heartbeat"] as? String, hb == "phone" {
            lastPhoneHeartbeat = Date()
            updateConnectivityState()
            replyHandler([:])
            return
        }
        receivedMessagePublisher.send(payload)
        replyHandler([:])
    }

    func session(_ session: WCSession, didReceiveUserInfo userInfo: [String: Any] = [:]) {
        let payload = normalizeInbound(userInfo)
        if let hb = payload["heartbeat"] as? String, hb == "phone" {
            lastPhoneHeartbeat = Date()
            updateConnectivityState()
            return
        }
        receivedMessagePublisher.send(payload)
    }

    func session(_ session: WCSession, didReceiveApplicationContext applicationContext: [String: Any]) {
        Logger.debug("WatchConnectClient didReceiveApplicationContext keys: \(Array(applicationContext.keys))")
        handleApplicationContext(applicationContext)
    }

    private func normalizeInbound(_ message: [String: Any]) -> [String: Any] {
        if let data = message["data"] as? [String: Any] {
            return data
        }
        return message
    }

    private func logSessionSnapshot(reason: String) {
        guard let session = session else { return }
        let activation = session.activationState
        let reachable = session.isReachable
        #if os(watchOS)
        let companionInstalled = session.isCompanionAppInstalled
        Logger.debug("WCSession snapshot [\(reason)]: activation=\(activation.rawValue) reachable=\(reachable) companionInstalled=\(companionInstalled) hasContentPending=\(session.hasContentPending)")
        #else
        Logger.debug("WCSession snapshot [\(reason)]: activation=\(activation.rawValue) reachable=\(reachable) hasContentPending=\(session.hasContentPending)")
        #endif
    }

}
