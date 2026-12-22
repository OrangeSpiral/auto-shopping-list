package com.autoshoplist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.autoshoplist.R
import com.autoshoplist.data.Store

/** Dark navy: headers, main text, selection. */
val Ink = Color(0xFF1C2340)

/** Slightly lighter navy for controls that sit on [Ink]. */
val InkRaised = Color(0xFF333C64)
val InkButton = Color(0xFF39426B)
val OnInkMuted = Color(0xFFC9CFE6)
val OnInkSoft = Color(0xFFDFE4F5)

/** Discount badges and "dislike". */
val Raspberry = Color(0xFFB5174B)
val RaspberryLight = Color(0xFFFBE9EF)

val Muted = Color(0xFF515877)
val MutedNav = Color(0xFF5B6280)
val Outline = Color(0xFF6B7291)
val Line = Color(0xFFDFE2EC)
val Lavender = Color(0xFFDFE4F5)
val QuietButton = Color(0xFFEEF0F5)
val OnQuietButton = Color(0xFF4A5170)

/** The app's blue, used for headings and settings, and for MAXIMA products. */
val BlueLight = Color(0xFFCFE3FA)
val BlueDark = Color(0xFF1D4F91)

/** [light] goes behind pictures and on buttons, [dark] on icons, headings and pressed buttons. */
data class StoreColors(val light: Color, val dark: Color)

/** Each store has its own tint, so its products are easy to recognise. */
fun storeColors(store: Store): StoreColors = when (store) {
    Store.IKI -> StoreColors(Color(0xFFCBEDCF), Color(0xFF1B6636))
    Store.MAXIMA -> StoreColors(BlueLight, BlueDark)
}

@OptIn(ExperimentalTextApi::class)
private fun jakarta(weight: FontWeight) = Font(
    R.font.plus_jakarta_sans,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val Jakarta = FontFamily(
    jakarta(FontWeight.Normal),
    jakarta(FontWeight.Medium),
    jakarta(FontWeight.SemiBold),
    jakarta(FontWeight.Bold),
    jakarta(FontWeight.ExtraBold),
)

private val AppTypography = Typography().run {
    fun TextStyle.jakarta() = copy(fontFamily = Jakarta, letterSpacing = 0.sp)
    Typography(
        displayLarge = displayLarge.jakarta(),
        displayMedium = displayMedium.jakarta(),
        displaySmall = displaySmall.jakarta(),
        headlineLarge = headlineLarge.jakarta(),
        headlineMedium = headlineMedium.jakarta(),
        headlineSmall = headlineSmall.jakarta(),
        titleLarge = titleLarge.jakarta(),
        titleMedium = titleMedium.jakarta(),
        titleSmall = titleSmall.jakarta(),
        bodyLarge = bodyLarge.jakarta(),
        bodyMedium = bodyMedium.jakarta(),
        bodySmall = bodySmall.jakarta(),
        labelLarge = labelLarge.jakarta(),
        labelMedium = labelMedium.jakarta(),
        labelSmall = labelSmall.jakarta(),
    )
}

private val Colors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Lavender,
    onPrimaryContainer = Ink,
    secondary = Muted,
    onSecondary = Color.White,
    secondaryContainer = Lavender,
    onSecondaryContainer = Ink,
    tertiary = Raspberry,
    onTertiary = Color.White,
    error = Raspberry,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = QuietButton,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = QuietButton,
    inverseSurface = Ink,
    inverseOnSurface = Color.White,
    inversePrimary = OnInkSoft,
    outline = Outline,
    outlineVariant = Line,
)

/** One look at all times: the colours do not change with the phone's dark theme. */
@Composable
fun AutoShopListTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = AppTypography, content = content)
}
