package com.zappingseb.wasimulator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

object SimColors {
    val DarkGreen = Color(0xFF0B5E55)
    val ChatBackground = Color(0xFFE9E5EE)
    val Outgoing = Color(0xFFD6F1DA)
    val BottomBar = Color(0xFFF4F1F7)
    val Time = Color(0xFF5F5B63)
    val Text = Color(0xFF1D1B20)
    val Banner = Color(0xFFFFE08A)
    val Divider = Color(0xFFCAC4D0)
    val Avatars = listOf(
        Color(0xFF6750A4), Color(0xFFB3261E), Color(0xFF1565C0),
        Color(0xFF2E7D32), Color(0xFFAD5A00), Color(0xFF00838F),
    )
}

@Composable
fun SimTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = SimColors.DarkGreen, secondary = SimColors.DarkGreen),
        content = content,
    )
}

/** Round avatar with the first letter of the name on a color derived from the chat key. */
@Composable
fun Avatar(name: String, key: String, size: Dp, fontSize: TextUnit) {
    val color = SimColors.Avatars[Math.floorMod(key.hashCode(), SimColors.Avatars.size)]
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
        )
    }
}
