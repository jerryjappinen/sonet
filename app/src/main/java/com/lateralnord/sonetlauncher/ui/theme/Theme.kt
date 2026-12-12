package com.lateralnord.sonetlauncher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

/**
 * Material You (dynamic) colors from the system palette, following light/dark mode, with
 * surfaces more strongly tinted than Material's own (see [withTintedSurfaces]).
 * Text is in a font of the phone's own interface (see [systemFontFamily]).
 * The launcher itself draws over the system wallpaper.
 */
@Composable
fun SonetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    MaterialTheme(
        colorScheme = remember(base) { base.withTintedSurfaces() },
        typography = remember(context) { typographyIn(systemFontFamily(context)) },
        content = content,
    )
}

/**
 * The scheme with its surface containers (behind bottom sheets, menus and dialogs) mixed with
 * the accent's container colour, which is about as light or dark as they are, but far more
 * colourful. So they take on a clear Material You tint while keeping their contrast with text.
 */
private fun ColorScheme.withTintedSurfaces(): ColorScheme {
    fun tint(color: Color) = lerp(color, primaryContainer, SurfaceTint)
    return copy(
        surfaceContainerLowest = tint(surfaceContainerLowest),
        surfaceContainerLow = tint(surfaceContainerLow),
        surfaceContainer = tint(surfaceContainer),
        surfaceContainerHigh = tint(surfaceContainerHigh),
        surfaceContainerHighest = tint(surfaceContainerHighest),
    )
}

/** How much of the accent's container colour the surfaces take (0: none, 1: all). */
private const val SurfaceTint = 0.4f
