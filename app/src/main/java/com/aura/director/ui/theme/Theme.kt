package com.aura.director.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object AuraTokens {
    val Obsidian = Color(0xFF090B0E)
    val GlassSurface = Color(0xC411151C)
    val DeepGlass = Color(0xD90C1016)
    val GlassBorder = Color(0x36E6EEF8)
    val CrispOffWhite = Color(0xFFF2F5F9)
    val MutedInk = Color(0xFFA7B1C2)
    val CyanAccent = Color(0xFF6EE7F8)
    val AmberHighlight = Color(0xFFFFCA6C)
    val RecordCrimson = Color(0xFFFF3B4E)
    val LevelEmerald = Color(0xFF53E3A6)

    fun <T> expressiveSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

private val AuraColorScheme = darkColorScheme(
    primary = AuraTokens.CyanAccent,
    onPrimary = AuraTokens.Obsidian,
    secondary = AuraTokens.AmberHighlight,
    background = AuraTokens.Obsidian,
    surface = Color(0xFF12161E),
    onSurface = AuraTokens.CrispOffWhite,
    onSurfaceVariant = AuraTokens.MutedInk,
    error = AuraTokens.RecordCrimson
)

private val AuraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun AuraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraColorScheme,
        shapes = AuraShapes,
        content = content
    )
}
