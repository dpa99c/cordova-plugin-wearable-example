package uk.co.workingedge.cordova.plugin.wearable.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import uk.co.workingedge.cordova.plugin.wearable.example.data.wearable.RealWearableClient
import uk.co.workingedge.cordova.plugin.wearable.example.data.wearable.StateSyncSpec
import org.json.JSONTokener
import org.json.JSONObject

/**
 * ViewModel owning the StateScreen button state and StateSync integration.
 *
 * Responsibilities:
 * - Expose `alpha` and `beta` selection state as [StateFlow]s for the UI to observe.
 * - Publish local state changes via [RealWearableClient.setState] (StateSync/DataItem based).
 * - Subscribe to the client's materialized state stream (if available) to receive
 *   authoritative state snapshots and update local flows accordingly.
 *
 * Note: This ViewModel intentionally does not perform direct "sendMessageToPhone"
 * calls for state sync; it relies on the StateSync contract implemented by the client.
 *
 * @param client The wearable client responsible for sending/receiving messages and StateSync.
 */
class StateViewModel(private val client: RealWearableClient) : ViewModel() {
    private val TAG = "StateViewModel"
    private val _alphaSelected = MutableStateFlow(false)
    private val _betaSelected = MutableStateFlow(false)

    private val ALPHA = "alpha"
    private val BETA = "beta"

    fun alphaSelected(): StateFlow<Boolean> = _alphaSelected
    fun betaSelected(): StateFlow<Boolean> = _betaSelected

    private val scope = CoroutineScope(Dispatchers.Default)

    init {
        // Observe the materialized StateSync snapshot stream if available
        try {
            val materialized = client.materializedStateStream()
            if (materialized != null) {
                scope.launch {
                    try {
                        materialized.collect { json ->
                            try {
                                Log.v(TAG, "Received materialized state: $json")
                                if (json.has(ALPHA)) _alphaSelected.value = json.optBoolean(ALPHA, false)
                                if (json.has(BETA)) _betaSelected.value = json.optBoolean(BETA, false)
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed to parse materialized state JSON", e)
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Error collecting materialized state", e)
                    }
                }
            } else {
                throw Exception("materializedStateStream() returned null")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to subscribe to state streams", e)
        }
    }

    fun toggleAlphaAndSend() {
        val next = !_alphaSelected.value
        _alphaSelected.value = next
        try {
            client.setState(ALPHA, next)
            Log.v(TAG, "Set $ALPHA state to $next")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to set alpha state via StateSync", e)
        }
    }

    fun toggleBetaAndSend() {
        val next = !_betaSelected.value
        _betaSelected.value = next
        try {
            client.setState(BETA, next)
            Log.v(TAG, "Set $BETA state to $next")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to set beta state via StateSync", e)
        }
    }
}

// Factory helper for StateViewModel
fun StateViewModelFactory(client: RealWearableClient): androidx.lifecycle.ViewModelProvider.Factory =
    object : androidx.lifecycle.ViewModelProvider.Factory {
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return StateViewModel(client) as T
        }
    }

