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
import androidx.compose.ui.graphics.toArgb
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
    /** Text buttons: a more colourful accent tone than [text], the one dialogs use for theirs. */
    val accent: Color,
    /** Notification dots: the palette's contrasting (tertiary) accent, so they stand out from the text. */
    val dot: Color,
    /**
     * Tint over the wallpaper, only with the "Shadow" preference on. It fades out
     * towards the screen's edges: see [WallpaperScrim].
     */
    val scrim: Color,
    /** Soft shadow behind text on the wallpaper, also only with "Shadow" on. */
    val textShadow: Color,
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
            accent = color(android.R.color.system_accent1_600),
            dot = color(android.R.color.system_accent3_600).asDot(),
            // The lightest accent tone, a little more colourful (it's nearly white) and more
            // opaque than before, to match the dark overlay's strength.
            scrim = color(android.R.color.system_accent1_50).saturated(LightScrimSaturation).copy(alpha = LightScrimAlpha),
            textShadow = color(android.R.color.system_accent1_50).copy(alpha = 0.7f),
        )
    } else {
        val text = color(android.R.color.system_accent1_50)
        WallpaperContrast(
            darkText = false,
            text = text,
            accent = color(android.R.color.system_accent1_200),
            dot = color(android.R.color.system_accent3_200).asDot(),
            // The deepest accent tone, made much more colourful for a clear tint (and a touch
            // brighter, since a colour that dark can't show much), with more opacity to keep
            // the overlay as dark overall.
            scrim = color(android.R.color.system_accent1_900)
                .saturated(DarkScrimSaturation, brightness = DarkScrimBrightness)
                .copy(alpha = DarkScrimAlpha),
            textShadow = color(android.R.color.system_accent1_900).copy(alpha = 0.7f),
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

/**
 * Whether dark text suits the wallpaper: if Android says so, or if all its main colours are
 * light anyway. Android's own hint is cautious (it judges the whole image, and a few dark areas
 * are enough to withhold it), so it misses many light wallpapers, even some plain light colours.
 */
private fun WallpaperColors?.supportsDarkText(): Boolean {
    if (this == null) return false
    if (colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0) return true
    val main = listOfNotNull(primaryColor, secondaryColor, tertiaryColor)
    return main.all { it.luminance() >= LightColorLuminance }
}

/**
 * How light (relative luminance, 0 to 1) each of a wallpaper's main colours must be for dark
 * text. Well above where dark and light text contrast equally (about 0.18), since a main colour
 * is only an average: a vivid mid-tone (a bright green is about 0.43) can still have dark areas
 * where light text reads better, but a pale colour like beige (about 0.66) has hardly any.
 */
private const val LightColorLuminance = 0.55f

/**
 * The "Shadow" tint: strongest in the middle and fading smoothly to nothing at every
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
/**
 * How much more colourful and brighter the dark overlay is than the deepest accent tone, and
 * how opaque.
 */
private const val DarkScrimSaturation = 3f
private const val DarkScrimBrightness = 1.4f
private const val DarkScrimAlpha = 0.72f

/** How much more colourful the light overlay is than the lightest accent tone, and how opaque. */
private const val LightScrimSaturation = 2f
private const val LightScrimAlpha = 0.72f

/**
 * This colour with its saturation multiplied by [factor] and its brightness by [brightness]
 * (each up to full), keeping its hue.
 */
private fun Color.saturated(factor: Float, brightness: Float = 1f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[1] = (hsv[1] * factor).coerceAtMost(1f)
    hsv[2] = (hsv[2] * brightness).coerceAtMost(1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** A tertiary accent tone as a notification dot: more colourful, as the palette's are muted. */
internal fun Color.asDot(): Color = saturated(DotSaturation, DotBrightness)

private const val DotSaturation = 1.8f
private const val DotBrightness = 1.1f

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
