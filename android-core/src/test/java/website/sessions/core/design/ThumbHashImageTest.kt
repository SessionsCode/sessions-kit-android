package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbHashImageTest {
    /** A photo's hash, from thumbhash's own demo. */
    private val landscape = "1QcSHQRnh493V4dIh4eXh1h4kJUI"

    @Test
    fun decodesTheWholePictureAtMostThirtyTwoPixelsLong() {
        val pixels = ThumbHashImage.decode(landscape)!!
        assertEquals(32, maxOf(pixels.width, pixels.height))
        assertTrue(minOf(pixels.width, pixels.height) > 0)
        assertEquals(pixels.width * pixels.height, pixels.argb.size)
        // Opaque: the hash carries no alpha.
        assertTrue(pixels.argb.all { (it ushr 24) == 0xFF })
    }

    @Test
    fun averagesToTheHashsOwnAverageColour() {
        val pixels = ThumbHashImage.decode(landscape)!!
        val bytes = java.util.Base64.getDecoder().decode(landscape)
        val average = ThumbHash.averageColor(bytes)!!
        fun mean(shift: Int) = pixels.argb.map { ((it shr shift) and 0xFF) / 255.0 }.average()
        assertEquals(average.red.toDouble(), mean(16), 0.06)
        assertEquals(average.green.toDouble(), mean(8), 0.06)
        assertEquals(average.blue.toDouble(), mean(0), 0.06)
    }

    @Test
    fun aHashCutShortIsNoPicture() {
        // Its AC terms run past the end: never a half-read picture.
        assertNull(ThumbHashImage.decode("1QcSHQRnh493V4dI"))
    }

    @Test
    fun noHashIsNoPicture() {
        assertNull(ThumbHashImage.decode("AAAAAAA="))
        assertNull(ThumbHashImage.decode("not base64!"))
        assertNull(ThumbHashImage.decode(byteArrayOf(1, 2)))
    }
}
