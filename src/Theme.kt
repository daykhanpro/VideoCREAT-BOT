package tm.oraz.tekstwideo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Accent = Color(0xFFD9793F)

private val Light = lightColorScheme(
    primary = Color(0xFFA8521F), onPrimary = Color.White,
    background = Color(0xFFFAF9F6), onBackground = Color(0xFF282724),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF282724),
    surfaceVariant = Color(0xFFEFEDE7), onSurfaceVariant = Color(0xFF6B6963),
    secondaryContainer = Color(0xFFF6E2D4), onSecondaryContainer = Color(0xFF5A2D0F),
    surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF3F1EC), surfaceContainerHighest = Color(0xFFEFEDE7),
    outline = Color(0xFFB9B6AE), outlineVariant = Color(0xFFE2DFD8)
)

private val Dark = darkColorScheme(
    primary = Color(0xFFE89A66), onPrimary = Color(0xFF3A1A05),
    background = Color(0xFF262624), onBackground = Color(0xFFECEAE4),
    surface = Color(0xFF30302E), onSurface = Color(0xFFECEAE4),
    surfaceVariant = Color(0xFF393937), onSurfaceVariant = Color(0xFFABA89F),
    secondaryContainer = Color(0xFF4D382B), onSecondaryContainer = Color(0xFFFFDCC4),
    surfaceContainerLow = Color(0xFF30302E), surfaceContainer = Color(0xFF30302E),
    surfaceContainerHigh = Color(0xFF393937), surfaceContainerHighest = Color(0xFF393937),
    outline = Color(0xFF6A6862), outlineVariant = Color(0xFF454440)
)

private val Type = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 28.sp, lineHeight = 36.sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) Dark else Light,
    typography = Type,
    shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp)),
    content = content
)
