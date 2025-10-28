package uk.co.workingedge.cordova.plugin.wearable.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import uk.co.workingedge.cordova.plugin.wearable.example.data.wearable.RealWearableClient
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.PrimaryButtonShape
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonElevation
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonBackground
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MessageScreen(client: RealWearableClient) {
    val TAG = "MessageScreen"
    val messageFromWatchText = "Message from watch"
    val buttonText = "Send message to phone"

    Box(modifier = Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Button(
                onClick = { 
                    // Send a JSON message payload so the phone can parse and display it reliably
                    try {
                        val payload = org.json.JSONObject().put(RealWearableClient.typeKey,
                            RealWearableClient.messageKey).put(RealWearableClient.messageKey, messageFromWatchText).toString()
                        client.sendMessageToPhone(payload)
                    } catch (_: Exception) {
                        client.sendMessageToPhone(messageFromWatchText)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = primaryButtonBackground(false),
                    contentColor = primaryButtonContent(false)
                ),
                shape = PrimaryButtonShape,
                elevation = primaryButtonElevation(),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(text = buttonText)
            }
        }
    }
}
