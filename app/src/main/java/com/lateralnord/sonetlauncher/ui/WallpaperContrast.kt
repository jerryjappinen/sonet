package com.lateralnord.sonetlauncher.ui

import android.app.Activity
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.core.view.WindowCompat

/** Colors for content drawn directly on the wallpaper, picked for legibility. */
@Immutable
data class WallpaperContrast(
    val darkText: Boolean,
    val text: Color,
    val secondaryText: Color,
    /**
     * Tint over the wallpaper, only with the "Wallpaper overlay" preference on. It fades out
     * towards the screen's edges: see [WallpaperScrim].
     */
    val scrim: Color,
    /** Soft shadow behind text on the wallpaper, also only with "Wallpaper overlay" on. */
    val textShadow: Color,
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
            textShadow = color(android.R.color.system_accent1_50).copy(alpha = 0.7f),
            container = color(android.R.color.system_accent1_100),
        )
    } else {
        val text = color(android.R.color.system_accent1_50)
        WallpaperContrast(
            darkText = false,
            text = text,
            secondaryText = text.copy(alpha = 0.8f),
            scrim = color(android.R.color.system_accent1_900).copy(alpha = 0.6f),
            textShadow = color(android.R.color.system_accent1_900).copy(alpha = 0.7f),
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

/**
 * The "Wallpaper overlay" tint: strongest in the middle and fading smoothly to nothing at every
 * edge of the screen. The wallpaper is drawn by the system behind Sonet's window, so when the
 * system scales the home screen in and out (unlocking, switching apps) the wallpaper stays put
 * while this tint shrinks with the window: with no colour at its edges, it shows no edge.
 */
@Composable
fun WallpaperScrim(color: Color, centered: Boolean, modifier: Modifier = Modifier) {
    if (color.alpha == 0f) return
    Spacer(
        modifier
            // Its own layer, so the vertical fade below only masks this tint, not the wallpaper.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val across = if (centered) {
                    Brush.horizontalGradient(*edgeFadeStops(color, ScrimFadeCentered, ScrimFadeCentered))
                } else {
                    Brush.horizontalGradient(*edgeFadeStops(color, ScrimFadeLeft, ScrimFadeRight))
                }
                val down = Brush.verticalGradient(*edgeFadeStops(Color.Black, ScrimFadeY, ScrimFadeY))
                onDrawBehind {
                    drawRect(across)
                    drawRect(down, blendMode = BlendMode.DstIn)
                }
            },
    )
}

// How much of the screen's width and height, at each side, the tint takes to fade out.
// Left-aligned lists: a short fade on the left, so the tint still reaches the icons and names
// there, and a long, gentle one to the right, where there's little but the ends of the names.
private const val ScrimFadeLeft = 0.22f
private const val ScrimFadeRight = 0.55f
// Centred lists: the same on both sides, gentle, as the names sit in the middle.
private const val ScrimFadeCentered = 0.38f
// Vertically it fades over almost half the height from each end: a gentle rise to the middle
// rather than a band, since the screen is tall.
private const val ScrimFadeY = 0.45f

/**
 * Gradient stops for [color] that rise from clear at 0 to full across [start], stay full, and
 * fall back to clear across the last [end]. Eased (smoothstep), with several stops, so the fade
 * has no visible bands or corners where it starts.
 */
private fun edgeFadeStops(color: Color, start: Float, end: Float): Array<Pair<Float, Color>> {
    val steps = 16
    val eased = (0..steps).map { i ->
        val t = i / steps.toFloat()
        t to t * t * (3 - 2 * t)
    }
    val rise = eased.map { (t, e) -> start * t to color.copy(alpha = color.alpha * e) }
    val fall = eased.reversed().map { (t, e) -> 1f - end * t to color.copy(alpha = color.alpha * e) }
    return (rise + fall).toTypedArray()
}

/**
 * A soft round patch of the overlay's tint, [radius] from the centre of what it's on, fading
 * out smoothly so it has no edge. Drawn outside the element's own bounds; nothing if [color] is
 * clear.
 */
fun Modifier.wallpaperGlow(color: Color, radius: Dp): Modifier = drawBehind {
    if (color.alpha == 0f) return@drawBehind
    val steps = 8
    val stops = (0..steps).map { i ->
        val t = i / steps.toFloat()
        // Full strength up to a third of the way out, then an eased fade to nothing.
        val fade = ((t - GlowSolid) / (1 - GlowSolid)).coerceIn(0f, 1f)
        val eased = 1 - fade * fade * (3 - 2 * fade)
        t to color.copy(alpha = color.alpha * eased * GlowStrength)
    }.toTypedArray()
    val r = radius.toPx()
    drawCircle(Brush.radialGradient(*stops, center = center, radius = r), radius = r, center = center)
}

private const val GlowSolid = 0.35f
/** A little lighter than the overlay itself, so the glow stays subtle. */
private const val GlowStrength = 0.75f
