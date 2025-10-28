import Foundation

/// Simple UserDefaults-backed LWW state store for watchOS example app.
public class StateStore {
    private let suite: UserDefaults
    private let entriesKey = "Wearable_State_Entries"
    private let replicaIdKey = "Wearable_ReplicaId"
    private let peerSeenKey = "Wearable_PeerSeen"

    /// Normalize path by removing leading slashes to ensure consistent storage
    private func normalizePath(_ path: String) -> String {
        var normalized = path
        while normalized.hasPrefix("/") {
            normalized.removeFirst()
        }
        return normalized.isEmpty ? path : normalized  // Don't allow empty paths
    }

    public let replicaId: String

    public init(suiteName: String? = nil) {
        if let name = suiteName, let ud = UserDefaults(suiteName: name) {
            suite = ud
        } else {
            suite = UserDefaults.standard
        }
        
        // Check if we're migrating from old UUID-based replica ID
        if let oldReplicaId = suite.string(forKey: replicaIdKey), oldReplicaId != "watch" {
            Logger.info("StateStore migrating from old replicaId=\(oldReplicaId) to watch, clearing state")
            // Clear old state to avoid version conflicts
            suite.removeObject(forKey: entriesKey)
            suite.removeObject(forKey: peerSeenKey)
        }
        
        // Use fixed replica ID for watch (not a UUID)
        replicaId = "watch"
        suite.set(replicaId, forKey: replicaIdKey)
        Logger.debug("StateStore initialized with replicaId=\(replicaId)")
        
        // Clean up duplicate path entries from previous bugs
        cleanupDuplicatePaths()
    }

    // MARK: - Entries persistence
    private func loadEntries() -> [StateEntry] {
        guard let data = suite.data(forKey: entriesKey) else { return [] }
        let decoder = JSONDecoder()
        if let arr = try? decoder.decode([StateEntry].self, from: data) {
            return arr
        }
        return []
    }

    /// Clean up duplicate path entries (e.g., "alpha", "/alpha", "//alpha") by keeping the latest version
    private func cleanupDuplicatePaths() {
        var entries = loadEntries()
        var normalizedMap: [String: StateEntry] = [:]
        var changed = false

        for entry in entries {
            let normalized = normalizePath(entry.path)
            
            if entry.path != normalized {
                Logger.info("StateStore cleaning up duplicate path: \(entry.path) -> \(normalized)")
                changed = true
            }

            if let existing = normalizedMap[normalized] {
                // Keep the entry with the latest version
                if entry.version > existing.version {
                    normalizedMap[normalized] = entry
                }
            } else {
                normalizedMap[normalized] = entry
            }
        }

        if changed {
            let cleanedEntries = Array(normalizedMap.values)
            saveEntries(cleanedEntries)
            Logger.info("StateStore cleaned up \(cleanedEntries.count) unique paths")
        }
    }

    private func saveEntries(_ entries: [StateEntry]) {
        let encoder = JSONEncoder()
        if let data = try? encoder.encode(entries) {
            suite.set(data, forKey: entriesKey)
        }
    }

    // MARK: - Peer seen
    private func loadPeerSeen() -> [String: [String: Version]] {
        guard let data = suite.data(forKey: peerSeenKey) else { return [:] }
        let decoder = JSONDecoder()
        if let map = try? decoder.decode([String: [String: Version]].self, from: data) {
            return map
        }
        return [:]
    }

    private func savePeerSeen(_ map: [String: [String: Version]]) {
        let encoder = JSONEncoder()
        if let data = try? encoder.encode(map) {
            suite.set(data, forKey: peerSeenKey)
        }
    }

    // MARK: - API
    public func getEntry(path: String) -> StateEntry? {
        let normalized = normalizePath(path)
        return loadEntries().first(where: { $0.path == normalized })
    }

    public func getAllEntries() -> [StateEntry] {
        return loadEntries()
    }

    public func nextLocalVersion(for path: String) -> Version {
        let ts = Int64(Date().timeIntervalSince1970 * 1000)  // milliseconds since epoch
        return Version(ts: ts, r: replicaId)
    }

    /// Apply an entry using LWW semantics. Returns true if the store changed.
    @discardableResult
    public func applyEntry(_ entry: StateEntry) -> Bool {
        let normalizedPath = normalizePath(entry.path)
        var entries = loadEntries()
        if let idx = entries.firstIndex(where: { $0.path == normalizedPath }) {
            let existing = entries[idx]
            Logger.debug("StateStore applyEntry path=\(entry.path) existing=\(existing.version.ts):\(existing.version.r) new=\(entry.version.ts):\(entry.version.r)")
            // LWW compare versions
            if existing.version < entry.version {
                Logger.debug("StateStore new version wins, updating entry")
                entries[idx] = entry
                saveEntries(entries)
                notifyChange(entry: entry)
                return true
            }
            Logger.debug("StateStore existing version wins or equal, no update")
            return false
        } else {
            Logger.debug("StateStore applyEntry path=\(entry.path) is new, adding entry")
            entries.append(entry)
            saveEntries(entries)
            notifyChange(entry: entry)
            return true
        }
    }

    /// Materialize non-tombstone entries into a nested dictionary using simple JSON pointer parsing for dot-separated keys.
    public func materialize() -> [String: Any] {
        var root: [String: Any] = [:]
        let entries = loadEntries()
        for e in entries where !e.tombstone {
            if let v = e.value?.toAny() {
                // support JSON-pointer-like slash paths and dot paths
                let parts = e.path.split(separator: "/").map { String($0) }
                applyValue(&root, parts: parts, value: v)
            }
        }
        return root
    }

    private func applyValue(_ dict: inout [String: Any], parts: [String], value: Any) {
        guard parts.count > 0 else { return }
        if parts.count == 1 {
            dict[parts[0]] = value
            return
        }
        let head = parts[0]
        let rest = Array(parts.dropFirst())
        var child = dict[head] as? [String: Any] ?? [:]
        applyValue(&child, parts: rest, value: value)
        dict[head] = child
    }

    public func recordPeerSeen(peerReplicaId: String, path: String, version: Version) {
        var map = loadPeerSeen()
        var peerMap = map[peerReplicaId] ?? [:]
        peerMap[path] = version
        map[peerReplicaId] = peerMap
        savePeerSeen(map)
    }

    public func hasPeerSeen(peerReplicaId: String, path: String, version: Version) -> Bool {
        let map = loadPeerSeen()
        guard let peerMap = map[peerReplicaId], let seen = peerMap[path] else { return false }
        return !(seen < version)
    }

    // Simple GC: remove tombstones acknowledged by all peers (not implemented fully here)
    public func gcAcknowledgedTombstones() {
        // No-op for initial implementation
    }

    // Notification
    private func notifyChange(entry: StateEntry) {
        let normalizedPath = normalizePath(entry.path)
        var info: [String: Any] = ["path": normalizedPath, "tombstone": entry.tombstone]
        if let v = entry.value?.toAny() { info["value"] = v }
        Logger.debug("StateStore posting WearableStateChanged notification for path=\(normalizedPath) value=\(info["value"] ?? "nil")")
        NotificationCenter.default.post(name: Notification.Name("WearableStateChanged"), object: nil, userInfo: info)
    }
}
