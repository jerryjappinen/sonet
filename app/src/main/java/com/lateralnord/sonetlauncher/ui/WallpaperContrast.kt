package com.lateralnord.sonetlauncher.ui

import android.app.Activity
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Colors for content drawn directly on the wallpaper, picked for legibility. */
@Immutable
data class WallpaperContrast(
    val darkText: Boolean,
    val text: Color,
    val secondaryText: Color,
    /** Tint over the wallpaper, only with the "Wallpaper overlay" preference on. */
    val scrim: Color,
    /**
     * Background of the round buttons: a container in the same accent hue,
     * like system apps' floating buttons, with [text] on it.
     */
    val container: Color,
)

/**
 * Text and icons use the system's Material You accent palette, at its strongest tones for
 * contrast with the wallpaper: the deepest accent tone on light wallpapers, the palest one on
 * dark or coloured wallpapers. The round buttons and folders use the same.
 *
 * The overlay is tinted with the same palette rather than plain black or white, like the
 * notification shade's (which, measured on a Pixel, is close to the deepest accent tone, but
 * nearly opaque and blurred: without the blur it's lighter, so the wallpaper still shows).
 */
private fun contrastFor(context: Context, darkText: Boolean): WallpaperContrast {
    fun color(res: Int) = Color(context.getColor(res))
    return if (darkText) {
        val text = color(android.R.color.system_accent1_900)
        WallpaperContrast(
            darkText = true,
            text = text,
            secondaryText = text.copy(alpha = 0.75f),
            scrim = color(android.R.color.system_accent1_50).copy(alpha = 0.6f),
            container = color(android.R.color.system_accent1_100),
        )
    } else {
        val text = color(android.R.color.system_accent1_50)
        WallpaperContrast(
            darkText = false,
            text = text,
            secondaryText = text.copy(alpha = 0.8f),
            scrim = color(android.R.color.system_accent1_900).copy(alpha = 0.6f),
            container = color(android.R.color.system_accent1_700),
        )
    }
}

/**
 * Follows the system wallpaper's brightness hint (like the stock launcher does), so text on
 * the home screen stays readable whatever the wallpaper is. Also keeps the status and
 * navigation bar icons in sync.
 */
@Composable
fun rememberWallpaperContrast(): WallpaperContrast {
    val context = LocalContext.current
    val wallpaperManager = remember { WallpaperManager.getInstance(context) }
    var darkText by remember {
        mutableStateOf(wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM).supportsDarkText())
    }

    DisposableEffect(wallpaperManager) {
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) darkText = colors.supportsDarkText()
        }
        wallpaperManager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { wallpaperManager.removeOnColorsChangedListener(listener) }
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkText
            isAppearanceLightNavigationBars = darkText
        }
    }

    return remember(darkText) { contrastFor(context, darkText) }
}

private fun WallpaperColors?.supportsDarkText(): Boolean =
    this != null && colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
