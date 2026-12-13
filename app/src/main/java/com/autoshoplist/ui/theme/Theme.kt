package com.autoshoplist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.autoshoplist.data.Store

private val Green = Color(0xFF1F7A4D)
private val GreenLight = Color(0xFF7FD6A6)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFD9),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF4F6355),
    secondaryContainer = Color(0xFFD2E8D6),
    tertiary = Color(0xFFB3261E),
    background = Color(0xFFF7F8F3),
    surface = Color(0xFFF7F8F3),
    surfaceContainerLow = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = GreenLight,
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF00522C),
    onPrimaryContainer = Color(0xFFCDEFD9),
    secondary = Color(0xFFB6CCBA),
    onSecondary = Color(0xFF213528),
    secondaryContainer = Color(0xFF374B3D),
    onSecondaryContainer = Color(0xFFD2E8D6),
    tertiary = Color(0xFFFFB4AB),
    background = Color(0xFF101411),
    onBackground = Color(0xFFE0E3DE),
    surface = Color(0xFF101411),
    onSurface = Color(0xFFE0E3DE),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFBFC9C1),
    surfaceContainer = Color(0xFF1C201D),
    surfaceContainerLow = Color(0xFF181C19),
    surfaceContainerHigh = Color(0xFF262B27),
    surfaceContainerHighest = Color(0xFF313632),
    outline = Color(0xFF8A938B),
    outlineVariant = Color(0xFF404943),
)

/** Sale red used for discount badges. */
val SaleRed = Color(0xFFD32F2F)

fun storeColors(store: Store): Pair<Color, Color> = when (store) {
    Store.IKI -> Color(0xFFFFD500) to Color(0xFF1B1B1B)
    Store.MAXIMA -> Color(0xFF1E4FA0) to Color.White
}

@Composable
fun AutoShopListTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
