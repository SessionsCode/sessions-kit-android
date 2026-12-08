package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [BrandMonogram.sessionsBadge] matches the web's `sessionsBadgeFill`
 * (the web's sessions-badge tests) vector for vector.
 */
class SessionsBadgeTest {
    @Test
    fun velvetPaintsItsGradientWithABlackS() {
        val badge = requireNotNull(
            BrandMonogram.sessionsBadge("#080808", "#f350f9", "#ff3b5c", 50.0, 135.0, "#f350f9"),
        )
        assertEquals(BrandMonogram.Badge.Source.Gradient, badge.source)
        assertEquals(BrandMonogram.INK_DARK, badge.fill.ink)
        assertEquals(
            listOf(
                BrandMonogram.Stop("#f350f9", 0.0),
                BrandMonogram.Stop("#f946ab", 0.5),
                BrandMonogram.Stop("#ff3b5c", 1.0),
            ),
            badge.fill.stops,
        )
        assertEquals(135.0, badge.fill.angle, 0.0)
    }

    @Test
    fun creamOnADarkSheetTakesADarkS() {
        val badge = requireNotNull(BrandMonogram.sessionsBadge("#181816", "#f1e9de", "#d8c7ae", accent = "#f1e9de"))
        assertEquals(BrandMonogram.INK_DARK, badge.fill.ink)
        assertEquals(listOf("#f1e9de", "#e5d8c6", "#d8c7ae"), badge.fill.stops.map { it.color })
    }

    @Test
    fun deepAccentOnALightSheetTakesAWhiteS() {
        val badge = requireNotNull(BrandMonogram.sessionsBadge("#ffffff", "#b91c1c", accent = "#b91c1c"))
        assertEquals(BrandMonogram.INK_LIGHT, badge.fill.ink)
        assertEquals(listOf("#b91c1c"), badge.fill.stops.map { it.color })
    }

    @Test
    fun fallsBackToTheAccentWhenTheGradientMeltsIntoTheSheet() {
        val badge = requireNotNull(BrandMonogram.sessionsBadge("#ffffff", "#4338ca", "#f8fafc", accent = "#4338ca"))
        assertEquals(BrandMonogram.Badge.Source.Accent, badge.source)
        assertEquals(listOf("#4338ca"), badge.fill.stops.map { it.color })
        assertEquals(BrandMonogram.INK_LIGHT, badge.fill.ink)
    }

    @Test
    fun readsStoredOklch() {
        val badge = requireNotNull(BrandMonogram.sessionsBadge("oklch(0.99 0 0)", "oklch(0.45 0.2 25)"))
        assertEquals(1, badge.fill.stops.size)
        assertEquals(BrandMonogram.INK_LIGHT, badge.fill.ink)
    }

    @Test
    fun keepsTheDefaultBadgeWhenTheBrandCantStandOffTheSheetOrCarryAnS() {
        assertNull(BrandMonogram.sessionsBadge("#ffffff", "#fde68a", "#a7f3d0", accent = "#fde68a"))
        assertNull(BrandMonogram.sessionsBadge("#0a0a0b", "#1e1b4b", "#312e81", accent = "#1e1b4b"))
        assertNull(BrandMonogram.sessionsBadge("#000000", "#ffffff", "#5f5f5f"))
        assertNull(BrandMonogram.sessionsBadge(null, null, accent = "#4338ca"))
        assertNull(BrandMonogram.sessionsBadge("#ffffff", null))
    }
}
