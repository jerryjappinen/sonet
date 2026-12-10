package com.lateralnord.sonetlauncher.data

import android.graphics.Bitmap
import android.graphics.Canvas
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
 * 2. Otherwise the foreground layer of its adaptive icon, flattened into a silhouette.
 * 3. Otherwise (old, single-image icons) the icon with its dominant background color
 *    knocked out, so what's left is the logo's outline and details.
 * Each glyph is then trimmed and scaled to the same size.
 */
object IconRenderer {
    // Apps draw their glyphs at very different sizes within the icon, so each one is trimmed
    // to its visible pixels and scaled so its longer side is this fraction of the icon size.
    private const val GLYPH_FILL = 0.85f
    private const val ALPHA_THRESHOLD = 48 // drops faint shadows
    private const val BACKGROUND_TOLERANCE = 96f // color distance at which a pixel is fully "logo"

    fun render(icon: Drawable, px: Int): Bitmap {
        val source = if (icon is AdaptiveIconDrawable) {
            icon.monochrome?.let { return normalize(drawLayer(it, px * 2), px) }
            icon.foreground?.let { silhouette(drawLayer(it, px * 2)) }
        } else null
        return normalize(source ?: knockOutBackground(icon.toBitmap(px * 2, px * 2)), px)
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

    /** Every visible pixel becomes solid; faint ones (shadows, glows) disappear. */
    private fun silhouette(source: Bitmap): Bitmap = mapPixels(source) { color ->
        if (color ushr 24 > ALPHA_THRESHOLD) color ushr 24 else 0
    }

    /**
     * Treats the most common opaque color as the icon's background and keeps only what differs
     * from it, fading in with color distance so anti-aliased edges stay smooth.
     */
    private fun knockOutBackground(source: Bitmap): Bitmap {
        val w = source.width
        val pixels = IntArray(w * source.height).also { source.getPixels(it, 0, w, 0, 0, w, source.height) }
        // Coarse buckets (the top 4 bits of each channel), so gradients count as one color.
        val counts = IntArray(4096)
        for (color in pixels) {
            if (color ushr 24 > 200) counts[(color shr 12 and 0xF00) or (color shr 8 and 0xF0) or (color shr 4 and 0xF)]++
        }
        val bucket = counts.indices.maxBy { counts[it] }
        if (counts[bucket] == 0) return silhouette(source)
        val background = (bucket and 0xF00 shl 12) or (bucket and 0xF0 shl 8) or (bucket and 0xF shl 4)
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
