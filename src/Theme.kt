package com.akdepe.ai

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Gara-çal reňkler (Accent diňe bot ýüzi üçin)
val Accent = Color(0xFFD9793F)

private val Dark = darkColorScheme(
    primary = Color(0xFFEFEFEF), onPrimary = Color(0xFF141414),
    primaryContainer = Color(0xFF3A3A3A), onPrimaryContainer = Color(0xFFEFEFEF),
    secondary = Color(0xFFBDBDBD), onSecondary = Color(0xFF141414),
    secondaryContainer = Color(0xFF2E2E2E), onSecondaryContainer = Color(0xFFECECEC),
    tertiary = Color(0xFFBDBDBD), onTertiary = Color(0xFF141414),
    background = Color(0xFF0B0B0B), onBackground = Color(0xFFECECEC),
    surface = Color(0xFF1A1A1A), onSurface = Color(0xFFECECEC),
    surfaceVariant = Color(0xFF2A2A2A), onSurfaceVariant = Color(0xFF9E9E9E),
    surfaceContainerLowest = Color(0xFF0B0B0B),
    surfaceContainerLow = Color(0xFF1A1A1A), surfaceContainer = Color(0xFF222222),
    surfaceContainerHigh = Color(0xFF242424), surfaceContainerHighest = Color(0xFF2E2E2E),
    outline = Color(0xFF5C5C5C), outlineVariant = Color(0xFF383838)
)

private val Type = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 28.sp, lineHeight = 36.sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = Dark,
    typography = Type,
    shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp)),
    content = content
)
