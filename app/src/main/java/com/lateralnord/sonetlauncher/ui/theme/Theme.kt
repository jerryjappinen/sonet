package com.lateralnord.sonetlauncher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Material You (dynamic) colors from the system palette, following light/dark mode.
 * Text is in a font of the phone's own interface (see [systemFontFamily]).
 * The launcher itself draws over the system wallpaper.
 */
@Composable
fun SonetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    MaterialTheme(
        colorScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context),
        typography = remember(context) { typographyIn(systemFontFamily(context)) },
        content = content,
    )
}

/**
 * Behind everything that opens over the home screen: dialogs, menus and the launcher preferences.
 * The same colour as Android's own dialogs, such as the one that confirms an uninstall.
 */
val ColorScheme.popupContainer: Color get() = surfaceContainer
