package com.gl2027.antigvty01.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object GLColors {
    val Navy = Color(0xFF0F2942)
    val NavyDark = Color(0xFF091B2C)
    val NavyLight = Color(0xFF1E4468)
    val Emerald = Color(0xFF0E7C66)
    val EmeraldSoft = Color(0xFFE6F4F1)
    val WhatsApp = Color(0xFF1D9D55)
    val WhatsAppSoft = Color(0xFFE8F7EE)
    val Amber = Color(0xFFD97706)
    val AmberSoft = Color(0xFFFEF3C7)
    val BrickRed = Color(0xFFC53030)
    val BrickRedSoft = Color(0xFFFEE2E2)
    val Background = Color(0xFFF4F6F9)
    val Surface = Color(0xFFFFFFFF)
    val Border = Color(0xFFE2E8F0)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)
    val TextMuted = Color(0xFF64748B)
    val BlueAccent = Color(0xFF1D4ED8)
    val BlueSoft = Color(0xFFEFF6FF)
}

private val LightColorScheme = lightColorScheme(
    primary = GLColors.Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4F0),
    onPrimaryContainer = GLColors.NavyDark,
    secondary = GLColors.Emerald,
    onSecondary = Color.White,
    secondaryContainer = GLColors.EmeraldSoft,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = GLColors.Amber,
    onTertiary = Color.White,
    background = GLColors.Background,
    onBackground = GLColors.TextPrimary,
    surface = GLColors.Surface,
    onSurface = GLColors.TextPrimary,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = GLColors.TextSecondary,
    outline = GLColors.Border,
    error = GLColors.BrickRed
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = GLColors.TextPrimary),
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = GLColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = GLColors.TextPrimary),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, color = GLColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Normal, color = GLColors.TextSecondary),
    labelLarge = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun GL2027Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = AppTypography,
        content = content
    )
}
