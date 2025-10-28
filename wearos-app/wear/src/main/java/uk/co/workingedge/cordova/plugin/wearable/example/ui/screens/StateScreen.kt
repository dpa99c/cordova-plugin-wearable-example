package uk.co.workingedge.cordova.plugin.wearable.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.Accent
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonElevation
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.PrimaryButtonShape
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonBackground
import uk.co.workingedge.cordova.plugin.wearable.example.ui.theme.primaryButtonContent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * SendScreen now supports two toggleable buttons which reflect selected state.
 * The styling mirrors the phone app: blue border, blue background when selected and white text.
 */
@Composable
fun StateScreen(alphaSelected: Boolean, betaSelected: Boolean, onSendAlpha: () -> Unit, onSendBeta: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Button(
            onClick = onSendAlpha,
            colors = ButtonDefaults.buttonColors(
                backgroundColor = primaryButtonBackground(alphaSelected),
                contentColor = primaryButtonContent(alphaSelected)
            ),
            shape = PrimaryButtonShape,
            elevation = primaryButtonElevation(),
            modifier = Modifier
        ) {
            Text(text = "Alpha", fontSize = 18.sp)
        }

        Spacer(modifier = Modifier.padding(8.dp))

        Button(
            onClick = onSendBeta,
            colors = ButtonDefaults.buttonColors(
                backgroundColor = primaryButtonBackground(betaSelected),
                contentColor = primaryButtonContent(betaSelected)
            ),
            shape = PrimaryButtonShape,
            elevation = primaryButtonElevation()
        ) {
            Text(text = "Beta", fontSize = 18.sp)
        }
    }
}
