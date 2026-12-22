package com.autoshoplist.ui

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import coil3.size.Size
import coil3.transform.Transformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Makes the white background of the stores' photos see-through, so that the card's colour is behind the product. */
object WhiteBackgroundRemover : Transformation() {
    override val cacheKey = "white-background-1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap = withContext(Dispatchers.Default) {
        val width = input.width
        val height = input.height
        val pixels = IntArray(width * height)
        input.getPixels(pixels, 0, width, 0, 0, width, height)
        WhiteBackground.remove(pixels, width, height)
        createBitmap(width, height).apply { setPixels(pixels, 0, width, 0, 0, width, height) }
    }
}

object WhiteBackground {
    /** How far from pure white (0 = white, 255 = black in some channel) still counts as background. */
    private const val WHITE = 6

    /** A shadow is grey, not darker than this, and changes only this little from one pixel to the next. */
    private const val SHADOW_DARKEST = 90
    private const val SHADOW_STEP = 2
    private const val SHADOW_COLOUR = 14

    /** Pixels this close to the background are a mix of white and product; from this darkness on they are all product. */
    private const val EDGE = 2
    private const val EDGE_SOLID = 70

    /**
     * Works on ARGB [pixels] in place. Only white that is connected to the photo's border is removed, so white inside
     * the product stays. Soft shadows on the background become see-through black. A photo without a white border is
     * left as it is.
     */
    fun remove(pixels: IntArray, width: Int, height: Int) {
        for (i in pixels.indices) pixels[i] = onWhite(pixels[i])
        val darkness = IntArray(pixels.size) { 255 - minOf(red(pixels[it]), green(pixels[it]), blue(pixels[it])) }
        val background = findBackground(pixels, darkness, width, height)

        val result = IntArray(pixels.size) { i ->
            val pixel = pixels[i]
            when {
                background[i] -> {
                    val shadow = 255 - (red(pixel) + green(pixel) + blue(pixel)) / 3
                    (shadow - 1).coerceAtLeast(0) shl 24
                }
                darkness[i] < EDGE_SOLID && touchesWhite(i, background, darkness, width, height) ->
                    withoutWhite(pixel, darkness[i] * 255 / EDGE_SOLID)
                else -> pixel
            }
        }
        result.copyInto(pixels)
    }

    private fun findBackground(pixels: IntArray, darkness: IntArray, width: Int, height: Int): BooleanArray {
        val background = BooleanArray(pixels.size)
        val queue = IntArray(pixels.size)
        var count = 0
        fun add(i: Int) {
            background[i] = true
            queue[count++] = i
        }
        fun addIfWhite(i: Int) {
            if (!background[i] && darkness[i] < WHITE) add(i)
        }
        for (x in 0 until width) {
            addIfWhite(x)
            addIfWhite((height - 1) * width + x)
        }
        for (y in 0 until height) {
            addIfWhite(y * width)
            addIfWhite(y * width + width - 1)
        }
        fun spread(from: Int, to: Int) {
            if (background[to]) return
            val dark = darkness[to]
            val shadow = dark < SHADOW_DARKEST && abs(dark - darkness[from]) <= SHADOW_STEP && colourfulness(pixels[to]) <= SHADOW_COLOUR
            if (dark < WHITE || shadow) add(to)
        }
        while (count > 0) {
            val i = queue[--count]
            val x = i % width
            if (x > 0) spread(i, i - 1)
            if (x < width - 1) spread(i, i + 1)
            if (i >= width) spread(i, i - width)
            if (i < pixels.size - width) spread(i, i + width)
        }
        return background
    }

    private fun touchesWhite(i: Int, background: BooleanArray, darkness: IntArray, width: Int, height: Int): Boolean {
        val x = i % width
        val y = i / width
        for (ny in maxOf(0, y - EDGE)..minOf(height - 1, y + EDGE)) {
            for (nx in maxOf(0, x - EDGE)..minOf(width - 1, x + EDGE)) {
                val n = ny * width + nx
                if (background[n] && darkness[n] < WHITE) return true
            }
        }
        return false
    }

    /** The colour that gives [pixel] again when it is laid over white with [alpha]. */
    private fun withoutWhite(pixel: Int, alpha: Int): Int {
        if (alpha == 0) return 0
        fun channel(value: Int) = (255 - (255 - value) * 255 / alpha).coerceIn(0, 255)
        return argb(alpha, channel(red(pixel)), channel(green(pixel)), channel(blue(pixel)))
    }

    private fun onWhite(pixel: Int): Int {
        val alpha = pixel ushr 24
        if (alpha == 255) return pixel
        fun channel(value: Int) = (value * alpha + 255 * (255 - alpha)) / 255
        return argb(255, channel(red(pixel)), channel(green(pixel)), channel(blue(pixel)))
    }

    private fun colourfulness(pixel: Int): Int {
        val r = red(pixel)
        val g = green(pixel)
        val b = blue(pixel)
        return maxOf(r, g, b) - minOf(r, g, b)
    }

    private fun red(pixel: Int) = pixel shr 16 and 0xFF
    private fun green(pixel: Int) = pixel shr 8 and 0xFF
    private fun blue(pixel: Int) = pixel and 0xFF
    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
}
