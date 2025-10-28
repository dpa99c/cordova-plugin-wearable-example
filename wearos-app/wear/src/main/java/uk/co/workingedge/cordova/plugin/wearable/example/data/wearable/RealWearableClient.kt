package uk.co.workingedge.cordova.plugin.wearable.example.data.wearable

import android.content.Context
import uk.co.workingedge.cordova.plugin.wearable.example.data.models.Version
import uk.co.workingedge.cordova.plugin.wearable.example.data.models.StateEntry
import uk.co.workingedge.cordova.plugin.wearable.example.data.wearable.StateStore
import uk.co.workingedge.cordova.plugin.wearable.example.data.wearable.StateSync
import uk.co.workingedge.cordova.plugin.wearable.example.data.util.JsonPointer
import android.util.Log
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.Json
import org.json.JSONObject
import com.google.android.gms.wearable.Node
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CompletableDeferred
import org.json.JSONTokener

/**
 * RealWearableClient implements a small send/receive surface for the wear demo.
 * - It listens for incoming MessageEvents and DataItems and exposes a simple "last message" StateFlow.
 * - It can send a text message to all connected nodes (phone) using MessageClient.
 */
class RealWearableClient(private val context: Context) : WearableClient,
    MessageClient.OnMessageReceivedListener, DataClient.OnDataChangedListener {

    /**********************
     * Public properties
     ***********************/
    companion object {
        // Path for sending messages to the phone - must match the path used in the mobile app
        const val path = "/data"
        
        // Key for message items - must match the key used in the mobile app
        const val messageKey = "message"

        // Type key for message items - must match the key used in the mobile app
        const val typeKey = "type"
    }


    /**********************
     * Internal properties
     ***********************/

    private val TAG = "RealWearableClient"

    // Capability name must match the one used in the mobile app to find this watch
    private val capability: String = "cordova_wearable_wearos"



   

    // Message keys and values
    private val KEY_HEARTBEAT = "heartbeat"
    private val VALUE_HEARTBEAT_WATCH = "watch"
    private val VALUE_HEARTBEAT_PHONE = "phone"

    // last free-form text message received from phone (e.g. JSON { "message": "..." })
    private val _lastMessage = MutableStateFlow("")
    // Expose incoming messages as an event stream so UI can react to each message
    private val _receivedMessages = MutableSharedFlow<String>(replay = 0)
    val receivedMessages: SharedFlow<String> = _receivedMessages.asSharedFlow()

    // State sync store + sync for the wear app
    private var stateStore: StateStore? = null
    private var stateSync: StateSync? = null
    // Materialized view of the local state store exposed as a StateFlow for observers
    private var _materializedState: MutableStateFlow<org.json.JSONObject>? = null

    // Deferred used to await a heartbeat from the phone when we poll it.
    // Only one pending heartbeat at a time is supported.
    @Volatile
    private var pendingPhoneHeartbeatDeferred: CompletableDeferred<Boolean>? = null

    override fun lastMessageStream(): StateFlow<String> = _lastMessage

    private val json = Json { ignoreUnknownKeys = true }

    // Use a dedicated scope for IO work so we don't block the main thread when awaiting Play
    // Services Tasks. This scope is cancelled in stop() to avoid leaks.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun start() {
        Wearable.getMessageClient(context).addListener(this)
        Wearable.getDataClient(context).addListener(this)
        Log.i(TAG, "RealWearableClient started; capability=$capability path=$path")

        // Initialize state store and sync for the demo
        try {
            val store = StateStore(context)
            stateStore = store
            val sync = StateSync(context, store)
            stateSync = sync
            sync.start()
            // Initialize materialized state flow and start observing store change events
            try {
                _materializedState = MutableStateFlow(store.materialize())
                scope.launch {
                    // Update the materialized state whenever the store signals a change
                    store.changes.collect {
                        try {
                            _materializedState?.value = store.materialize()
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to update materialized state", e)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to initialise materialized state flow", e)
            }
            Log.i(TAG, "Wear state sync started")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start wear state sync", e)
        }

        // Advertise this watch's capability so the phone can discover it via CapabilityClient
        try {
            Wearable.getCapabilityClient(context)
                .addLocalCapability(capability)
                .addOnSuccessListener {
                    Log.i(TAG, "Added local capability on watch: $capability")
                }
                .addOnFailureListener { ex ->
                    try {
                        // If the failure is a Play Services ApiException with DUPLICATE_CAPABILITY,
                        // treat it as informational (another instance already added it).
                        if (ex is com.google.android.gms.common.api.ApiException && ex.statusCode == 4006) {
                            Log.i(TAG, "addLocalCapability returned DUPLICATE_CAPABILITY for $capability — ignoring")
                        } else {
                            Log.w(TAG, "Failed to add local capability on watch: ${ex.message}")
                        }
                    } catch (e2: Exception) {
                        Log.w(TAG, "Failed to evaluate addLocalCapability failure", e2)
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "Exception while adding local capability on watch", e)
        }

        // Extra diagnostics: log currently connected nodes and capability info so we can correlate
        try {
            Wearable.getNodeClient(context).connectedNodes
                .addOnSuccessListener { nodes ->
                    Log.i(TAG, "Connected nodes at startup: ${nodes.map { it.id + ':' + it.displayName }}")
                }
                .addOnFailureListener { ex ->
                    Log.w(TAG, "Failed to query connected nodes at startup: ${ex.message}")
                }
        } catch (e: Exception) {
            Log.w(TAG, "Exception while querying connected nodes", e)
        }

        try {
            Wearable.getCapabilityClient(context)
                .getCapability(capability, CapabilityClient.FILTER_ALL)
                .addOnSuccessListener { capInfo ->
                    val nodes = capInfo.nodes.orEmpty()
                    Log.i(TAG, "Startup capability check - nodes: ${nodes.map { it.id + ':' + it.displayName }}")
                }
                .addOnFailureListener { ex ->
                    Log.w(TAG, "Failed to query capability at startup: ${ex.message}")
                }
        } catch (e: Exception) {
            Log.w(TAG, "Exception while checking capability at startup", e)
        }
    }

    override fun onMessageReceived(event: MessageEvent) {
    val path = event.path
    val payload = try { String(event.data, Charsets.UTF_8) } catch (_: Exception) { return }
        Log.v(TAG, "onMessageReceived: path=$path payload=$payload")
        try {
            // Only handle messages if they arrive on the configured PATH "/data".
            // This aligns with the Cordova example which configures PATH = "/data".
            if (path == RealWearableClient.path) {
                // Generic handler: try parse JSON and extract "message" key, otherwise treat payload as text
                try {
                    val parsed = JSONTokener(payload).nextValue()
                    if (parsed is JSONObject) {
                        val obj = parsed
                        Log.v(TAG, "Parsed JSON object: $obj")
                        // If this is a heartbeat message from the phone, handle it
                        try {
                            if (obj.has(KEY_HEARTBEAT) && obj.optString(KEY_HEARTBEAT) == VALUE_HEARTBEAT_PHONE) {
                                Log.v(TAG, "Received heartbeat message from phone")
                                pendingPhoneHeartbeatDeferred?.let {
                                    if (!it.isCompleted) it.complete(true)
                                }
                                // handled heartbeat message; don't treat as regular message
                                return
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to parse heartbeat message", e)
                        }

                        if (obj.has(messageKey)) {
                            val msg = obj.optString(messageKey, "")
                            _lastMessage.value = msg
                            try { scope.launch { _receivedMessages.emit(msg) } } catch (_: Exception) {}
                            return
                        }
                    } else {
                        // not a JSON object
                        _lastMessage.value = payload
                        try { scope.launch { _receivedMessages.emit(payload) } } catch (_: Exception) {}
                        return
                    }
                } catch (e: Exception) {
                    // not JSON, fallthrough
                }
                _lastMessage.value = payload
                try { scope.launch { _receivedMessages.emit(payload) } } catch (_: Exception) {}
            }else{
                Log.w(TAG, "Ignoring message on unexpected path: $path")
            }
        } catch (e: Exception) {
            Log.e(TAG, "onMessageReceived parse error", e)
        }
    }

    override fun onDataChanged(p0: DataEventBuffer) {
        for (event in p0) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                val item: DataItem = event.dataItem
                val path = item.uri.path ?: continue
                Log.v(TAG, "DataItem changed: $path")
                val dataMap = DataMapItem.fromDataItem(item).dataMap
                val jsonString = if (dataMap.containsKey(messageKey)) dataMap.getString(messageKey) else null
                if (jsonString != null) {
                    // Only accept payloads on configured PATH
                    if (path != RealWearableClient.path) {
                        Log.w(TAG, "Ignoring data item on unexpected path: $path")
                        continue
                    }
                    try {
                        val obj = JSONObject(jsonString)
                        if (obj.has(messageKey)) {
                            val msg = obj.optString(messageKey, "")
                            _lastMessage.value = msg
                            try { scope.launch { _receivedMessages.emit(msg) } } catch (_: Exception) {}
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "onDataChanged parse error", e)
                    }
                }
            }
        }
    }

    /**
     * Send a simple text message to all connected nodes (phone).
     * The path used here is the configured path to match the example app.
     *
     * Note: Play Services Tasks.await is a blocking call and throws if invoked on the
     * main thread. We launch this work on a dedicated IO coroutine scope to avoid
     * IllegalStateException: "Must not be called on the main application thread".
     */
    override fun sendMessageToPhone(message: String) {
        // Launch the send flow on the IO dispatcher. The actual Task waits are implemented
        // with suspendCancellableCoroutine in awaitTaskSuspend so we never block the main thread.
        scope.launch {
            try {
                val bestNode = getPhoneNode()
                val nodeId = bestNode?.id
                if (nodeId != null) {
                    Log.i(TAG, "Chosen phone node for send: $nodeId")
                    try {
                        Log.v(TAG, "Sending message to node $nodeId: $message")
                        val sendTask = Wearable.getMessageClient(context).sendMessage(nodeId, path, message.toByteArray(Charsets.UTF_8))
                        sendTask.addOnSuccessListener {
                            Log.v(TAG, "sendMessage success to $nodeId")
                        }.addOnFailureListener { e ->
                            Log.e(TAG, "sendMessage failed to $nodeId", e)
                        }
                        try {
                            awaitTaskSuspend(sendTask)
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to send message to node $nodeId (await)", e)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to start send task to node $nodeId", e)
                    }
                } else {
                    // Fallback: send to any directly connected nodes
                    try {
                        val connected = awaitTaskSuspend(Wearable.getNodeClient(context).connectedNodes)
                        if (connected.isNotEmpty()) {
                            val ids = connected.map { it.id }
                            Log.i(TAG, "No capability node found; sending to connected nodes: $ids")
                            for (n in connected) {
                                try {
                                    Log.v(TAG, "Fallback sending message to node ${n.id}: $message")
                                    val sendTask = Wearable.getMessageClient(context)
                                        .sendMessage(n.id, path, message.toByteArray(Charsets.UTF_8))
                                    sendTask.addOnSuccessListener {
                                        Log.v(TAG, "sendMessage success to ${n.id}")
                                    }.addOnFailureListener { e ->
                                        Log.e(TAG, "sendMessage failed to ${n.id}", e)
                                    }
                                    try {
                                        awaitTaskSuspend(sendTask)
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed to send fallback message to node ${n.id} (await)", e)
                                    }
                                } catch (e: Exception) {
                                    Log.w(TAG, "Failed to start fallback send task to node ${n.id}", e)
                                }
                            }
                        } else {
                            Log.w(TAG, "No connected phone node found")
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "No phone node available for sendMessage fallback", e)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error sending message to phone", e)
            }
        }
    }

    // Suspend-friendly getPhoneNode implementation that uses Task listeners instead of
    // blocking Tasks.await. This must be called from a coroutine (we call it from IO).
    /**
     * Find phone nodes preferring capability-scoped nodes but falling back to directly
     * connected nodes if none are found. Caller may specify the CapabilityClient filter
     * (FILTER_REACHABLE by default). Returns an empty set if no nodes are available.
     */
    private suspend fun findPhoneNodes(filter: Int = CapabilityClient.FILTER_REACHABLE): Set<Node> = withContext(Dispatchers.IO) {
        try {
            Log.v(TAG, "Querying phone capability: $capability (filter=$filter)")
            val capabilityTask = Wearable.getCapabilityClient(context).getCapability(capability, filter)
            val capabilityInfo = try {
                awaitTaskSuspend(capabilityTask)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to query capability info", e)
                null
            }
            val nodes = capabilityInfo?.nodes.orEmpty()
            if (nodes.isNotEmpty()) {
                Log.v(TAG, "findPhoneNodes - capability nodes: ${nodes.map { it.id + ':' + it.displayName }}")
                return@withContext nodes
            }

            // Fallback to directly connected nodes if capability lookup returned none
            try {
                val connected = awaitTaskSuspend(Wearable.getNodeClient(context).connectedNodes)
                if (connected.isNotEmpty()) {
                    Log.v(TAG, "findPhoneNodes - falling back to connected nodes: ${connected.map { it.id + ':' + it.displayName }}")
                    return@withContext connected.toSet()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to query connected nodes as fallback", e)
            }

            Log.v(TAG, "findPhoneNodes - no nodes found")
            return@withContext emptySet()
        } catch (e: Exception) {
            Log.w(TAG, "findPhoneNodes error", e)
            return@withContext emptySet()
        }
    }

    // Suspend-friendly getPhoneNode implementation that picks the best available node
    // using the findPhoneNodes helper.
    private suspend fun getPhoneNode(): Node? = withContext(Dispatchers.IO) {
        try {
            val nodes = findPhoneNodes(CapabilityClient.FILTER_REACHABLE)
            Log.v(TAG, "getPhoneNode - nodes: ${nodes.map { it.id + ':' + it.displayName }}")
            return@withContext pickBestNode(nodes)
        } catch (e: Exception) {
            Log.w(TAG, "getPhoneNode error", e)
            return@withContext null
        }
    }

    // Generic suspend helper to convert a Play Services Task<T> into a suspend result
    /**
     * Await a Play Services Task with an explicit timeout (ms). The default timeout is 5s.
     * Uses suspendCancellableCoroutine and will cancel if the coroutine is cancelled.
     */
    private suspend fun <T> awaitTaskSuspend(task: com.google.android.gms.tasks.Task<T>, timeoutMs: Long = 5000): T =
        withTimeout(timeoutMs) {
            suspendCancellableCoroutine<T> { cont ->
                task.addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }.addOnFailureListener { ex ->
                    if (cont.isActive) cont.resumeWithException(ex)
                }.addOnCanceledListener {
                    if (cont.isActive) cont.cancel()
                }

                cont.invokeOnCancellation {
                    // Note: Play Services Tasks don't provide a portable cancel method we can call here.
                }
            }
        }

    override fun stop() {
        // Cancel any pending background work and avoid leaking the scope
        try {
            scope.cancel()
        } catch (ignored: Throwable) {
        }
        Wearable.getMessageClient(context).removeListener(this)
        Wearable.getDataClient(context).removeListener(this)
        try { stateSync?.stop() } catch (_: Exception) {}
    }

    /**
     * Expose the materialized state (JSON) as a StateFlow if available.
     */
    fun materializedStateStream(): StateFlow<org.json.JSONObject>? = _materializedState

    /**
     * Set a path/value in the local state store and propagate via StateSync.
     */
    fun setState(path: String, value: Any?) {
        try {
            stateSync?.setPath(path, value)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to set state via StateSync", e)
        }
    }

    /** Request the StateSync instance to publish a full snapshot immediately. */
    override fun sendSnapshot() {
        try {
            stateSync?.sendSnapshot()
        } catch (e: Exception) {
            Log.w(TAG, "sendSnapshot failed", e)
        }
    }

    /** Request the peer to send its current state snapshot. */
    override fun requestSnapshot() {
        try {
            stateSync?.requestSnapshot()
        } catch (e: Exception) {
            Log.w(TAG, "requestSnapshot failed", e)
        }
    }


    /**
     * Send a heartbeat message to the phone: { "heartbeat": "watch" }
     * Returns true if the phone sends { "heartbeat": "phone" } within timeoutMs, false otherwise.
     */
    suspend fun sendHeartbeat(timeoutMs: Long = 2000): Boolean = withTimeout(timeoutMs) {
        val deferred = CompletableDeferred<Boolean>()
        // Save the deferred so onMessageReceived can complete it when a phone heartbeat arrives
        pendingPhoneHeartbeatDeferred = deferred
        try {
            Log.v(TAG, "Requesting phone heartbeat with timeout ${timeoutMs}ms")
            // Use unified node discovery that prefers capability nodes and falls back to connected nodes
            val nodes = findPhoneNodes(CapabilityClient.FILTER_REACHABLE)
            if (nodes.isNotEmpty()) {
                val heartbeatMessage = JSONObject().put(KEY_HEARTBEAT, VALUE_HEARTBEAT_WATCH).toString()
                for (n in nodes) {
                    try {
                        Log.v(TAG, "Sending heartbeat request to node ${n.id}")
                        Wearable.getMessageClient(context).sendMessage(n.id, path, heartbeatMessage.toByteArray(Charsets.UTF_8))
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to send heartbeat request to node ${n.id}", e)
                    }
                }
            } else {
                Log.w(TAG, "No nodes available to send heartbeat request")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error requesting phone heartbeat", e)
        }
        // Await a heartbeat (or timeout) from the phone. If the deferred completes
        // with a Boolean value, return it, otherwise return false on timeout/errors.
        try {
            deferred.await()
        } catch (e: Exception) {
            Log.w(TAG, "Wait for phone heartbeat timed out or failed", e)
            false
        }    
    }

    // Status checks (suspend) for UI
    suspend fun hasAnyConnectedNode(): Boolean = withContext(Dispatchers.IO) {
        try {
            val nodes = awaitTaskSuspend(Wearable.getNodeClient(context).connectedNodes)
            return@withContext nodes.isNotEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "hasAnyConnectedNode error", e)
            return@withContext false
        }
    }

    override suspend fun isPaired(): Boolean = withContext(Dispatchers.IO) {
        // On Wear OS, pairing implies there is at least one connected node
        hasAnyConnectedNode()
    }

    override suspend fun isConnected(): Boolean = withContext(Dispatchers.IO) {
        // Reachable nodes exist means connected
        hasAnyConnectedNode()
    }

    private fun pickBestNode(nodes: Set<Node>): Node? {
        // Find a nearby node or pick one arbitrarily
        return nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull()
    }


}
