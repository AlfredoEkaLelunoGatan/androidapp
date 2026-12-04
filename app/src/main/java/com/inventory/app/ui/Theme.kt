package com.inventory.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SteelBlue = Color(0xFF1A5276)
val Charcoal = Color(0xFF2C3E50)

private val Colors = lightColorScheme(
    primary = SteelBlue,
    onPrimary = Color.White,
    secondary = Charcoal,
    onSecondary = Color.White,
    primaryContainer = Color(0xFFD6E4F0),
    onPrimaryContainer = Charcoal,
    background = Color(0xFFF2F4F4),
    surface = Color.White
)

@Composable
fun InventoryTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
