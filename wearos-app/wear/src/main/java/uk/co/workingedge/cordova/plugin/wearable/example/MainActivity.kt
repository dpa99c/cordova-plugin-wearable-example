package uk.co.workingedge.cordova.plugin.wearable.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.HorizontalPageIndicator
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PageIndicatorState
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color

import uk.co.workingedge.cordova.plugin.wearable.example.data.wearable.RealWearableClient
import uk.co.workingedge.cordova.plugin.wearable.example.ui.screens.MessageScreen
import uk.co.workingedge.cordova.plugin.wearable.example.ui.screens.StateScreen
import uk.co.workingedge.cordova.plugin.wearable.example.ui.viewmodel.StateViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.util.Log
import uk.co.workingedge.cordova.plugin.wearable.example.ui.viewmodel.StateViewModelFactory
import kotlinx.coroutines.delay
import uk.co.workingedge.cordova.plugin.wearable.example.ui.components.ReceivedMessageDialog
import org.json.JSONTokener
import org.json.JSONObject
import androidx.compose.ui.platform.testTag

class MainActivity : ComponentActivity() {
    private var wearableClient: RealWearableClient? = null
    private val TAG = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "onCreate")
        wearableClient = RealWearableClient(this.applicationContext)
        wearableClient?.start()
        setContent {
            SimpleWearApp(wearableClient!!)
        }
        
    }

    override fun onDestroy() {
        Log.i(TAG, "onDestroy")
        wearableClient?.stop()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        Log.i(TAG, "onResume - bi-directional state sync")
        try {
            // Send our snapshot to peer
            wearableClient?.sendSnapshot()
            // Request peer's snapshot
            wearableClient?.requestSnapshot()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync state on resume: ${e.message}")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SimpleWearApp(client: RealWearableClient) {
    MaterialTheme {

        val TAG = "SimpleWearApp"

        // Connection polling constants
        val CONNECTIVITY_TIMEOUT_MS = 3000L // timeout for each connectivity check, awaiting heartbeat from phone app
        val CONNECTIVITY_POLL_INTERVAL_MS = 1000L // interval between connectivity checks

        // UI state machine
        // null = loading, true = connected, false = error
        var connectedState by remember { mutableStateOf<Boolean?>(null) }

        LaunchedEffect(Unit) {
            connectedState = null // loading

            // Start continuous polling; run all checks inside the loop so we always poll
            Log.d(TAG, "Starting connectivity polling loop")
            while (true) {
                try {
                    Log.v(TAG, "Polling for connectivity...")
                    // Initial quick checks for system-level pairing/connection
                    try {
                        val paired = client.isPaired()
                        if (!paired) {
                            // No paired phone -> NOT_PAIRED
                            Log.w(TAG, "No paired phone")
                            connectedState = false
                            // wait and retry
                            delay(CONNECTIVITY_POLL_INTERVAL_MS)
                            continue
                        }
                        val systemConnected = client.isConnected()
                        if (!systemConnected) {
                            // System-level connection absent -> NOT_CONNECTED
                            Log.w(TAG, "No system-level connection to phone")
                            connectedState = false
                            delay(CONNECTIVITY_POLL_INTERVAL_MS)
                            continue
                        }
                    } catch (e: Exception) {
                        // Unknown failure during initial checks
                        Log.w(TAG, "Initial connectivity checks failed: ${e.message}")
                        connectedState = false
                        delay(CONNECTIVITY_POLL_INTERVAL_MS)
                        continue
                    }


                    // Send a heartbeat message to the phone and await a reply within timeout period
                    val ok = client.sendHeartbeat(CONNECTIVITY_TIMEOUT_MS)
                    if (ok) {
                        // Phone app replied with heartbeat
                        Log.v(TAG, "Phone app is connected")
                        connectedState = true
                    } else {
                        // Phone app did not reply. It might not be running or not bound to capability
                        // Attempt a further check: maybe the capability exists but the app isn't connected
                        Log.w(TAG, "Phone app is not connected")
                        connectedState = false
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "heartbeat poll failed: ${e.message}")
                    //if exception contains "Timed out" string, then it's a timeout
                    if (e.message?.contains("Timed out") == true) {
                        connectedState = false
                    } else {
                        connectedState = false
                    }
                }
                // wait before next poll
                delay(CONNECTIVITY_POLL_INTERVAL_MS)
            }
        }

        // Always show the main UI, with connection indicator
        val pagerState = rememberPagerState(pageCount = { 2 })

            val pageIndicatorState: PageIndicatorState = remember {
            object : PageIndicatorState {
                override val pageOffset: Float
                    get() = 0f
                override val selectedPage: Int
                    get() = pagerState.currentPage
              override val pageCount: Int
                  get() = pagerState.pageCount
              }
            }

        // Create StateViewModel which owns the button state and messaging behaviour
        val sendVm: StateViewModel =
            viewModel(factory = StateViewModelFactory(client)) as StateViewModel

        // Received message dialog state (overlay)
        var receivedMessage by remember { mutableStateOf<String?>(null) }

        // Collect regular incoming messages and show dialog only for non-JSON text or
        // JSON messages with shape { "type": "message", "message": "..." }
        LaunchedEffect(client) {
            try {
                client.receivedMessages.collect { msg ->
                    try {
                        if (msg.isBlank()) return@collect
                        var shouldShow = false
                        try {
                            val parsed = JSONTokener(msg).nextValue()
                            if (parsed is JSONObject) {
                                val obj = parsed
                                // Show only explicit user messages: { "type": "message", "message": "..." }
                                if (obj.optString(RealWearableClient.typeKey, "") == RealWearableClient.messageKey && obj.has(RealWearableClient.messageKey)) {
                                    shouldShow = true
                                }
                            } else {
                                // Not a JSON object -> treat as raw text and show
                                shouldShow = true
                            }
                        } catch (_: Exception) {
                            // Not JSON -> show raw
                            shouldShow = true
                        }

                        if (shouldShow) receivedMessage = msg
                    } catch (_: Exception) {
                        // ignore
                    }
                }
            } catch (_: Exception) {}
        }

        Box(modifier = Modifier.fillMaxSize().testTag("main_container")) {
            Scaffold(
                modifier = Modifier.testTag("scaffold"),
                timeText = { TimeText() },
                positionIndicator = {},
                pageIndicator = {
                    Box(modifier = Modifier.fillMaxWidth().padding(6.dp).testTag("page_indicator_container"), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        HorizontalPageIndicator(pageIndicatorState = pageIndicatorState)
                    }
                }
            ) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black).padding(4.dp).testTag("content_box")) {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize().testTag("pager")) { page ->
                        when (page) {
                            0 -> {
                                // Use the StateViewModel flows for UI state
                                val alphaState = sendVm.alphaSelected()
                                val betaState = sendVm.betaSelected()

                                // Collect state flows as Compose state
                                val alphaSelected by alphaState.collectAsState()
                                val betaSelected by betaState.collectAsState()

                                StateScreen(alphaSelected = alphaSelected, betaSelected = betaSelected, onSendAlpha = {
                                    sendVm.toggleAlphaAndSend()
                                }, onSendBeta = {
                                    sendVm.toggleBetaAndSend()
                                })
                            }
                            1 -> MessageScreen(client = client)
                        }
                    }
                    // Show received message dialog overlay when a regular message arrives
                    receivedMessage?.let { msg ->
                        ReceivedMessageDialog(message = msg, onDismiss = { receivedMessage = null })
                    }

                    // Small connectivity indicator placed inside the content_box so it is aligned
                    // relative to the visible (round) content area. Place it centered under the
                    // TimeText (TopCenter) with extra top padding so it appears below the time.
                    Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 28.dp).testTag("connectivity_indicator")) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.size(10.dp).testTag("indicator_canvas")) {
                            drawCircle(color = if (connectedState == true) androidx.compose.ui.graphics.Color.Green else androidx.compose.ui.graphics.Color.Red)
                        }
                    }
                }
            }
        }
    }
}

// End of file
