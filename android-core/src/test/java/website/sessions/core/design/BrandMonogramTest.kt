package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [BrandMonogram] reproduces the web's `brandMonogramFill`
 * (the web's brand monogram) byte for byte. The vectors are the web
 * implementation's own output; regenerate them there if the algorithm moves.
 */
class BrandMonogramTest {
    private data class Vector(
        val from: String,
        val to: String?,
        val balance: Double?,
        val angle: Double?,
        val stops: List<BrandMonogram.Stop>,
        val outAngle: Double,
        val ink: String,
    )

    private val golden = listOf(
        Vector("#2a46c9", "#008ea3", 50.0, 135.0, listOf(BrandMonogram.Stop("#2a46c9", 0.0), BrandMonogram.Stop("#156ab6", 0.5), BrandMonogram.Stop("#008296", 1.0)), 135.0, "#ffffff"),
        Vector("#1e1b4b", "#fef08a", 50.0, 135.0, listOf(BrandMonogram.Stop("#7577b0", 0.0), BrandMonogram.Stop("#8e866b", 0.5), BrandMonogram.Stop("#fef08a", 1.0)), 135.0, "#111114"),
        Vector("#f0f9ff", "#0c4a6e", 30.0, 90.0, listOf(BrandMonogram.Stop("#f0f9ff", 0.0), BrandMonogram.Stop("#7ea2b7", 0.3), BrandMonogram.Stop("#4a82a9", 1.0)), 90.0, "#111114"),
        Vector("#3b82f6", "#22c55e", 50.0, 135.0, listOf(BrandMonogram.Stop("#3b82f6", 0.0), BrandMonogram.Stop("#2fa4aa", 0.5), BrandMonogram.Stop("#22c55e", 1.0)), 135.0, "#111114"),
        Vector("#ff8080", "#80ff80", 50.0, 135.0, listOf(BrandMonogram.Stop("#ff8080", 0.0), BrandMonogram.Stop("#c0c080", 0.5), BrandMonogram.Stop("#80ff80", 1.0)), 135.0, "#111114"),
        Vector("#ffffff", "#000000", 50.0, 135.0, listOf(BrandMonogram.Stop("#ffffff", 0.0), BrandMonogram.Stop("#808080", 0.5), BrandMonogram.Stop("#7c7c7c", 1.0)), 135.0, "#111114"),
        Vector("#fde68a", "#a7f3d0", 60.0, 200.0, listOf(BrandMonogram.Stop("#fde68a", 0.0), BrandMonogram.Stop("#d2edad", 0.6), BrandMonogram.Stop("#a7f3d0", 1.0)), 200.0, "#111114"),
        Vector("#c9a227", null, 50.0, 135.0, listOf(BrandMonogram.Stop("#c9a227", 0.0)), 135.0, "#111114"),
        Vector("#b91c1c", null, 50.0, 135.0, listOf(BrandMonogram.Stop("#b91c1c", 0.0)), 135.0, "#ffffff"),
        Vector("#eeeeee", null, 50.0, 135.0, listOf(BrandMonogram.Stop("#eeeeee", 0.0)), 135.0, "#111114"),
    )

    @Test
    fun matchesTheWebGoldenVectors() {
        for (vector in golden) {
            val fill = BrandMonogram.fill(vector.from, vector.to, vector.balance, vector.angle)
            val label = "${vector.from} → ${vector.to}"
            requireNotNull(fill) { label }
            assertEquals(label, vector.stops, fill.stops)
            assertEquals(label, vector.outAngle, fill.angle, 0.0)
            assertEquals(label, vector.ink, fill.ink)
        }
    }

    @Test
    fun unparseableFromHasNoFill() {
        assertNull(BrandMonogram.fill("not a colour"))
    }

    @Test
    fun readsCssNumbersLikeParseFloat() {
        assertEquals(35.0, BrandMonogram.parseLeadingNumber("35%")!!, 0.0)
        assertEquals(160.0, BrandMonogram.parseLeadingNumber("160deg")!!, 0.0)
        assertNull(BrandMonogram.parseLeadingNumber("deg"))
    }
}
