//
//  StateStoreTests.swift
//  Wearable Plugin watchOS example Watch AppTests
//
//  Tests for timestamp-based LWW StateStore
//

import Testing
@testable import Wearable_Plugin_watchOS_example_Watch_App

struct StateStoreTests {
    
    // MARK: - Version Comparison Tests
    
    @Test func versionComparison_higherTimestampWins() async throws {
        let older = Version(ts: 1000, r: "replica1")
        let newer = Version(ts: 2000, r: "replica1")
        
        #expect(newer > older)
        #expect(older < newer)
    }
    
    @Test func versionComparison_sameTimestamp_replicaIdTiebreaker() async throws {
        let replicaA = Version(ts: 1000, r: "a")
        let replicaB = Version(ts: 1000, r: "b")
        
        #expect(replicaB > replicaA)  // "b" > "a" lexicographically
        #expect(replicaA < replicaB)
    }
    
    @Test func versionComparison_equality() async throws {
        let v1 = Version(ts: 1000, r: "replica1")
        let v2 = Version(ts: 1000, r: "replica1")
        
        #expect(v1 == v2)
        #expect(!(v1 < v2))
        #expect(!(v1 > v2))
    }
    
    // MARK: - StateStore Tests
    
    @Test func stateStore_initializesWithWatchReplicaId() async throws {
        let store = StateStore(suiteName: "test.watchos.state.\(UUID().uuidString)")
        
        #expect(store.replicaId == "watch")
    }
    
    @Test func stateStore_nextLocalVersion_usesCurrentTimestamp() async throws {
        let store = StateStore(suiteName: "test.watchos.state.\(UUID().uuidString)")
        
        let beforeTs = Int64(Date().timeIntervalSince1970 * 1000)
        let version = store.nextLocalVersion(for: "/test/path")
        let afterTs = Int64(Date().timeIntervalSince1970 * 1000)
        
        #expect(version.ts >= beforeTs)
        #expect(version.ts <= afterTs)
        #expect(version.r == "watch")
    }
    
    @Test func stateStore_applyEntry_newerVersionWins() async throws {
        let store = StateStore(suiteName: "test.watchos.state.\(UUID().uuidString)")
        
        let path = "/test/value"
        let olderVersion = Version(ts: 1000, r: "watch")
        let newerVersion = Version(ts: 2000, r: "watch")
        
        let oldEntry = StateEntry(path: path, tombstone: false, version: olderVersion, value: .string("old"))
        let newEntry = StateEntry(path: path, tombstone: false, version: newerVersion, value: .string("new"))
        
        // Apply older first
        let changed1 = store.applyEntry(oldEntry)
        #expect(changed1 == true)
        
        // Apply newer - should win
        let changed2 = store.applyEntry(newEntry)
        #expect(changed2 == true)
        
        let retrieved = store.getEntry(path: path)
        #expect(retrieved?.version == newerVersion)
        #expect(retrieved?.value?.toAny() as? String == "new")
    }
    
    @Test func stateStore_applyEntry_olderVersionRejected() async throws {
        let store = StateStore(suiteName: "test.watchos.state.\(UUID().uuidString)")
        
        let path = "/test/value"
        let olderVersion = Version(ts: 1000, r: "watch")
        let newerVersion = Version(ts: 2000, r: "watch")
        
        let oldEntry = StateEntry(path: path, tombstone: false, version: olderVersion, value: .string("old"))
        let newEntry = StateEntry(path: path, tombstone: false, version: newerVersion, value: .string("new"))
        
        // Apply newer first
        let changed1 = store.applyEntry(newEntry)
        #expect(changed1 == true)
        
        // Try to apply older - should be rejected
        let changed2 = store.applyEntry(oldEntry)
        #expect(changed2 == false)
        
        let retrieved = store.getEntry(path: path)
        #expect(retrieved?.version == newerVersion)
        #expect(retrieved?.value?.toAny() as? String == "new")
    }
    
    @Test func stateStore_applyEntry_sameTimestamp_replicaIdTiebreaker() async throws {
        let store = StateStore(suiteName: "test.watchos.state.\(UUID().uuidString)")
        
        let path = "/test/value"
        let versionPhone = Version(ts: 1000, r: "phone")  // "phone" > "watch" lexicographically? No, "phone" < "watch"
        let versionWatch = Version(ts: 1000, r: "watch")
        
        let phoneEntry = StateEntry(path: path, tombstone: false, version: versionPhone, value: .string("from-phone"))
        let watchEntry = StateEntry(path: path, tombstone: false, version: versionWatch, value: .string("from-watch"))
        
        // Apply phone entry first
        _ = store.applyEntry(phoneEntry)
        
        // Apply watch entry - should win because "watch" > "phone"
        let changed = store.applyEntry(watchEntry)
        #expect(changed == true)
        
        let retrieved = store.getEntry(path: path)
        #expect(retrieved?.version.r == "watch")
    }
    
    @Test func stateStore_tombstone_deletesValue() async throws {
        let store = StateStore(suiteName: "test.watchos.state.\(UUID().uuidString)")
        
        let path = "/test/value"
        let v1 = Version(ts: 1000, r: "watch")
        let v2 = Version(ts: 2000, r: "watch")
        
        // Set value
        let setEntry = StateEntry(path: path, tombstone: false, version: v1, value: .string("test"))
        _ = store.applyEntry(setEntry)
        
        // Delete (tombstone)
        let delEntry = StateEntry(path: path, tombstone: true, version: v2, value: nil)
        _ = store.applyEntry(delEntry)
        
        let retrieved = store.getEntry(path: path)
        #expect(retrieved?.tombstone == true)
        #expect(retrieved?.value == nil)
    }
    
    @Test func stateStore_materialize_excludesTombstones() async throws {
        let store = StateStore(suiteName: "test.watchos.state.\(UUID().uuidString)")
        
        let v1 = Version(ts: 1000, r: "watch")
        let v2 = Version(ts: 2000, r: "watch")
        
        // Add two values
        _ = store.applyEntry(StateEntry(path: "/alpha", tombstone: false, version: v1, value: .bool(true)))
        _ = store.applyEntry(StateEntry(path: "/beta", tombstone: false, version: v1, value: .bool(false)))
        
        // Delete one
        _ = store.applyEntry(StateEntry(path: "/alpha", tombstone: true, version: v2, value: nil))
        
        let materialized = store.materialize()
        
        // Only beta should be present
        #expect(materialized["alpha"] == nil)
        #expect(materialized["beta"] as? Bool == false)
    }
    
    @Test func stateStore_getAllEntries_returnsAll() async throws {
        let store = StateStore(suiteName: "test.watchos.state.\(UUID().uuidString)")
        
        let v = Version(ts: 1000, r: "watch")
        
        _ = store.applyEntry(StateEntry(path: "/alpha", tombstone: false, version: v, value: .bool(true)))
        _ = store.applyEntry(StateEntry(path: "/beta", tombstone: false, version: v, value: .bool(false)))
        
        let entries = store.getAllEntries()
        #expect(entries.count == 2)
        #expect(entries.contains(where: { $0.path == "/alpha" || $0.path == "alpha" }))
        #expect(entries.contains(where: { $0.path == "/beta" || $0.path == "beta" }))
    }
    
    @Test func stateStore_persistsAcrossSessions() async throws {
        let suiteName = "test.watchos.state.\(UUID().uuidString)"
        
        // Session 1: Create and add entry
        do {
            let store1 = StateStore(suiteName: suiteName)
            let v = Version(ts: 1000, r: "watch")
            let entry = StateEntry(path: "/persistent", tombstone: false, version: v, value: .string("persisted"))
            _ = store1.applyEntry(entry)
        }
        
        // Session 2: Load and verify
        do {
            let store2 = StateStore(suiteName: suiteName)
            let retrieved = store2.getEntry(path: "/persistent") ?? store2.getEntry(path: "persistent")
            #expect(retrieved?.value?.toAny() as? String == "persisted")
        }
    }
}
