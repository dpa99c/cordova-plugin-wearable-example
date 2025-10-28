package uk.co.workingedge.cordova.plugin.wearable.example.data.wearable

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uk.co.workingedge.cordova.plugin.wearable.example.data.models.StateEntry
import uk.co.workingedge.cordova.plugin.wearable.example.data.models.Version

/**
 * Unit tests for timestamp-based LWW StateStore.
 */
@RunWith(AndroidJUnit4::class)
class StateStoreTest {

    private lateinit var context: Context
    private lateinit var store: StateStore

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        // Use unique prefs name for each test
        val prefsName = "test_state_store_${System.currentTimeMillis()}"
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()
        store = StateStore(context)
    }

    @After
    fun cleanup() {
        // Clear test data
        context.getSharedPreferences("wearable_state_store", Context.MODE_PRIVATE).edit().clear().commit()
    }

    // MARK: - Version Comparison Tests

    @Test
    fun versionComparison_higherTimestampWins() {
        val older = Version(ts = 1000L, r = "replica1")
        val newer = Version(ts = 2000L, r = "replica1")

        assertTrue(newer > older)
        assertTrue(older < newer)
    }

    @Test
    fun versionComparison_sameTimestamp_replicaIdTiebreaker() {
        val replicaA = Version(ts = 1000L, r = "a")
        val replicaB = Version(ts = 1000L, r = "b")

        assertTrue(replicaB > replicaA)  // "b" > "a" lexicographically
        assertTrue(replicaA < replicaB)
    }

    @Test
    fun versionComparison_equality() {
        val v1 = Version(ts = 1000L, r = "replica1")
        val v2 = Version(ts = 1000L, r = "replica1")

        assertEquals(v1, v2)
        assertEquals(0, v1.compareTo(v2))
    }

    // MARK: - StateStore Tests

    @Test
    fun stateStore_initializesWithWatchReplicaId() {
        assertEquals("watch", store.getReplicaId())
    }

    @Test
    fun stateStore_nextLocalVersion_usesCurrentTimestamp() {
        val beforeTs = System.currentTimeMillis()
        val version = store.nextLocalVersion("/test/path")
        val afterTs = System.currentTimeMillis()

        assertTrue(version.ts >= beforeTs)
        assertTrue(version.ts <= afterTs)
        assertEquals("watch", version.r)
    }

    @Test
    fun stateStore_applyEntry_newerVersionWins() {
        val path = "/test/value"
        val olderVersion = Version(ts = 1000L, r = "watch")
        val newerVersion = Version(ts = 2000L, r = "watch")

        val oldEntry = StateEntry(path = path, tombstone = false, version = olderVersion, value = "old")
        val newEntry = StateEntry(path = path, tombstone = false, version = newerVersion, value = "new")

        // Apply older first
        val changed1 = store.applyEntry(oldEntry)
        assertTrue(changed1)

        // Apply newer - should win
        val changed2 = store.applyEntry(newEntry)
        assertTrue(changed2)

        val entries = store.getAllEntries()
        val retrieved = entries.find { it.path == path.trimStart('/') }
        assertNotNull(retrieved)
        assertEquals(newerVersion, retrieved?.version)
        assertEquals("new", retrieved?.value)
    }

    @Test
    fun stateStore_applyEntry_olderVersionRejected() {
        val path = "/test/value"
        val olderVersion = Version(ts = 1000L, r = "watch")
        val newerVersion = Version(ts = 2000L, r = "watch")

        val oldEntry = StateEntry(path = path, tombstone = false, version = olderVersion, value = "old")
        val newEntry = StateEntry(path = path, tombstone = false, version = newerVersion, value = "new")

        // Apply newer first
        val changed1 = store.applyEntry(newEntry)
        assertTrue(changed1)

        // Try to apply older - should be rejected
        val changed2 = store.applyEntry(oldEntry)
        assertFalse(changed2)

        val entries = store.getAllEntries()
        val retrieved = entries.find { it.path == path.trimStart('/') }
        assertNotNull(retrieved)
        assertEquals(newerVersion, retrieved?.version)
        assertEquals("new", retrieved?.value)
    }

    @Test
    fun stateStore_applyEntry_sameTimestamp_replicaIdTiebreaker() {
        val path = "/test/value"
        val versionPhone = Version(ts = 1000L, r = "phone")
        val versionWatch = Version(ts = 1000L, r = "watch")

        val phoneEntry = StateEntry(path = path, tombstone = false, version = versionPhone, value = "from-phone")
        val watchEntry = StateEntry(path = path, tombstone = false, version = versionWatch, value = "from-watch")

        // Apply phone entry first
        store.applyEntry(phoneEntry)

        // Apply watch entry - should win because "watch" > "phone"
        val changed = store.applyEntry(watchEntry)
        assertTrue(changed)

        val entries = store.getAllEntries()
        val retrieved = entries.find { it.path == path.trimStart('/') }
        assertEquals("watch", retrieved?.version?.r)
        assertEquals("from-watch", retrieved?.value)
    }

    @Test
    fun stateStore_tombstone_deletesValue() {
        val path = "/test/value"
        val v1 = Version(ts = 1000L, r = "watch")
        val v2 = Version(ts = 2000L, r = "watch")

        // Set value
        val setEntry = StateEntry(path = path, tombstone = false, version = v1, value = "test")
        store.applyEntry(setEntry)

        // Delete (tombstone)
        val delEntry = StateEntry(path = path, tombstone = true, version = v2, value = null)
        store.applyEntry(delEntry)

        val entries = store.getAllEntries()
        val retrieved = entries.find { it.path == path.trimStart('/') }
        assertNotNull(retrieved)
        assertTrue(retrieved?.tombstone == true)
        assertNull(retrieved?.value)
    }

    @Test
    fun stateStore_materialize_excludesTombstones() {
        val v1 = Version(ts = 1000L, r = "watch")
        val v2 = Version(ts = 2000L, r = "watch")

        // Add two values
        store.applyEntry(StateEntry(path = "/alpha", tombstone = false, version = v1, value = true))
        store.applyEntry(StateEntry(path = "/beta", tombstone = false, version = v1, value = false))

        // Delete one
        store.applyEntry(StateEntry(path = "/alpha", tombstone = true, version = v2, value = null))

        val materialized = store.materialize()

        // Only beta should be present
        assertFalse(materialized.has("alpha"))
        assertTrue(materialized.has("beta"))
        assertEquals(false, materialized.getBoolean("beta"))
    }

    @Test
    fun stateStore_getAllEntries_returnsAll() {
        val v = Version(ts = 1000L, r = "watch")

        store.applyEntry(StateEntry(path = "/alpha", tombstone = false, version = v, value = true))
        store.applyEntry(StateEntry(path = "/beta", tombstone = false, version = v, value = false))

        val entries = store.getAllEntries()
        assertEquals(2, entries.size)
        assertTrue(entries.any { it.path == "alpha" })
        assertTrue(entries.any { it.path == "beta" })
    }

    @Test
    fun stateStore_versionSerialization_roundTrip() {
        val original = Version(ts = 1234567890123L, r = "test-replica")
        val json = original.toJson()
        val deserialized = Version.fromJson(json)

        assertEquals(original, deserialized)
        assertEquals(original.ts, deserialized.ts)
        assertEquals(original.r, deserialized.r)
    }

    @Test
    fun stateStore_stateEntrySerialization_roundTrip() {
        val version = Version(ts = 1000L, r = "watch")
        val original = StateEntry(path = "test", tombstone = false, version = version, value = "test-value")
        
        val json = original.toJson()
        val deserialized = StateEntry.fromJson(json)

        assertEquals(original.path, deserialized.path)
        assertEquals(original.tombstone, deserialized.tombstone)
        assertEquals(original.version, deserialized.version)
        assertEquals(original.value, deserialized.value)
    }

    @Test
    fun stateStore_recordPeerSeen_andCheck() {
        val path = "/test/path"
        val version = Version(ts = 1000L, r = "phone")
        
        // Initially peer hasn't seen it
        assertFalse(store.hasPeerSeen("phone", path, version))
        
        // Record that peer has seen it
        store.recordPeerSeen("phone", path, version)
        
        // Now peer has seen it
        assertTrue(store.hasPeerSeen("phone", path, version))
        
        // Peer hasn't seen newer version
        val newerVersion = Version(ts = 2000L, r = "phone")
        assertFalse(store.hasPeerSeen("phone", path, newerVersion))
    }

    @Test
    fun stateStore_gcAcknowledgedTombstones_removesOnlyAcked() {
        val path1 = "/test/path1"
        val path2 = "/test/path2"
        val v1 = Version(ts = 1000L, r = "watch")
        val v2 = Version(ts = 2000L, r = "watch")
        
        // Create two tombstones
        store.applyEntry(StateEntry(path = path1, tombstone = true, version = v1, value = null))
        store.applyEntry(StateEntry(path = path2, tombstone = true, version = v2, value = null))
        
        // Record that peer has seen path1
        store.recordPeerSeen("phone", path1, v1)
        
        // GC tombstones
        store.gcAcknowledgedTombstones("phone")
        
        val entries = store.getAllEntries()
        
        // path1 should be removed, path2 should remain
        assertFalse(entries.any { it.path == path1.trimStart('/') })
        assertTrue(entries.any { it.path == path2.trimStart('/') })
    }
}
