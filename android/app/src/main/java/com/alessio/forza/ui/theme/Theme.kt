package com.alessio.forza.ui.theme

import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.unit.sp
import com.alessio.forza.R


// Graphite surfaces, chalk-white text and buttons. Color marks data only: macros, records and compelted sets, in the colours of competition plates
@Immutable
data class ForzaColors(
    val protein: Color,
    val carbs: Color,
    val fat: Color,
    val fibre: Color,
    val water: Color,
    val pr: Color,
    val muted: Color,
    val success: Color,
    val track: Color,
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFF0EEE9), onPrimary = Color(0xFF110F0D),
    secondaryContainer = Color(0xFF23201C), onSecondaryContainer = Color(0xFFF0EEE9),
    background = Color(0xFF0E0C09), onBackground = Color(0xFFF0EEE9),
    surface = Color(0xFF0E0C09), onSurface = Color(0xFFF0EEE9),
    surfaceVariant = Color(0xFF23201C), onSurfaceVariant = Color(0xFFB2ADA6),
    surfaceContainerLowest = Color(0xFF0E0C09), surfaceContainerLow = Color(0xFF181512),
    surfaceContainer = Color(0xFF181512), surfaceContainerHigh = Color(0xFF23201C),
    surfaceContainerHighest = Color(0xFF302D2A),
    outline = Color(0xFF79736D), outlineVariant = Color(0xFF302D2A),
    error = Color(0xFFFB794A), onError = Color(0xFF110F0D),
    errorContainer = Color(0xFF3B1F14), onErrorContainer = Color(0xFFF8D9CC),
    inverseSurface = Color(0xFFF0EEE9), inverseOnSurface = Color(0xFF0E0C09),
    scrim = Color(0xFF000000),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF191511), onPrimary = Color(0xFFF7F5F1),
    secondaryContainer = Color(0xFFEBE9E5), onSecondaryContainer = Color(0xFF191511),
    background = Color(0xFFF6F4F1), onBackground = Color(0xFF191511),
    surface = Color(0xFFF6F4F1), onSurface = Color(0xFF191511),
    surfaceVariant = Color(0xFFEBE9E5), onSurfaceVariant = Color(0xFF57514C),
    surfaceContainerLowest = Color(0xFFFEFDFC), surfaceContainerLow = Color(0xFFFEFDFC),
    surfaceContainer = Color(0xFFFEFDFC), surfaceContainerHigh = Color(0xFFEBE9E5),
    surfaceContainerHighest = Color(0xFFD9D7D2),
    outline = Color(0xFF7F7973), outlineVariant = Color(0xFFD9D7D2),
    error = Color(0xFFBD2900), onError = Color(0xFFF7F5F1),
    errorContainer = Color(0xFFF9E0D6), onErrorContainer = Color(0xFF4A1200),
    inverseSurface = Color(0xFF191511), inverseOnSurface = Color(0xFFF6F4F1),
)

private val DarkExtra = ForzaColors(
    protein = Color(0xFFFB6157), carbs = Color(0xFFF8D14F), fat = Color(0xFF60AAF3), fibre = Color(0xFF63D782),
    water = Color(0xFF5CD0EA), pr = Color(0xFFF8D14F), muted = Color(0xFFB2ADA6), success = Color(0xFF63D782),
    track = Color(0xFF23201C),
)

private val LightExtra = ForzaColors(
    protein = Color(0xFFCC2827), carbs = Color(0xFF938100), fat = Color(0xFF1762B6), fibre = Color(0xFF137738),
    water = Color(0xFF007FA6), pr = Color(0xFF935A00), muted = Color(0xFF57514C), success = Color(0xFF137738),
    track = Color(0xFFEBE9E5),
)

val LocalForzaColors = staticCompositionLocalOf { DarkExtra }

// True when the user has turned system animations off
val LocalReducedMotion = staticCompositionLocalOf { false }

// Barlow Condensed for titles and numbers; body text uses the system font
val Barlow = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
)

// Tabular digits keep timers and weights the same width while they change
val NumberStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
    fontFeatureSettings = "tnum")

private val ForzaTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 56.sp, lineHeight = 56.sp),
        displaySmall = displaySmall.copy(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 42.sp),
        headlineMedium = headlineMedium.copy(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 34.sp),
        titleLarge = titleLarge.copy(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 24.sp,
            letterSpacing = 0.3.sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 0.sp),
        labelMedium = labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.8.sp),
        labelSmall = labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.8.sp),
    )
}

val ControlShape = RoundedCornerShape(14.dp)
val CardShape = RoundedCornerShape(20.dp)

private val ForzaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = ControlShape,
    medium = CardShape,
    large = CardShape,
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ForzaTheme(dark: Boolean, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val reduced = remember(ctx) {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    CompositionLocalProvider(
        LocalForzaColors provides if (dark) DarkExtra else LightExtra,
        LocalReducedMotion provides reduced,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = ForzaTypography,
            shapes = ForzaShapes,
            content = content,
        )
    }
}