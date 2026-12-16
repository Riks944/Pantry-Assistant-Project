package com.example.pantryassistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/*
 * "Fresh pantry" palette: herb green (primary), tangerine (secondary) and
 * mustard (tertiary, used for "not enough"), on a lightly green-tinted
 * background. Missing items use the error red.
 *
 * Dynamic color (colors taken from the phone's wallpaper) is turned off on
 * purpose: on many phones it produced a grey, washed-out app.
 */

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E8E3E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB4F1BE),
    onPrimaryContainer = Color(0xFF00210B),
    secondary = Color(0xFFE65100),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDBC8),
    onSecondaryContainer = Color(0xFF331200),
    tertiary = Color(0xFF8C6A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE08A),
    onTertiaryContainer = Color(0xFF2B2000),
    error = Color(0xFFC62828),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5FBF2),
    onBackground = Color(0xFF171D17),
    surface = Color(0xFFF5FBF2),
    onSurface = Color(0xFF171D17),
    surfaceVariant = Color(0xFFDBE6D7),
    onSurfaceVariant = Color(0xFF404A40),
    outline = Color(0xFF70796F),
    outlineVariant = Color(0xFFBFCABD),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF6EC),
    surfaceContainer = Color(0xFFE9F1E6),
    surfaceContainerHigh = Color(0xFFE3EDE0),
    surfaceContainerHighest = Color(0xFFDCE8D9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7EDC8B),
    onPrimary = Color(0xFF00391A),
    primaryContainer = Color(0xFF0E5A2A),
    onPrimaryContainer = Color(0xFF9AF8A5),
    secondary = Color(0xFFFFB68E),
    onSecondary = Color(0xFF552000),
    secondaryContainer = Color(0xFF793000),
    onSecondaryContainer = Color(0xFFFFDBC8),
    tertiary = Color(0xFFE9C349),
    onTertiary = Color(0xFF3C2F00),
    tertiaryContainer = Color(0xFF574500),
    onTertiaryContainer = Color(0xFFFFE08A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1510),
    onBackground = Color(0xFFDFE5DB),
    surface = Color(0xFF0F1510),
    onSurface = Color(0xFFDFE5DB),
    surfaceVariant = Color(0xFF404A40),
    onSurfaceVariant = Color(0xFFC0CABD),
    outline = Color(0xFF8A9488),
    outlineVariant = Color(0xFF404A40),
    surfaceContainerLowest = Color(0xFF0A0F0B),
    surfaceContainerLow = Color(0xFF171D18),
    surfaceContainer = Color(0xFF1B221C),
    surfaceContainerHigh = Color(0xFF252D26),
    surfaceContainerHighest = Color(0xFF303831),
)

@Composable
fun PantryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}

/** Green top bars on every screen, with white title and icons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun pantryTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.primary,
    titleContentColor = MaterialTheme.colorScheme.onPrimary,
    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
)
