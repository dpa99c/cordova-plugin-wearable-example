package uk.co.workingedge.cordova.plugin.wearable.example.data.wearable

import kotlinx.coroutines.flow.StateFlow

/**
 * A small interface describing the wearable client surface used by the demo.
 * Implementations (e.g. RealWearableClient) should provide lifecycle methods
 * and expose a StateFlow for the last-received message.
 */
interface WearableClient {
    /** Start listening for wearable events. */
    fun start()

    /** Stop listening for wearable events. */
    fun stop()

    /** Stream of the last free-form received message (usually a JSON string or plain text). */
    fun lastMessageStream(): StateFlow<String>

    /** Send a simple text message to the phone or connected node. */
    fun sendMessageToPhone(message: String)

    /**
     * Convenience status checks used by the sample app UI. These are suspend functions
     * because they may call Play Services Tasks and block; callers should invoke them
     * from a background coroutine (for example, via LaunchedEffect in Compose).
     */
    suspend fun isPaired(): Boolean
    suspend fun isConnected(): Boolean

    /** Trigger an immediate state snapshot send (if state sync is active). */
    fun sendSnapshot()

    /** Request the peer to send its current state snapshot. */
    fun requestSnapshot()
}
