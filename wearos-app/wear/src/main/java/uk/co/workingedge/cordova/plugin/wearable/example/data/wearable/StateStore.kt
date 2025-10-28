package uk.co.workingedge.cordova.plugin.wearable.example.data.wearable

import uk.co.workingedge.cordova.plugin.wearable.example.data.wearable.StateSyncSpec
import uk.co.workingedge.cordova.plugin.wearable.example.data.models.StateEntry
import uk.co.workingedge.cordova.plugin.wearable.example.data.models.Version
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max

class StateStore(private val context: Context) {
    private val TAG = "WearStateStore"
    private val prefs: SharedPreferences = context.getSharedPreferences("wearable_state_store", Context.MODE_PRIVATE)

    // Emit an event whenever the store changes so callers can observe materialized state
    private val _changes = MutableSharedFlow<Unit>(replay = 1)
    val changes: SharedFlow<Unit> = _changes

    private val KEY_REPLICA_ID = "replicaId"
    private val KEY_EPOCH = "epoch"
    private val KEY_ENTRIES = "entries"
    private val KEY_PEER_SEEN = "peer_seen"

    @Synchronized
    fun getReplicaId(): String {
        val oldId = prefs.getString(KEY_REPLICA_ID, null)
        // Check if we're migrating from old UUID-based replica ID
        if (oldId != null && oldId != "watch") {
            android.util.Log.i(TAG, "StateStore migrating from old replicaId=$oldId to watch, clearing state")
            // Clear old state to avoid version conflicts
            prefs.edit()
                .remove(KEY_ENTRIES)
                .remove(KEY_PEER_SEEN)
                .putString(KEY_REPLICA_ID, "watch")
                .apply()
            return "watch"
        }
        // Use fixed replica ID for watch (not a UUID)
        if (oldId == null) {
            prefs.edit().putString(KEY_REPLICA_ID, "watch").apply()
        }
        return "watch"
    }

    @Synchronized
    fun getEpoch(): Int = prefs.getInt(KEY_EPOCH, 1)

    @Synchronized
    private fun loadEntries(): MutableMap<String, StateEntry> {
        val map = mutableMapOf<String, StateEntry>()
        val json = prefs.getString(KEY_ENTRIES, null) ?: return map
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val entry = StateEntry.fromJson(obj)
                map[entry.path] = entry
            }
        } catch (e: Exception) {
            // ignore
        }
        return map
    }

    @Synchronized
    private fun saveEntries(map: Map<String, StateEntry>) {
        val arr = JSONArray()
        map.values.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    @Synchronized
    fun nextLocalVersion(path: String): Version {
        val ts = System.currentTimeMillis()  // milliseconds since epoch
        return Version(ts, getReplicaId())
    }

    @Synchronized
    fun getAllEntries(): List<StateEntry> = loadEntries().values.toList()

    @Synchronized
    fun applyEntry(newEntry: StateEntry): Boolean {
        val entries = loadEntries()
        val normalized = if (newEntry.path.startsWith("/")) newEntry.path.substring(1) else newEntry.path
        val altWithSlash = "/$normalized"
        val existing = entries[normalized] ?: entries[altWithSlash]
        val shouldApply = existing == null || newEntry.version > existing.version
        if (shouldApply) {
            entries.remove(altWithSlash)
            entries[normalized] = newEntry.copy(path = normalized)
            saveEntries(entries)
            try { _changes.tryEmit(Unit) } catch (_: Exception) {}
            return true
        }
        return false
    }

    @Synchronized
    fun materialize(): JSONObject {
        val root = JSONObject()
        val entries = getAllEntries().sortedBy { it.path.length }
        for (e in entries) {
            if (!e.tombstone) {
                try { uk.co.workingedge.cordova.plugin.wearable.example.data.util.JsonPointer.apply(root, e.path, e.value) } catch (_: Exception) {}
            }
        }
        return root
    }

    @Synchronized
    fun recordPeerSeen(peerReplicaId: String, path: String, version: Version) {
        val all = JSONObject(prefs.getString(KEY_PEER_SEEN, "{}") ?: "{}")
        val peer = if (all.has(peerReplicaId)) all.getJSONObject(peerReplicaId) else JSONObject()
        val normalized = if (path.startsWith("/")) path.substring(1) else path
        peer.put(normalized, version.toJson())
        all.put(peerReplicaId, peer)
        prefs.edit().putString(KEY_PEER_SEEN, all.toString()).apply()
    }

    @Synchronized
    fun hasPeerSeen(peerReplicaId: String, path: String, version: Version): Boolean {
        val all = JSONObject(prefs.getString(KEY_PEER_SEEN, "{}") ?: "{}")
        if (!all.has(peerReplicaId)) return false
        val peer = all.getJSONObject(peerReplicaId)
        val normalized = if (path.startsWith("/")) path.substring(1) else path
        val verObj = peer.optJSONObject(normalized) ?: peer.optJSONObject(path) ?: return false
        val seen = Version.fromJson(verObj)
        return seen >= version
    }

    @Synchronized
    fun gcAcknowledgedTombstones(peerReplicaId: String) {
        val entries = loadEntries()
        val toRemove = mutableListOf<String>()
        for ((path, entry) in entries) {
            if (entry.tombstone && hasPeerSeen(peerReplicaId, path, entry.version)) toRemove.add(path)
        }
        if (toRemove.isNotEmpty()) {
            // Log removed paths for observability during debugging
            android.util.Log.i(TAG, "gcAcknowledgedTombstones - removing tombstones for peer $peerReplicaId: $toRemove")
            toRemove.forEach { entries.remove(it) }
            saveEntries(entries)
        }
    }
}
