package uk.co.workingedge.cordova.plugin.wearable.example.data.wearable

import uk.co.workingedge.cordova.plugin.wearable.example.data.models.StateEntry
import uk.co.workingedge.cordova.plugin.wearable.example.data.models.StateOp
import uk.co.workingedge.cordova.plugin.wearable.example.data.models.Version
import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.PutDataRequest
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import android.os.Handler
import android.os.Looper
import android.net.Uri

class StateSync(private val context: Context, private val store: StateStore) : DataClient.OnDataChangedListener {
    private val TAG = "WearStateSync"

    private val pendingAcks: MutableMap<String, Version> = mutableMapOf()
    private val ackFlushDelayMs: Long = 300
    private val handler = Handler(Looper.getMainLooper())
    private var ackFlushRunnable: Runnable? = null

    private fun basePath(): String = "/data" + StateSyncSpec.STATE_SEGMENT

    fun start() {
        try { com.google.android.gms.wearable.Wearable.getDataClient(context).addListener(this) } catch (e: Exception) { Log.w(TAG, "Failed to add DataClient listener", e) }
        bootstrapExistingDataItems()
        // Bi-directional handshake: publish our snapshot and request peer's snapshot
        try { sendSnapshot() } catch (e: Exception) { Log.w(TAG, "Failed to send initial snapshot", e) }
        try { requestPeerSnapshot() } catch (e: Exception) { Log.w(TAG, "Failed to request peer snapshot", e) }
    }

    fun stop() {
        try { com.google.android.gms.wearable.Wearable.getDataClient(context).removeListener(this) } catch (e: Exception) { Log.w(TAG, "Failed to remove DataClient listener", e) }
    }

    fun setPath(path: String, value: Any?) {
        // Normalize path: remove leading slash to match fromJson normalization
        val normalizedPath = if (path.startsWith("/")) path.substring(1) else path
        val v = store.nextLocalVersion(normalizedPath)
        val entry = StateEntry(normalizedPath, false, v, value)
        val changed = store.applyEntry(entry)
        if (changed) {
            sendOp(StateOp(StateSyncSpec.OpType.PUT, path, v, value, UUID.randomUUID().toString(), System.currentTimeMillis()))
        }
    }

    fun removePath(path: String) {
        // Normalize path: remove leading slash to match fromJson normalization
        val normalizedPath = if (path.startsWith("/")) path.substring(1) else path
        val v = store.nextLocalVersion(normalizedPath)
        val entry = StateEntry(normalizedPath, true, v, null)
        val changed = store.applyEntry(entry)
        if (changed) sendOp(StateOp(StateSyncSpec.OpType.DEL, path, v, null, UUID.randomUUID().toString(), System.currentTimeMillis()))
    }

    fun getMaterialized(): JSONObject = store.materialize()

    fun sendSnapshot() {
        try {
            val entries = JSONArray()
            store.getAllEntries().forEach { entries.put(it.toJson()) }
            val obj = JSONObject()
            obj.put(StateSyncSpec.JsonKeys.FROM_REPLICA, store.getReplicaId())
            obj.put(StateSyncSpec.JsonKeys.EPOCH, store.getEpoch())
            obj.put(StateSyncSpec.JsonKeys.ENTRIES, entries)
            val path = basePath() + StateSyncSpec.SNAPSHOT_SEGMENT
            putDataItem(path, obj)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to send snapshot", e)
        }
    }

    private fun sendOp(op: StateOp) {
        val path = basePath() + StateSyncSpec.OP_SEGMENT + "/" + op.opId
        putDataItem(path, op.toJson())
    }

    private fun putDataItem(path: String, obj: JSONObject) {
        try {
            val req = PutDataMapRequest.create(path)
            req.dataMap.putString(StateSyncSpec.JsonKeys.JSON, obj.toString())
            val request = req.asPutDataRequest().setUrgent()
            com.google.android.gms.wearable.Wearable.getDataClient(context).putDataItem(request)
            Log.v(TAG, "putDataItem: $path -> $obj")
        } catch (e: Exception) {
            Log.w(TAG, "putDataItem failed", e)
        }
    }

    override fun onDataChanged(events: DataEventBuffer) {
        try {
            for (event in events) {
                if (event.type != DataEvent.TYPE_CHANGED) continue
                val item = event.dataItem
                val path = item.uri.path ?: continue
                if (!path.startsWith(basePath())) continue
                val dataMap = DataMapItem.fromDataItem(item).dataMap
                handleDataItem(path, dataMap)
            }
        } catch (e: Exception) {
            Log.w(TAG, "onDataChanged error", e)
        }
    }

    private fun handleDataItem(path: String, dataMap: DataMap) {
        try {
            val jsonStr = dataMap.getString(StateSyncSpec.JsonKeys.JSON) ?: return
            val payload = JSONObject(jsonStr)
            when {
                path.contains(StateSyncSpec.OP_SEGMENT) -> {
                    val op = StateOp.fromJson(payload)
                    val normPath = if (op.path.startsWith("/")) op.path.substring(1) else op.path
                    val entry = if (op.type == StateSyncSpec.OpType.PUT) StateEntry(normPath, false, op.version, op.value) else StateEntry(normPath, true, op.version, null)
                    val changed = store.applyEntry(entry)
                    if (changed) {
                        // state applied locally
                    }
                    enqueueAck(entry)
                    Log.v(TAG, "Received op: $op, applied: $changed, entry: $entry")
                }
                path.endsWith(StateSyncSpec.SNAPSHOT_SEGMENT) -> {
                    val entries = payload.getJSONArray(StateSyncSpec.JsonKeys.ENTRIES)
                    for (i in 0 until entries.length()) {
                        val entry = StateEntry.fromJson(entries.getJSONObject(i))
                        val changed = store.applyEntry(entry)
                        if (changed) {
                            // state applied locally
                        }
                        enqueueAck(entry)
                        Log.v(TAG, "Received snapshot entry: $entry, applied: $changed, entry: $entry")
                    }
                }
                path.endsWith(StateSyncSpec.ACK_SEGMENT) -> {
                    val fromReplica = payload.optString(StateSyncSpec.JsonKeys.FROM_REPLICA, "")
                    val seen = payload.optJSONArray(StateSyncSpec.JsonKeys.SEEN) ?: JSONArray()
                    for (i in 0 until seen.length()) {
                        val obj = seen.getJSONObject(i)
                        val p = obj.getString(StateSyncSpec.JsonKeys.PATH)
                        val v = Version.fromJson(obj.getJSONObject(StateSyncSpec.JsonKeys.VERSION))
                        if (fromReplica.isNotEmpty()) store.recordPeerSeen(fromReplica, p, v)
                        Log.v(TAG, "Received ack from $fromReplica: $p @ $v")
                    }
                    if (fromReplica.isNotEmpty()) store.gcAcknowledgedTombstones(fromReplica)
                }
                path.contains("/request/") -> {
                    val type = payload.optString(StateSyncSpec.JsonKeys.TYPE, "")
                    if (type == StateSyncSpec.JsonKeys.REQUEST_SNAPSHOT) {
                        handleSnapshotRequest()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "handleDataItem error", e)
        }
    }

    private fun bootstrapExistingDataItems() {
        try {
            val client = com.google.android.gms.wearable.Wearable.getDataClient(context)
            val uri = Uri.Builder()
                .scheme(PutDataRequest.WEAR_URI_SCHEME)
                .authority("*")
                .path(basePath())
                .build()
            client.getDataItems(uri, DataClient.FILTER_PREFIX)
                .addOnSuccessListener { buffer ->
                    try {
                        for (item in buffer) {
                            val path = item.uri.path ?: continue
                            val dataMap = DataMapItem.fromDataItem(item).dataMap
                            handleDataItem(path, dataMap)
                        }
                    } finally {
                        buffer.release()
                    }
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Failed to bootstrap existing data items", e)
                }
        } catch (e: Exception) {
            Log.w(TAG, "bootstrapExistingDataItems error", e)
        }
    }

    private fun enqueueAck(entry: StateEntry) {
        try {
            synchronized(pendingAcks) {
                val key = if (entry.path.startsWith("/")) entry.path else "/${entry.path.trimStart('/') }"
                val existing = pendingAcks[key]
                if (existing == null || entry.version > existing) {
                    pendingAcks[key] = entry.version
                }
                ackFlushRunnable?.let { handler.removeCallbacks(it) }
                ackFlushRunnable = Runnable { flushAcks() }
                handler.postDelayed(ackFlushRunnable!!, ackFlushDelayMs)
            }
        } catch (e: Exception) {
            Log.w(TAG, "enqueueAck error", e)
        }
    }

    private fun flushAcks() {
        try {
            val toSend = mutableListOf<Pair<String, Version>>()
            synchronized(pendingAcks) {
                for ((p, v) in pendingAcks) toSend.add(Pair(p, v))
                pendingAcks.clear()
                ackFlushRunnable = null
            }
            if (toSend.isEmpty()) return
            val arr = JSONArray()
            for ((p, v) in toSend) {
                val obj = JSONObject()
                obj.put(StateSyncSpec.JsonKeys.PATH, p)
                obj.put(StateSyncSpec.JsonKeys.VERSION, v.toJson())
                arr.put(obj)
            }
            val payload = JSONObject()
            payload.put(StateSyncSpec.JsonKeys.FROM_REPLICA, store.getReplicaId())
            payload.put(StateSyncSpec.JsonKeys.SEEN, arr)
            val path = basePath() + StateSyncSpec.ACK_SEGMENT
            putDataItem(path, payload)
            Log.v(TAG, "Sent ack for ${toSend.size} entries")
        } catch (e: Exception) {
            Log.w(TAG, "flushAcks error", e)
        }
    }

    private fun requestPeerSnapshot() {
        try {
            val payload = JSONObject()
            payload.put(StateSyncSpec.JsonKeys.TYPE, StateSyncSpec.JsonKeys.REQUEST_SNAPSHOT)
            payload.put(StateSyncSpec.JsonKeys.FROM_REPLICA, store.getReplicaId())
            val path = basePath() + "/request/" + UUID.randomUUID().toString()
            putDataItem(path, payload)
            Log.d(TAG, "Requested peer snapshot")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to request peer snapshot", e)
        }
    }

    fun requestSnapshot() {
        requestPeerSnapshot()
    }

    private fun handleSnapshotRequest() {
        try {
            Log.d(TAG, "Received snapshot request, sending snapshot")
            sendSnapshot()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to handle snapshot request", e)
        }
    }
}
