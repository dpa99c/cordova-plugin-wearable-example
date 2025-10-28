import Foundation
import Combine

/// Coordinates state replication between the watch app and the iOS plugin via `applicationContext`.
final class StateSync {
    private let store: StateStore
    private let client: WatchConnectClient
    private let basePath: String

    private var cancellables = Set<AnyCancellable>()
    private var pendingAcks: [StateEntry] = []
    private var ackWorkItem: DispatchWorkItem?
    private let ackDelay: TimeInterval = 0.4
    private let peerReplicaId = "phone"

    init(store: StateStore, configuredPath: String = "/data") {
        self.store = store
        self.client = WatchConnectClient.shared
        if configuredPath.hasSuffix("/state") {
            self.basePath = configuredPath
        } else {
            self.basePath = configuredPath + "/state"
        }
    }

    func start() {
        guard cancellables.isEmpty else { return }

        client.activate()
        Logger.debug("StateSync start - activating session")

        client.applicationContextPublisher
            .receive(on: DispatchQueue.global(qos: .userInitiated))
            .sink { [weak self] context in
                Logger.verbose("StateSync received applicationContext keys: \(Array(context.keys))")
                self?.handleApplicationContext(context)
            }
            .store(in: &cancellables)

        client.receivedMessagePublisher
            .receive(on: DispatchQueue.global(qos: .userInitiated))
            .sink { [weak self] message in
                self?.handleMessage(message)
            }
            .store(in: &cancellables)

        let bootstrap = client.currentApplicationContext()
        if !bootstrap.isEmpty {
            Logger.debug("StateSync bootstrap with cached context keys: \(Array(bootstrap.keys))")
            handleApplicationContext(bootstrap)
        }
        // Bi-directional handshake: send our snapshot and request peer's snapshot
        sendSnapshot()
        requestPeerSnapshot()
    }

    func stop() {
        cancellables.forEach { $0.cancel() }
        cancellables.removeAll()
        ackWorkItem?.cancel()
        pendingAcks.removeAll()
    }

    func setPath(_ path: String, value: Any?) {
        let version = store.nextLocalVersion(for: path)
        let codable = value.map { CodableValue.from(any: $0) }
        let entry = StateEntry(path: path, tombstone: value == nil, version: version, value: codable)
        _ = store.applyEntry(entry)
        sendOp(for: entry)
    }

    func removePath(_ path: String) {
        setPath(path, value: nil)
    }

    // MARK: - Outgoing payloads

    private func sendOp(for entry: StateEntry) {
        let opId = UUID().uuidString
        var payload: [String: Any] = [:]
        payload["type"] = entry.tombstone ? "del" : "put"
        payload["path"] = entry.path
        payload["version"] = ["ts": entry.version.ts, "r": entry.version.r]
        payload["opId"] = opId
        payload["ts"] = Int64(Date().timeIntervalSince1970 * 1000)

        if let value = entry.value {
            payload["value"] = value.toAny()
        }

        let key = basePath + "/op/" + opId
    Logger.debug("StateSync sendOp path=\(entry.path) version=\(entry.version.ts):\(entry.version.r)")
    client.updateApplicationContext([key: payload])
    }

    private func scheduleAck(for entry: StateEntry) {
        pendingAcks.append(entry)
        ackWorkItem?.cancel()
        let workItem = DispatchWorkItem { [weak self] in
            guard let self = self else { return }
            let toSend = self.pendingAcks
            self.pendingAcks.removeAll()
            self.sendAck(entries: toSend)
        }
        ackWorkItem = workItem
        DispatchQueue.global(qos: .userInitiated).asyncAfter(deadline: .now() + ackDelay, execute: workItem)
    }

    private func sendAck(entries: [StateEntry]) {
        guard !entries.isEmpty else { return }

        var ackMap: [String: Any] = [:]
        for entry in entries {
            ackMap[entry.path] = ["ts": entry.version.ts, "r": entry.version.r]
        }

        let key = basePath + "/ack/" + UUID().uuidString
    Logger.verbose("StateSync sendAck entries=\(entries.map { $0.path })")
        client.updateApplicationContext([key: ackMap])
    }

    public func sendSnapshot() {
        let snapshotId = UUID().uuidString
        let key = basePath + "/snapshot/" + snapshotId
        var snapshot: [String: Any] = [:]
        for entry in store.getAllEntries() {
            if entry.tombstone { continue }
            var item: [String: Any] = [:]
            if let v = entry.value {
                item["value"] = v.toAny()
            }
            item["version"] = ["ts": entry.version.ts, "r": entry.version.r]
            snapshot[entry.path] = item
        }

        if let data = try? JSONSerialization.data(withJSONObject: snapshot, options: []), let s = String(data: data, encoding: .utf8) {
            Logger.debug("StateSync sending snapshot via applicationContext: \(key)")
            client.updateApplicationContext([key: s])
        } else {
            Logger.error("Failed to serialize snapshot")
        }
    }

    // MARK: - Incoming payloads

    private func handleApplicationContext(_ context: [String: Any]) {
        guard !context.isEmpty else { return }

        for (key, value) in context {
            guard key.hasPrefix(basePath) else { continue }

            if key.contains("/op/") {
                if let dict = value as? [String: Any] {
                    processOp(dict)
                }
            } else if key.contains("/snapshot/") {
                Logger.debug("StateSync processing snapshot key: \(key)")
                processSnapshot(value)
            } else if key.contains("/ack/") {
                Logger.verbose("StateSync processing ack key: \(key)")
                processAck(value)
            } else if key.contains("/request/") {
                if let payload = value as? [String: Any], let type = payload["type"] as? String, type == "requestSnapshot" {
                    handleSnapshotRequest()
                }
            }
        }
    }

    private func handleMessage(_ message: [String: Any]) {
        guard !message.isEmpty else { return }

        if let type = message["type"] as? String {
            switch type {
            case "stateOp":
                if let op = message["op"] as? [String: Any] {
                    Logger.debug("StateSync handling message stateOp")
                    processOp(op)
                } else {
                    Logger.warn("stateOp message missing payload: \(message)")
                }
            case "stateAck":
                if let ack = message["ack"] {
                    Logger.verbose("StateSync handling message ack")
                    processAck(ack)
                } else {
                    Logger.warn("stateAck message missing payload: \(message)")
                }
            case "stateSnapshot":
                if let snapshot = message["snapshot"] {
                    Logger.debug("StateSync handling message snapshot")
                    processSnapshot(snapshot)
                }
            case "requestSnapshot":
                Logger.debug("StateSync handling requestSnapshot message")
                handleSnapshotRequest()
            default:
                Logger.verbose("Unhandled message type: \(type)")
            }
        } else {
            Logger.verbose("Received message without type: \(message)")
        }
    }

    private func processOp(_ payload: [String: Any]) {
        Logger.debug("StateSync processOp received payload: \(payload)")
        guard let type = payload["type"] as? String,
              let path = payload["path"] as? String,
              let versionDict = payload["version"] as? [String: Any],
              let ts = versionDict["ts"] as? Int64,
              let r = versionDict["r"] as? String else {
            Logger.warn("Malformed op payload: \(payload)")
            return
        }

        let version = Version(ts: ts, r: r)
        var codableValue: CodableValue? = nil
        
        // Try to get value - could be native type (from iOS) or JSON string (from watch or legacy)
        if let val = payload["value"] {
            codableValue = CodableValue.from(any: val)
        } else if let valueStr = payload["value"] as? String, let data = valueStr.data(using: .utf8) {
            codableValue = try? JSONDecoder().decode(CodableValue.self, from: data)
        }

        let entry = StateEntry(path: path, tombstone: type == "del", version: version, value: codableValue)
        Logger.debug("StateSync applying entry path=\(path) version=\(version.ts):\(version.r) tombstone=\(entry.tombstone)")
        let changed = store.applyEntry(entry)
        Logger.debug("StateSync entry applied changed=\(changed)")
        store.recordPeerSeen(peerReplicaId: peerReplicaId, path: path, version: version)

        if changed {
            Logger.debug("StateSync applied remote op path=\(path) tombstone=\(entry.tombstone)")
            scheduleAck(for: entry)
        } else {
            Logger.debug("StateSync skipped applying op (not newer) path=\(path)")
        }
    }

    private func processSnapshot(_ value: Any) {
        var snapshotDict: [String: Any]? = nil
        if let str = value as? String, let data = str.data(using: .utf8) {
            snapshotDict = try? JSONSerialization.jsonObject(with: data, options: []) as? [String: Any]
        } else if let dict = value as? [String: Any] {
            snapshotDict = dict
        }

        guard let snapshot = snapshotDict else { return }

        for (path, itemAny) in snapshot {
            guard let item = itemAny as? [String: Any],
                  let versionDict = item["version"] as? [String: Any],
                  let ts = versionDict["ts"] as? Int64,
                  let r = versionDict["r"] as? String else { continue }

            let version = Version(ts: ts, r: r)
            var codableValue: CodableValue? = nil
            
            // Try to get value - could be native type (from iOS) or JSON string (legacy)
            if let val = item["value"] {
                codableValue = CodableValue.from(any: val)
            } else if let valueStr = item["value"] as? String, let data = valueStr.data(using: .utf8) {
                codableValue = try? JSONDecoder().decode(CodableValue.self, from: data)
            }

            let entry = StateEntry(path: path, tombstone: codableValue == nil, version: version, value: codableValue)
            _ = store.applyEntry(entry)
            store.recordPeerSeen(peerReplicaId: peerReplicaId, path: path, version: version)
        }
    }

    private func processAck(_ value: Any) {
        var ackDict: [String: Any]? = nil
        if let str = value as? String, let data = str.data(using: .utf8) {
            ackDict = try? JSONSerialization.jsonObject(with: data, options: []) as? [String: Any]
        } else if let dict = value as? [String: Any] {
            ackDict = dict
        }

        guard let ackMap = ackDict else { return }

        for (path, itemAny) in ackMap {
            guard let versionDict = itemAny as? [String: Any],
                  let ts = versionDict["ts"] as? Int64,
                  let r = versionDict["r"] as? String else { continue }
            store.recordPeerSeen(peerReplicaId: peerReplicaId, path: path, version: Version(ts: ts, r: r))
        }
    }

    private func requestPeerSnapshot() {
        let payload: [String: Any] = [
            "type": "requestSnapshot",
            "fromReplica": "watchos"
        ]
        let key = basePath + "/request/" + UUID().uuidString
        Logger.debug("Requesting peer snapshot via applicationContext")
        client.updateApplicationContext([key: payload])
    }

    public func requestSnapshot() {
        requestPeerSnapshot()
    }

    private func handleSnapshotRequest() {
        Logger.debug("Received snapshot request, sending snapshot")
        sendSnapshot()
    }
}
