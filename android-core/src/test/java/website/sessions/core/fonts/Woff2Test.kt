package website.sessions.core.fonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

class Woff2Test {
    /** A decoded sfnt's tables by tag. */
    private fun tables(font: ByteArray): Map<String, ByteArray> {
        val input = ByteBuffer.wrap(font)
        val count = input.getShort(4).toInt() and 0xFFFF
        return (0 until count).associate { i ->
            val record = 12 + i * 16
            val tag = String(font, record, 4, Charsets.ISO_8859_1)
            val offset = input.getInt(record + 8)
            val length = input.getInt(record + 12)
            assertTrue("$tag runs off the file", offset + length <= font.size)
            assertEquals("$tag isn't 4-byte aligned", 0, offset % 4)
            tag to font.copyOfRange(offset, offset + length)
        }
    }

    private fun sum(bytes: ByteArray): Int {
        var sum = 0
        var i = 0
        while (i < bytes.size) {
            var word = 0
            for (j in 0 until 4) word = (word shl 8) or (if (i + j < bytes.size) bytes[i + j].toInt() and 0xFF else 0)
            sum += word
            i += 4
        }
        return sum
    }

    private fun locaFormat(tables: Map<String, ByteArray>) = ByteBuffer.wrap(tables.getValue("head")).getShort(50).toInt()

    /** Every `loca` offset, in bytes: in order, and ending exactly at the end of `glyf`. */
    private fun assertLocaAddressesGlyf(tables: Map<String, ByteArray>, numGlyphs: Int) {
        val loca = ByteBuffer.wrap(tables.getValue("loca"))
        val long = locaFormat(tables) == 1
        assertEquals((numGlyphs + 1) * (if (long) 4 else 2), loca.capacity())
        var previous = 0
        for (i in 0..numGlyphs) {
            val offset = if (long) loca.getInt(i * 4) else (loca.getShort(i * 2).toInt() and 0xFFFF) * 2
            assertTrue("loca[$i] goes backwards", offset >= previous)
            previous = offset
        }
        assertEquals(tables.getValue("glyf").size, previous)
    }

    /** The whole file's checksum (the point of `checkSumAdjustment`), and `head`'s record computed with it zeroed. */
    private fun assertChecksums(font: ByteArray) {
        assertEquals(0xB1B0AFBA.toInt(), sum(font))
        val input = ByteBuffer.wrap(font)
        val count = input.getShort(4).toInt() and 0xFFFF
        for (i in 0 until count) {
            val record = 12 + i * 16
            val tag = String(font, record, 4, Charsets.ISO_8859_1)
            val data = font.copyOfRange(input.getInt(record + 8), input.getInt(record + 8) + input.getInt(record + 12))
            if (tag == "head") ByteBuffer.wrap(data).putInt(8, 0)
            assertEquals("$tag's checksum", sum(data), input.getInt(record + 4))
        }
    }

    @Test
    fun `decodes a real font`() {
        val file = checkNotNull(javaClass.getResourceAsStream("/fonts/arimo-latin-400.woff2")).readBytes()
        assertTrue(Woff2.isWoff2(file))
        val font = Woff2.decode(file)
        val tables = tables(font)
        listOf("cmap", "glyf", "head", "hhea", "hmtx", "loca", "maxp", "name").forEach { assertTrue(it, it in tables) }
        assertEquals(0x5F0F3CF5, ByteBuffer.wrap(tables.getValue("head")).getInt(12))
        val numGlyphs = ByteBuffer.wrap(tables.getValue("maxp")).getShort(4).toInt() and 0xFFFF
        assertTrue(numGlyphs > 100)
        assertLocaAddressesGlyf(tables, numGlyphs)
        assertChecksums(font)
    }

    // A synthetic font from here on: the real fixture is far too small to
    // reach the short loca's limit, and checking in one that does would be big.

    @Test
    fun `glyf that fits keeps the font's short loca`() {
        val font = Woff2.decode(woff2(numGlyphs = 2, pointsPerGlyph = 1000))
        val tables = tables(font)
        assertEquals(0, locaFormat(tables))
        assertLocaAddressesGlyf(tables, 2)
        assertChecksums(font)
    }

    @Test
    fun `glyf past the short loca's reach switches to long loca and patches head`() {
        val font = Woff2.decode(woff2(numGlyphs = 30, pointsPerGlyph = 1000))
        val tables = tables(font)
        assertTrue("the test font must overflow", tables.getValue("glyf").size > 0x1FFFE)
        assertEquals(1, locaFormat(tables))
        assertLocaAddressesGlyf(tables, 30)
        assertChecksums(font)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a font that unpacks past the cap is refused`() {
        Woff2.decode(woff2(numGlyphs = 2, pointsPerGlyph = 1000), maxUnpacked = 1_000)
    }

    /** Past Brotli's own cap check: the rebuilt glyphs outgrow the limit, not the stream. */
    @Test
    fun `glyphs that rebuild past the cap are refused inside the glyph loop`() {
        val failure = runCatching {
            Woff2.GlyfReconstruction(transformedGlyf(numGlyphs = 2, pointsPerGlyph = 1000), maxUnpacked = 1_000)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals("Unpacks past 1000 bytes", failure!!.message)
    }

    @Test
    fun `glyphs within the cap rebuild`() {
        val rebuilt = Woff2.GlyfReconstruction(transformedGlyf(numGlyphs = 2, pointsPerGlyph = 1000), maxUnpacked = 1_000_000)
        assertTrue(rebuilt.glyf.isNotEmpty())
    }

    /** Past the copy's own interrupt check: stops between glyphs, where the rebuild's time goes. */
    @Test(expected = InterruptedException::class)
    fun `an interrupted rebuild stops inside the glyph loop`() {
        val data = transformedGlyf(numGlyphs = 2, pointsPerGlyph = 1000)
        Thread.currentThread().interrupt()
        Woff2.GlyfReconstruction(data, maxUnpacked = 1_000_000)
    }

    @Test
    fun `more points than flags is refused before allocating for them`() {
        val failure = runCatching {
            Woff2.GlyfReconstruction(transformedGlyf(numGlyphs = 1, pointsPerGlyph = 1000, flagBytes = 10), maxUnpacked = 1_000_000)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals("More points than flags", failure!!.message)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a compressed size past the end of the file is refused`() {
        val file = woff2(numGlyphs = 2, pointsPerGlyph = 1000)
        ByteBuffer.wrap(file).putInt(20, Int.MAX_VALUE)
        Woff2.decode(file)
    }

    @Test(expected = InterruptedException::class)
    fun `an interrupted decode stops`() {
        Thread.currentThread().interrupt()
        Woff2.decode(woff2(numGlyphs = 2, pointsPerGlyph = 1000))
    }

    /**
     * A WOFF2 of `head` and a transformed `glyf`/`loca` with a short index
     * format: glyphs of one contour whose every point takes 16 bits a side, so
     * each rebuilds to about 5 bytes a point.
     */
    private fun woff2(numGlyphs: Int, pointsPerGlyph: Int): ByteArray {
        val glyf = transformedGlyf(numGlyphs, pointsPerGlyph)
        val head = ByteArray(54).also { ByteBuffer.wrap(it).putInt(12, 0x5F0F3CF5) }

        val directory = ByteArrayOutputStream().apply {
            write(1) // head, known tag 1, not transformed
            writeBase128(head.size)
            write(10) // glyf, known tag 10, transform 0: transformed
            writeBase128(0) // its original length isn't read back
            writeBase128(glyf.size)
            write(11) // loca, known tag 11, transform 0: rebuilt with glyf
            writeBase128(0)
            writeBase128(0)
        }.toByteArray()
        val compressed = brotliStored(head + glyf)
        return ByteBuffer.allocate(48 + directory.size + compressed.size).apply {
            putInt(0x774F4632)
            putInt(0x00010000)
            putInt(capacity())
            putShort(3)
            putShort(0)
            putInt(0)
            putInt(compressed.size)
            position(48)
            put(directory)
            put(compressed)
        }.array()
    }

    /** The transformed `glyf` stream. [flagBytes] keeps only that many flags, to claim more points than it holds. */
    private fun transformedGlyf(numGlyphs: Int, pointsPerGlyph: Int, flagBytes: Int? = null): ByteArray {
        val nContours = ByteBuffer.allocate(numGlyphs * 2)
        val nPoints = ByteArrayOutputStream()
        val flags = ByteArrayOutputStream()
        val glyphs = ByteArrayOutputStream()
        repeat(numGlyphs) {
            nContours.putShort(1)
            nPoints.write(253)
            nPoints.write(pointsPerGlyph shr 8)
            nPoints.write(pointsPerGlyph and 0xFF)
            repeat(pointsPerGlyph) { point ->
                // Triplet flag 124 + sign bits, back and forth so coordinates stay in range.
                flags.write(if (point % 2 == 0) 127 else 124)
                listOf(0x01, 0x2C, 0x01, 0x2C).forEach(glyphs::write)
            }
            glyphs.write(0) // no instructions
        }
        val bboxBitmap = ByteArray(4 * ((numGlyphs + 31) / 32))
        val flagStream = flags.toByteArray().let { all -> flagBytes?.let { all.copyOf(it) } ?: all }
        val streams = listOf(nContours.array(), nPoints.toByteArray(), flagStream, glyphs.toByteArray(), ByteArray(0), bboxBitmap, ByteArray(0))
        return ByteBuffer.allocate(36 + streams.sumOf { it.size }).apply {
            putShort(0)
            putShort(0)
            putShort(numGlyphs.toShort())
            putShort(0) // short loca
            streams.forEach { putInt(it.size) }
            streams.forEach { put(it) }
        }.array()
    }

    private fun ByteArrayOutputStream.writeBase128(value: Int) {
        var shift = 28
        while (shift > 0 && value shr shift == 0) shift -= 7
        while (shift > 0) {
            write(((value shr shift) and 0x7F) or 0x80)
            shift -= 7
        }
        write(value and 0x7F)
    }

    /** [data] as a Brotli stream of stored (uncompressed) meta-blocks, the only kind that's easy to write by hand. */
    private fun brotliStored(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        var pending = 0
        var pendingBits = 0
        fun bits(value: Int, count: Int) {
            pending = pending or (value shl pendingBits)
            pendingBits += count
            while (pendingBits >= 8) {
                out.write(pending and 0xFF)
                pending = pending ushr 8
                pendingBits -= 8
            }
        }
        fun align() {
            if (pendingBits > 0) bits(0, 8 - pendingBits)
        }
        bits(0, 1) // WBITS = 16
        var offset = 0
        while (offset < data.size) {
            val length = minOf(data.size - offset, 0x10000)
            bits(0, 1) // ISLAST
            bits(0, 2) // MNIBBLES = 4
            bits(length - 1, 16) // MLEN - 1
            bits(1, 1) // ISUNCOMPRESSED
            align()
            out.write(data, offset, length)
            offset += length
        }
        bits(3, 2) // ISLAST, ISLASTEMPTY
        align()
        return out.toByteArray()
    }
}
