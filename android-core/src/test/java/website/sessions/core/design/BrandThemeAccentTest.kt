package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [BrandTheme.withReadableAccentOf]: Go's Schedule paints each row's time in its business's
 * accent only where that accent reads on the page.
 */
class BrandThemeAccentTest {
    private val darkPage = BrandTheme(BrandColorScheme.Dark, emptyList())
    private val lightPage = BrandTheme(BrandColorScheme.Light, emptyList())
    private fun brand(accent: String) =
        BrandTheme(BrandColorScheme.Light, listOf(BrandToken("--sessions-color-accent", accent)))

    @Test fun takesAReadableAccent() {
        val red = brand("#E10600")
        assertEquals(red.accent, darkPage.withReadableAccentOf(red).accent)
    }

    @Test fun keepsItsOwnAccentWhenTheBusinessesWouldDisappear() {
        val nearBlack = brand("#111111")
        assertEquals(darkPage.accent, darkPage.withReadableAccentOf(nearBlack).accent)
        assertEquals(nearBlack.accent, lightPage.withReadableAccentOf(nearBlack).accent)
    }

    @Test fun noBrandKeepsThePage() {
        assertEquals(darkPage.accent, darkPage.withReadableAccentOf(null).accent)
    }
}
