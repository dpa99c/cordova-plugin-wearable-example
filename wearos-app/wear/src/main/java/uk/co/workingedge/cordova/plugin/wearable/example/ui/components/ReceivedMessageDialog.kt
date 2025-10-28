package uk.co.workingedge.cordova.plugin.wearable.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.PrimaryButtonShape
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonBackground
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonContent
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonElevation

/**
 * Full-screen modal overlay that displays a received message and a dismiss control.
 *
 * This composable is intentionally UI-only: it displays a centered message and a
 * dismiss button and calls [onDismiss] when the user taps either the scrim or the
 * Dismiss button. Business logic (filtering heartbeat/state-sync messages) should
 * happen upstream (for example in `RealWearableClient` or `MainActivity`).
 *
 * @param message The text to display in the dialog. Expected to be plain text or
 *                a short string extracted from incoming payloads.
 * @param onDismiss Called when the dialog should be closed (scrim or Dismiss press).
 */
@Composable
fun ReceivedMessageDialog(message: String, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Use an opaque scrim so underlying content does not show through
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = message,
                color = Color.White,
                fontSize = 18.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = primaryButtonBackground(false),
                    contentColor = primaryButtonContent(false)
                ),
                shape = PrimaryButtonShape,
                elevation = primaryButtonElevation()
            ) {
                Text(text = "Dismiss")
            }
        }
    }
}
