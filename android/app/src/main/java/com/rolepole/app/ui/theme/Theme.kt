// android/app/src/main/java/com/rolepole/app/ui/theme/Theme.kt
package com.rolepole.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object RpColors {
    val Obsidian = Color(0xFF0C0D12)
    val HeaderBg = Color(0xFF0F1118)
    val Panel = Color(0xFF141720)
    val Elevated = Color(0xFF1C202D)
    val CardUser = Color(0xFF1E1B16)
    val BorderSubtle = Color(0x14FFFFFF)
    val BorderSoft = Color(0x22FFFFFF)
    val BorderAmber = Color(0x4AE2A857)

    val TextPrimary = Color(0xFFEDEAE4)
    val TextSecondary = Color(0xFFA0A5B2)
    val TextMuted = Color(0xFF6B7180)
    val ActionProse = Color(0xFF9EA3B0)
    val DialogueProse = Color(0xFFF7F4EE)

    val Amber = Color(0xFFE2A857)
    val AmberSoft = Color(0x22E2A857)
    val Crimson = Color(0xFFD1666C)
    val Emerald = Color(0xFF4ADE80)
}

private val RolePoleDarkScheme = darkColorScheme(
    primary = RpColors.Amber,
    onPrimary = Color(0xFF161108),
    secondary = RpColors.Crimson,
    background = RpColors.Obsidian,
    onBackground = RpColors.TextPrimary,
    surface = RpColors.Panel,
    onSurface = RpColors.TextPrimary,
    surfaceVariant = RpColors.Elevated,
    onSurfaceVariant = RpColors.TextSecondary,
    outline = RpColors.BorderSubtle
)

@Composable
fun RolePoleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RolePoleDarkScheme,
        content = content
    )
}
