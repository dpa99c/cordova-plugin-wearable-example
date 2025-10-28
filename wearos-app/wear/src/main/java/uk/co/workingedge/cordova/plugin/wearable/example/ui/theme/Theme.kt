package uk.co.workingedge.cordova.plugin.wearable.example.ui.theme

import androidx.compose.material.ButtonColors
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.ButtonElevation
import androidx.compose.material.Colors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// Centralised theme values for the example Wear OS app.
// Keep these small and focused so other screens can reuse them.

val Accent = Color(0xFF007AFF)

val PrimaryButtonShape = RoundedCornerShape(8.dp)

// ButtonDefaults.elevation is a @Composable function in some Compose versions,
// so expose an accessor that's @Composable and can be called from composable
// contexts (like inside a Button). Avoid calling composable functions from
// top-level val initializers.
@Composable
fun primaryButtonElevation(): ButtonElevation = ButtonDefaults.elevation(defaultElevation = 2.dp)

// Provide plain Color helpers so they can be used from non-composable code
val PrimaryButtonBackgroundSelected: Color = Accent
val PrimaryButtonContentSelected: Color = Color.White
val PrimaryButtonBackgroundUnselected: Color = Color.White
val PrimaryButtonContentUnselected: Color = Accent

fun primaryButtonBackground(selected: Boolean): Color = if (selected) PrimaryButtonBackgroundSelected else PrimaryButtonBackgroundUnselected
fun primaryButtonContent(selected: Boolean): Color = if (selected) PrimaryButtonContentSelected else PrimaryButtonContentUnselected
