package website.sessions.core.fonts

import org.brotli.dec.BrotliInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/**
 * Turns a WOFF2 file back into the TrueType/OpenType font it packs
 * (W3C WOFF2 §5), since Android's font stack reads neither WOFF nor WOFF2 and
 * every Sessions brand font is served as WOFF2. Undoes the Brotli
 * compression and the `glyf`/`loca` and `hmtx` transforms. Font collections
 * aren't supported. Throws [IllegalArgumentException] on a malformed file.
 */
internal object Woff2 {
    private const val SIGNATURE = 0x774F4632 // 'wOF2'
    private const val TTCF = 0x74746366

    private val KNOWN_TAGS = listOf(
        "cmap", "head", "hhea", "hmtx", "maxp", "name", "OS/2", "post", "cvt ", "fpgm", "glyf", "loca", "prep",
        "CFF ", "VORG", "EBDT", "EBLC", "gasp", "hdmx", "kern", "LTSH", "PCLT", "VDMX", "vhea", "vmtx", "BASE",
        "GDEF", "GPOS", "GSUB", "EBSC", "JSTF", "MATH", "CBDT", "CBLC", "COLR", "CPAL", "SVG ", "sbix", "acnt",
        "avar", "bdat", "bloc", "bsln", "cvar", "fdsc", "feat", "fmtx", "fvar", "gvar", "hsty", "just", "lcar",
        "mort", "morx", "opbd", "prop", "trak", "Zapf", "Silf", "Glat", "Gloc", "Feat", "Sill",
    ).map(::tagOf)

    private val GLYF = tagOf("glyf")
    private val LOCA = tagOf("loca")
    private val HMTX = tagOf("hmtx")
    private val HHEA = tagOf("hhea")
    private val HEAD = tagOf("head")

    /** `head.indexToLocFormat`'s offset in the table. */
    private const val HEAD_INDEX_TO_LOC_FORMAT = 50

    /** The furthest a short `loca` entry (an offset over 2 in 16 bits) can point. */
    private const val MAX_SHORT_LOCA_OFFSET = 0x1FFFE

    /**
     * The most a font unpacks to. The 4 MB cap on the file doesn't bound this:
     * Brotli's whole point is that a small file can unpack to a big one.
     */
    const val MAX_UNPACKED_BYTES = 32 * 1024 * 1024

    private fun tagOf(name: String): Int =
        (name[0].code shl 24) or (name[1].code shl 16) or (name[2].code shl 8) or name[3].code

    private class Entry(val tag: Int, val transform: Int, val origLength: Int, val length: Int) {
        val transformed: Boolean
            get() = if (tag == GLYF || tag == LOCA) transform == 0 else transform != 0
        var data: ByteArray = ByteArray(0)
    }

    fun isWoff2(bytes: ByteArray): Boolean =
        bytes.size >= 4 && ByteBuffer.wrap(bytes, 0, 4).int == SIGNATURE

    /**
     * Interruptible, so a cancelled load stops here too ([InterruptedException]).
     * A font that unpacks past [maxUnpacked] is refused as malformed.
     */
    fun decode(bytes: ByteArray, maxUnpacked: Int = MAX_UNPACKED_BYTES): ByteArray {
        val input = ByteBuffer.wrap(bytes)
        require(input.int == SIGNATURE) { "Not WOFF2" }
        val flavor = input.int
        require(flavor != TTCF) { "WOFF2 collections aren't supported" }
        input.int // length
        val numTables = input.short.toInt() and 0xFFFF
        input.short // reserved
        input.int // totalSfntSize
        val compressedSize = input.int
        input.position(48)

        val entries = List(numTables) {
            val flags = input.get().toInt() and 0xFF
            val tagIndex = flags and 0x3F
            val tag = if (tagIndex == 63) input.int else KNOWN_TAGS[tagIndex]
            val transform = (flags shr 6) and 3
            val origLength = base128(input)
            val entryTransformed = if (tag == GLYF || tag == LOCA) transform == 0 else transform != 0
            val length = if (entryTransformed) base128(input) else origLength
            Entry(tag, transform, origLength, length)
        }

        require(compressedSize in 0..input.remaining()) { "Truncated WOFF2" }
        val compressed = ByteArrayInputStream(bytes, input.position(), compressedSize)
        val tables = ByteArrayOutputStream().also { unpacked ->
            val fits = BrotliInputStream(compressed).use { it.copyAtMost(unpacked, maxUnpacked.toLong()) }
            require(fits) { "Unpacks past $maxUnpacked bytes" }
        }.toByteArray()
        var offset = 0
        entries.forEach { entry ->
            require(offset + entry.length <= tables.size) { "Truncated table data" }
            entry.data = tables.copyOfRange(offset, offset + entry.length)
            offset += entry.length
        }

        val byTag = entries.associateBy { it.tag }
        val glyf = byTag[GLYF]
        val loca = byTag[LOCA]
        var xMins: ShortArray? = null
        if (glyf != null && glyf.transformed) {
            requireNotNull(loca) { "glyf without loca" }
            val rebuilt = GlyfReconstruction(glyf.data, maxUnpacked)
            glyf.data = rebuilt.glyf
            loca.data = rebuilt.loca
            xMins = rebuilt.xMins
            // Rebuilt glyphs can outgrow what the font's short loca can address.
            if (rebuilt.longLoca) {
                val head = requireNotNull(byTag[HEAD]) { "glyf without head" }
                require(head.data.size >= HEAD_INDEX_TO_LOC_FORMAT + 2) { "Truncated head" }
                ByteBuffer.wrap(head.data).putShort(HEAD_INDEX_TO_LOC_FORMAT, 1)
            }
        }
        byTag[HMTX]?.takeIf { it.transformed }?.let { hmtx ->
            val numHMetrics = ByteBuffer.wrap(requireNotNull(byTag[HHEA]).data, 34, 2).short.toInt() and 0xFFFF
            hmtx.data = reconstructHmtx(hmtx.data, numHMetrics, requireNotNull(xMins) { "hmtx transform needs glyf" })
        }
        return assemble(flavor, entries)
    }

    private fun base128(input: ByteBuffer): Int {
        var accumulator = 0L
        repeat(5) { i ->
            val byte = input.get().toInt() and 0xFF
            require(!(i == 0 && byte == 0x80)) { "Bad UIntBase128" }
            accumulator = (accumulator shl 7) or (byte and 0x7F).toLong()
            require(accumulator <= 0xFFFFFFFFL) { "Bad UIntBase128" }
            if (byte and 0x80 == 0) return accumulator.toInt()
        }
        throw IllegalArgumentException("Bad UIntBase128")
    }

    private fun read255(input: ByteBuffer): Int {
        val code = input.get().toInt() and 0xFF
        return when (code) {
            253 -> input.short.toInt() and 0xFFFF
            255 -> (input.get().toInt() and 0xFF) + 253
            254 -> (input.get().toInt() and 0xFF) + 506
            else -> code
        }
    }

    /** The transformed `glyf` stream back to plain `glyf` and `loca` (WOFF2 §5.1). */
    internal class GlyfReconstruction(data: ByteArray, maxUnpacked: Int) {
        val glyf: ByteArray
        val loca: ByteArray
        val xMins: ShortArray

        /** True when `loca` is written long, whichever format the font came in. */
        val longLoca: Boolean

        init {
            val header = ByteBuffer.wrap(data)
            header.short // reserved
            val optionFlags = header.short.toInt() and 0xFFFF
            val numGlyphs = header.short.toInt() and 0xFFFF
            val indexFormat = header.short.toInt() and 0xFFFF
            val sizes = IntArray(7) { header.int }
            var position = header.position()
            fun stream(size: Int): ByteBuffer {
                require(position + size <= data.size) { "Truncated glyf stream" }
                return ByteBuffer.wrap(data, position, size).slice().also { position += size }
            }
            val nContours = stream(sizes[0])
            val nPoints = stream(sizes[1])
            val flags = stream(sizes[2])
            val glyphs = stream(sizes[3])
            val composites = stream(sizes[4])
            val bboxAll = stream(sizes[5])
            val instructions = stream(sizes[6])
            val bitmapSize = 4 * ((numGlyphs + 31) / 32)
            val bboxBitmap = ByteArray(bitmapSize).also { bboxAll.get(it) }
            val bboxes = bboxAll.slice()
            val overlap = if (optionFlags and 1 != 0) stream((numGlyphs + 7) / 8) else null

            val out = ByteArrayOutputStream()
            val offsets = IntArray(numGlyphs + 1)
            xMins = ShortArray(numGlyphs)
            for (glyph in 0 until numGlyphs) {
                if (Thread.interrupted()) throw InterruptedException()
                require(out.size() <= maxUnpacked) { "Unpacks past $maxUnpacked bytes" }
                offsets[glyph] = out.size()
                val contours = nContours.short.toInt()
                val hasBbox = (bboxBitmap[glyph shr 3].toInt() shr (7 - (glyph and 7))) and 1 != 0
                val glyphBytes = ByteArrayOutputStream()
                when {
                    contours == 0 -> require(!hasBbox) { "Empty glyph with a bbox" }
                    contours == -1 -> {
                        require(hasBbox) { "Composite glyph without a bbox" }
                        val box = ShortArray(4) { bboxes.short }
                        xMins[glyph] = box[0]
                        val component = ByteArrayOutputStream()
                        var haveInstructions = false
                        do {
                            val componentFlags = composites.short.toInt() and 0xFFFF
                            haveInstructions = haveInstructions || componentFlags and 0x0100 != 0
                            var size = 2 // glyph index
                            size += if (componentFlags and 0x0001 != 0) 4 else 2
                            size += when {
                                componentFlags and 0x0008 != 0 -> 2
                                componentFlags and 0x0040 != 0 -> 4
                                componentFlags and 0x0080 != 0 -> 8
                                else -> 0
                            }
                            component.writeShort(componentFlags)
                            component.write(ByteArray(size).also { composites.get(it) })
                        } while (componentFlags and 0x0020 != 0)
                        glyphBytes.writeShort(-1)
                        box.forEach { glyphBytes.writeShort(it.toInt()) }
                        glyphBytes.write(component.toByteArray())
                        if (haveInstructions) {
                            val length = read255(glyphs)
                            glyphBytes.writeShort(length)
                            glyphBytes.write(ByteArray(length).also { instructions.get(it) })
                        }
                    }
                    else -> {
                        require(contours > 0) { "Bad contour count" }
                        val ends = IntArray(contours)
                        var total = 0
                        for (c in 0 until contours) {
                            total += read255(nPoints)
                            // One flag a point: never allocate for points the file can't hold.
                            require(total <= flags.remaining()) { "More points than flags" }
                            ends[c] = total - 1
                        }
                        val xs = IntArray(total)
                        val ys = IntArray(total)
                        val onCurve = BooleanArray(total)
                        var x = 0
                        var y = 0
                        for (p in 0 until total) {
                            val flag = flags.get().toInt() and 0xFF
                            onCurve[p] = flag shr 7 == 0
                            val f = flag and 0x7F
                            fun b() = glyphs.get().toInt() and 0xFF
                            fun sign(bit: Int, value: Int) = if (bit and 1 != 0) value else -value
                            val dx: Int
                            val dy: Int
                            when {
                                f < 10 -> { dx = 0; dy = sign(f, ((f and 14) shl 7) + b()) }
                                f < 20 -> { dx = sign(f, (((f - 10) and 14) shl 7) + b()); dy = 0 }
                                f < 84 -> {
                                    val b0 = f - 20
                                    val b1 = b()
                                    dx = sign(f, 1 + (b0 and 0x30) + (b1 shr 4))
                                    dy = sign(f shr 1, 1 + ((b0 and 0x0C) shl 2) + (b1 and 0x0F))
                                }
                                f < 120 -> {
                                    val b0 = f - 84
                                    dx = sign(f, 1 + ((b0 / 12) shl 8) + b())
                                    dy = sign(f shr 1, 1 + (((b0 % 12) shr 2) shl 8) + b())
                                }
                                f < 124 -> {
                                    val b0 = b()
                                    val b1 = b()
                                    val b2 = b()
                                    dx = sign(f, (b0 shl 4) + (b1 shr 4))
                                    dy = sign(f shr 1, ((b1 and 0x0F) shl 8) + b2)
                                }
                                else -> {
                                    val b0 = b()
                                    val b1 = b()
                                    val b2 = b()
                                    val b3 = b()
                                    dx = sign(f, (b0 shl 8) + b1)
                                    dy = sign(f shr 1, (b2 shl 8) + b3)
                                }
                            }
                            x += dx
                            y += dy
                            xs[p] = x
                            ys[p] = y
                        }
                        val instructionLength = read255(glyphs)
                        val box = if (hasBbox) {
                            ShortArray(4) { bboxes.short }
                        } else if (total == 0) {
                            ShortArray(4)
                        } else {
                            shortArrayOf(
                                xs.min().toShort(), ys.min().toShort(), xs.max().toShort(), ys.max().toShort(),
                            )
                        }
                        xMins[glyph] = box[0]
                        glyphBytes.writeShort(contours)
                        box.forEach { glyphBytes.writeShort(it.toInt()) }
                        ends.forEach { glyphBytes.writeShort(it) }
                        glyphBytes.writeShort(instructionLength)
                        glyphBytes.write(ByteArray(instructionLength).also { instructions.get(it) })
                        val overlapsSimple = overlap != null &&
                            (overlap.get(glyph shr 3).toInt() shr (7 - (glyph and 7))) and 1 != 0
                        val xBytes = ByteArrayOutputStream()
                        val yBytes = ByteArrayOutputStream()
                        var lastX = 0
                        var lastY = 0
                        for (p in 0 until total) {
                            var pointFlag = if (onCurve[p]) 0x01 else 0
                            if (p == 0 && overlapsSimple) pointFlag = pointFlag or 0x40
                            val dx = xs[p] - lastX
                            val dy = ys[p] - lastY
                            lastX = xs[p]
                            lastY = ys[p]
                            when {
                                dx == 0 -> pointFlag = pointFlag or 0x10
                                dx in -255..255 -> {
                                    pointFlag = pointFlag or 0x02 or (if (dx > 0) 0x10 else 0)
                                    xBytes.write(kotlin.math.abs(dx))
                                }
                                else -> xBytes.writeShort(dx)
                            }
                            when {
                                dy == 0 -> pointFlag = pointFlag or 0x20
                                dy in -255..255 -> {
                                    pointFlag = pointFlag or 0x04 or (if (dy > 0) 0x20 else 0)
                                    yBytes.write(kotlin.math.abs(dy))
                                }
                                else -> yBytes.writeShort(dy)
                            }
                            glyphBytes.write(pointFlag)
                        }
                        glyphBytes.write(xBytes.toByteArray())
                        glyphBytes.write(yBytes.toByteArray())
                    }
                }
                out.write(glyphBytes.toByteArray())
                // Each glyph on a 4-byte boundary, which either loca format can address.
                while (out.size() % 4 != 0) out.write(0)
            }
            offsets[numGlyphs] = out.size()
            glyf = out.toByteArray()
            longLoca = indexFormat != 0 || out.size() > MAX_SHORT_LOCA_OFFSET
            val locaOut = ByteArrayOutputStream()
            offsets.forEach { if (longLoca) locaOut.writeInt(it) else locaOut.writeShort(it / 2) }
            loca = locaOut.toByteArray()
        }
    }

    /** The transformed `hmtx` back to plain (WOFF2 §5.4): left side bearings from each glyph's xMin. */
    private fun reconstructHmtx(data: ByteArray, numHMetrics: Int, xMins: ShortArray): ByteArray {
        val input = ByteBuffer.wrap(data)
        val flags = input.get().toInt() and 0xFF
        val numGlyphs = xMins.size
        val advances = IntArray(numHMetrics) { input.short.toInt() and 0xFFFF }
        val proportional = ShortArray(numHMetrics) { i -> if (flags and 1 == 0) input.short else xMins[i] }
        val monospaced = ShortArray(numGlyphs - numHMetrics) { i ->
            if (flags and 2 == 0) input.short else xMins[numHMetrics + i]
        }
        val out = ByteArrayOutputStream()
        for (i in 0 until numHMetrics) {
            out.writeShort(advances[i])
            out.writeShort(proportional[i].toInt())
        }
        monospaced.forEach { out.writeShort(it.toInt()) }
        return out.toByteArray()
    }

    /** The sfnt: the offset table, the table records in tag order, and the tables, each 4-byte aligned. */
    private fun assemble(flavor: Int, entries: List<Entry>): ByteArray {
        val sorted = entries.sortedBy { it.tag.toLong() and 0xFFFFFFFFL }
        val numTables = sorted.size
        var entrySelector = 0
        while ((1 shl (entrySelector + 1)) <= numTables) entrySelector++
        val searchRange = (1 shl entrySelector) * 16
        val headerSize = 12 + 16 * numTables
        var offset = headerSize
        val offsets = sorted.map { entry -> offset.also { offset += (entry.data.size + 3) and 3.inv() } }
        val font = ByteBuffer.allocate(offset)
        font.putInt(flavor)
        font.putShort(numTables.toShort())
        font.putShort(searchRange.toShort())
        font.putShort(entrySelector.toShort())
        font.putShort((numTables * 16 - searchRange).toShort())
        var headOffset = -1
        sorted.forEachIndexed { i, entry ->
            if (entry.tag == HEAD && entry.data.size >= 12) {
                // checkSumAdjustment is recomputed below.
                ByteBuffer.wrap(entry.data).putInt(8, 0)
                headOffset = offsets[i]
            }
            font.putInt(entry.tag)
            font.putInt(checksum(entry.data))
            font.putInt(offsets[i])
            font.putInt(entry.data.size)
        }
        sorted.forEachIndexed { i, entry ->
            font.position(offsets[i])
            font.put(entry.data)
        }
        val bytes = font.array()
        if (headOffset >= 0) {
            ByteBuffer.wrap(bytes).putInt(headOffset + 8, (0xB1B0AFBAL - (checksum(bytes).toLong() and 0xFFFFFFFFL)).toInt())
        }
        return bytes
    }

    private fun checksum(data: ByteArray): Int {
        var sum = 0
        var i = 0
        while (i < data.size) {
            var word = 0
            for (j in 0 until 4) {
                word = (word shl 8) or (if (i + j < data.size) data[i + j].toInt() and 0xFF else 0)
            }
            sum += word
            i += 4
        }
        return sum
    }

    private fun ByteArrayOutputStream.writeShort(value: Int) {
        write((value shr 8) and 0xFF)
        write(value and 0xFF)
    }

    private fun ByteArrayOutputStream.writeInt(value: Int) {
        writeShort(value shr 16)
        writeShort(value)
    }
}
