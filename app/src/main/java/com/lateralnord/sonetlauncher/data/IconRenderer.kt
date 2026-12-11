package com.lateralnord.sonetlauncher.data

import androidx.core.graphics.drawable.toDrawable
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.InsetDrawable
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.graphics.Rect
import android.graphics.RectF
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.abs
import kotlin.math.max

/**
 * Renders every app icon as a one-color glyph without a background: only its alpha matters,
 * and it's tinted to match the text when drawn.
 * 1. The app's monochrome layer (Android 13 "themed icon"), as is.
 * 2. Otherwise the foreground layer of its adaptive icon, flattened into a silhouette. Parts
 *    of it in the background's colour (meant to look like holes, like a camera's lens) become
 *    holes, and soft grey shadows are left out.
 * 3. Otherwise (old, single-image icons) the icon with its dominant background color
 *    knocked out, so what's left is the logo's outline and details.
 * Each glyph is then trimmed and scaled to the same size.
 *
 * [renderColored] draws the whole icon in its own colours instead, in the system's icon shape.
 */
object IconRenderer {
    // Apps draw their glyphs at very different sizes within the icon, so each one is trimmed
    // to its visible pixels and scaled so its longer side is this fraction of the icon size.
    private const val GLYPH_FILL = 0.85f
    // An old, single-image icon fills the middle of its white shape: inset this much on each
    // side of the adaptive layer, it fits the layer's 66-unit safe zone (of 108).
    private const val LEGACY_INSET = 0.19f
    private const val ALPHA_THRESHOLD = 48 // drops faint shadows
    private const val BACKGROUND_TOLERANCE = 96f // color distance at which a pixel is fully "logo"
    // Foreground pixels this close to a plain background's colour are holes, fading in over
    // the next HOLE_FADE (colour distance, per channel).
    private const val HOLE_TOLERANCE = 24
    private const val HOLE_FADE = 32f
    // A hole is round (a lens) when its width/height and its area/bounding ellipse fall in this
    // range, and it covers at least LENS_MIN_SHARE of the layer. Its dot is LENS_DOT_SHARE of
    // its width, as in Material's camera glyph.
    private val LENS_ROUND_RANGE = 0.85f..1.18f
    private const val LENS_MIN_SHARE = 0.002f
    private const val LENS_DOT_SHARE = 0.64f
    // A background is one plain colour when this share of it is within SOLID_TOLERANCE of it.
    private const val SOLID_SHARE = 0.9f
    private const val SOLID_TOLERANCE = 12
    // Shadows: grey, darker than this in every channel, and less opaque than this.
    private const val SHADOW_MAX_ALPHA = 128
    private const val SHADOW_MAX_CHANNEL = 200
    // ...and its channels within this of each other.
    private const val SHADOW_MAX_SPREAD = 24

    fun render(icon: Drawable, px: Int): Bitmap {
        val source = if (icon is AdaptiveIconDrawable) {
            icon.monochrome?.let { return normalize(drawLayer(it, px * 2), px) }
            icon.foreground?.let { foreground ->
                val background = icon.background?.let { solidColor(drawLayer(it, px * 2)) }
                foregroundGlyph(drawLayer(foreground, px * 2), background)
            }
        } else null
        return normalize(source ?: knockOutBackground(icon.toBitmap(px * 2, px * 2)), px)
    }

    /**
     * The whole icon in its own colours, as the system draws it: an adaptive icon's background
     * and foreground, cut to the system's icon shape ([AdaptiveIconDrawable.getIconMask], which
     * follows the device's icon shape setting where it has one). Old, single-image icons go
     * on a white background in that shape, as the Pixel launcher shows them.
     */
    fun renderColored(icon: Drawable, px: Int): Bitmap {
        val adaptive = icon as? AdaptiveIconDrawable
            ?: AdaptiveIconDrawable(Color.WHITE.toDrawable(), InsetDrawable(icon, LEGACY_INSET))
        return adaptive.toBitmap(px, px)
    }

    /**
     * Identifies the system's icon shape, so icons drawn in an old shape aren't reused after it
     * changes: a hash of the mask drawn small.
     */
    fun shapeKey(): Int {
        val size = 32
        val mask = AdaptiveIconDrawable(Color.BLACK.toDrawable(), Color.BLACK.toDrawable()).toBitmap(size, size)
        val pixels = IntArray(size * size).also { mask.getPixels(it, 0, size, 0, 0, size, size) }
        return pixels.contentHashCode()
    }

    /**
     * The part of an adaptive icon layer that's ever shown: the middle 72 of its 108 units (the
     * rest is margin for the system's motion effects).
     */
    private fun viewport(layer: Bitmap): Bitmap {
        val inset = layer.width / 6
        return Bitmap.createBitmap(layer, inset, inset, layer.width - 2 * inset, layer.height - 2 * inset)
    }

    /** The most common opaque colour in [source] (in coarse buckets), or null if none. */
    private fun dominantColor(source: Bitmap): Int? {
        val w = source.width
        val pixels = IntArray(w * source.height).also { source.getPixels(it, 0, w, 0, 0, w, source.height) }
        val counts = IntArray(4096)
        for (color in pixels) {
            if (color ushr 24 > 200) counts[(color shr 12 and 0xF00) or (color shr 8 and 0xF0) or (color shr 4 and 0xF)]++
        }
        val bucket = counts.indices.maxBy { counts[it] }
        if (counts[bucket] == 0) return null
        // The bucket's colour, from the middle of its range.
        return (0xFF shl 24) or (bucket and 0xF00 shl 12) or (bucket and 0xF0 shl 8) or (bucket and 0xF shl 4) or 0x080808
    }

    /** Draws a whole adaptive icon layer into a [size]-square bitmap. */
    private fun drawLayer(layer: Drawable, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        layer.setBounds(0, 0, size, size)
        layer.draw(Canvas(bitmap))
        return bitmap
    }

    /** Crops [source] to its visible pixels and centers that, scaled to fit, in a [px] square. */
    private fun normalize(source: Bitmap, px: Int): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h).also { source.getPixels(it, 0, w, 0, 0, w, h) }
        var left = w; var top = h; var right = -1; var bottom = -1
        for (y in 0 until h) for (x in 0 until w) {
            if (pixels[y * w + x] ushr 24 > ALPHA_THRESHOLD) {
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                if (y > bottom) bottom = y
            }
        }
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        if (right < 0) return out // nothing visible
        val glyph = Rect(left, top, right + 1, bottom + 1)
        val scale = px * GLYPH_FILL / max(glyph.width(), glyph.height())
        val dw = glyph.width() * scale
        val dh = glyph.height() * scale
        val dest = RectF((px - dw) / 2, (px - dh) / 2, (px + dw) / 2, (px + dh) / 2)
        Canvas(out).drawBitmap(source, glyph, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /**
     * An adaptive icon's [foreground] as a glyph: its visible pixels, except soft grey shadows
     * and, if the icon has a plain [background] colour, the parts in that colour (which look
     * like holes on the real icon), fading in with colour distance so their edges stay smooth.
     * Round holes get a dot inside, so a camera's lens reads as a lens.
     */
    private fun foregroundGlyph(foreground: Bitmap, background: Int?): Bitmap {
        val glyph = mapPixels(foreground) { color ->
            val alpha = color ushr 24
            when {
                alpha <= ALPHA_THRESHOLD || isShadow(color) -> 0
                background == null -> alpha
                else -> {
                    val distance = channelDistance(color, background)
                    val keep = ((distance - HOLE_TOLERANCE) / HOLE_FADE).coerceIn(0f, 1f)
                    (alpha * keep).toInt().takeIf { it > ALPHA_THRESHOLD } ?: 0
                }
            }
        }
        return if (background == null) glyph else withLensDots(glyph, foreground)
    }

    /**
     * Puts a dot, [LENS_DOT_SHARE] of the hole's width, in the middle of every round hole that
     * [foregroundGlyph] cut into [glyph] (where [foreground] was visible but the glyph isn't).
     */
    private fun withLensDots(glyph: Bitmap, foreground: Bitmap): Bitmap {
        val w = glyph.width
        val h = glyph.height
        val out = IntArray(w * h).also { glyph.getPixels(it, 0, w, 0, 0, w, h) }
        val shown = IntArray(w * h).also { foreground.getPixels(it, 0, w, 0, 0, w, h) }
        val hole = BooleanArray(w * h) { shown[it] ushr 24 > ALPHA_THRESHOLD && out[it] ushr 24 <= ALPHA_THRESHOLD }
        val seen = BooleanArray(w * h)
        val stack = IntArray(w * h)
        for (start in hole.indices) {
            if (!hole[start] || seen[start]) continue
            // Gather this hole's pixels.
            var size = 0
            var top = 0
            var sumX = 0L; var sumY = 0L
            var left = w; var right = -1; var upper = h; var lower = -1
            stack[top++] = start; seen[start] = true
            while (top > 0) {
                val i = stack[--top]
                val x = i % w
                val y = i / w
                size++; sumX += x; sumY += y
                if (x < left) left = x
                if (x > right) right = x
                if (y < upper) upper = y
                if (y > lower) lower = y
                for (n in intArrayOf(if (x > 0) i - 1 else -1, if (x < w - 1) i + 1 else -1, i - w, i + w)) {
                    if (n in hole.indices && hole[n] && !seen[n]) { seen[n] = true; stack[top++] = n }
                }
            }
            val holeW = right - left + 1
            val holeH = lower - upper + 1
            if (size < w * h * LENS_MIN_SHARE) continue
            val aspect = holeW.toFloat() / holeH
            val roundness = size / (Math.PI.toFloat() * holeW * holeH / 4)
            if (aspect !in LENS_ROUND_RANGE || roundness !in LENS_ROUND_RANGE) continue
            // A soft-edged dot at the hole's centre.
            val cx = sumX.toFloat() / size
            val cy = sumY.toFloat() / size
            val radius = (holeW + holeH) / 4f * LENS_DOT_SHARE
            for (y in upper..lower) for (x in left..right) {
                val d = kotlin.math.hypot(x - cx, y - cy)
                val cover = (radius - d + 0.5f).coerceIn(0f, 1f)
                val i = y * w + x
                val alpha = maxOf(out[i] ushr 24, (cover * 255).toInt())
                out[i] = (alpha shl 24) or (out[i] and 0xFFFFFF)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /** A see-through grey: a drop shadow (as in older, "long shadow" icons), not part of the logo. */
    private fun isShadow(color: Int): Boolean {
        val r = color shr 16 and 0xFF
        val g = color shr 8 and 0xFF
        val b = color and 0xFF
        return color ushr 24 < SHADOW_MAX_ALPHA &&
            maxOf(r, g, b) < SHADOW_MAX_CHANNEL && maxOf(r, g, b) - minOf(r, g, b) <= SHADOW_MAX_SPREAD
    }

    /** The largest difference between [a] and [b] in any one colour channel. */
    private fun channelDistance(a: Int, b: Int): Int = maxOf(
        abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)),
        abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)),
        abs((a and 0xFF) - (b and 0xFF)),
    )

    /** [layer]'s colour if it's (nearly) all one colour, like most icon backgrounds; else null. */
    private fun solidColor(layer: Bitmap): Int? {
        val shown = viewport(layer)
        val w = shown.width
        val pixels = IntArray(w * shown.height).also { shown.getPixels(it, 0, w, 0, 0, w, shown.height) }
        val first = pixels.firstOrNull { it ushr 24 > 200 } ?: return null
        val same = pixels.count { it ushr 24 > 200 && channelDistance(it, first) <= SOLID_TOLERANCE }
        return first.takeIf { same >= pixels.size * SOLID_SHARE }
    }

    /** Every visible pixel becomes solid; faint ones (shadows, glows) disappear. */
    private fun silhouette(source: Bitmap): Bitmap = mapPixels(source) { color ->
        if (color ushr 24 > ALPHA_THRESHOLD) color ushr 24 else 0
    }

    /**
     * Treats the most common opaque color as the icon's background and keeps only what differs
     * from it, in white, fading in with color distance so anti-aliased edges stay smooth.
     */
    private fun knockOutBackground(source: Bitmap): Bitmap {
        // Coarse buckets (the top 4 bits of each channel), so gradients count as one color.
        val background = dominantColor(source) ?: return silhouette(source)
        return mapPixels(source) { color ->
            val alpha = color ushr 24
            val distance = maxOf(
                abs((color shr 16 and 0xF0) - (background shr 16 and 0xF0)),
                abs((color shr 8 and 0xF0) - (background shr 8 and 0xF0)),
                abs((color and 0xF0) - (background and 0xF0)),
            )
            (alpha * (distance / BACKGROUND_TOLERANCE).coerceAtMost(1f)).toInt()
                .takeIf { it > ALPHA_THRESHOLD } ?: 0
        }
    }

    /** A white copy of [source] whose alpha is [alphaOf] each pixel. */
    private inline fun mapPixels(source: Bitmap, alphaOf: (Int) -> Int): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h).also { source.getPixels(it, 0, w, 0, 0, w, h) }
        for (i in pixels.indices) pixels[i] = (alphaOf(pixels[i]) shl 24) or 0xFFFFFF
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
