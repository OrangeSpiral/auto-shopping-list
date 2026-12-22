package com.autoshoplist.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteBackgroundTest {

    private val white = 0xFFFFFFFF.toInt()
    private val red = 0xFFC01020.toInt()
    private val side = 20

    private fun photo(colour: (x: Int, y: Int) -> Int) = IntArray(side * side) { colour(it % side, it / side) }
    private fun IntArray.at(x: Int, y: Int) = this[y * side + x]
    private fun IntArray.alpha(x: Int, y: Int) = at(x, y) ushr 24
    private fun cut(pixels: IntArray) = pixels.copyOf().also { WhiteBackground.remove(it, side, side) }

    @Test
    fun whiteAroundTheProductGoesAndTheProductKeepsItsColours() {
        val result = cut(photo { x, y ->
            when {
                x in 9..10 && y in 9..10 -> white // a white label on the product
                x in 5..14 && y in 5..14 -> red
                else -> white
            }
        })
        assertEquals(0, result.alpha(0, 0))
        assertEquals(0, result.alpha(4, 10))
        assertEquals(red, result.at(5, 5))
        assertEquals(red, result.at(7, 7))
        assertEquals(white, result.at(9, 9))
    }

    @Test
    fun softShadowBecomesSeeThroughBlack() {
        val result = cut(photo { x, _ ->
            val grey = 255 - 2 * x
            0xFF000000.toInt() or (grey shl 16) or (grey shl 8) or grey
        })
        assertEquals(0, result.alpha(0, 10))
        assertEquals(0, result.at(15, 10) and 0xFFFFFF)
        assertTrue(result.alpha(15, 10) in 25..35)
    }

    @Test
    fun paleEdgePixelsAreHalfSeeThrough() {
        val pale = 0xFFFFDCDC.toInt()
        val result = cut(photo { x, _ -> if (x < 8) white else if (x == 8) pale else red })
        assertTrue(result.alpha(8, 10) in 100..150)
        assertEquals(red, result.at(9, 10))
    }

    @Test
    fun photoWithoutWhiteBorderIsLeftAlone() {
        val pixels = photo { x, y -> if (x in 5..14 && y in 5..14) white else red }
        assertArrayEquals(pixels, cut(pixels))
    }

    @Test
    fun alreadySeeThroughPhotoStaysSeeThrough() {
        val result = cut(photo { x, y -> if (x in 5..14 && y in 5..14) red else 0 })
        assertEquals(0, result.alpha(0, 0))
        assertEquals(red, result.at(10, 10))
    }
}
