package website.sessions.core.fonts

import org.junit.Assert.assertEquals
import org.junit.Test

class BrandFontStylesheetsTest {
    private val origin = "https://go.sessions.website"

    @Test
    fun catalogueAndCustomFontsLinkTheirStylesheets() {
        val tokens = mapOf(
            "--sessions-typography-font" to "poppins",
            "--sessions-typography-heading-font" to "custom:01BUSINESS/01FONT/e39e358bcac3",
        )
        assertEquals(
            listOf(
                "$origin/assets/fonts/poppins.css",
                "$origin/assets/fonts/custom/01BUSINESS/01FONT/e39e358bcac3.css",
            ),
            brandFontStylesheets(tokens, "$origin/"),
        )
    }

    @Test
    fun oneFamilyForBothIsLinkedOnce() {
        val tokens = mapOf("--sessions-typography-font" to "inter", "--sessions-typography-heading-font" to "inter")
        assertEquals(listOf("$origin/assets/fonts/inter.css"), brandFontStylesheets(tokens, origin))
    }

    @Test
    fun theSystemStackAndUnsafeTokensLinkNothing() {
        assertEquals(emptyList<String>(), brandFontStylesheets(emptyMap(), origin))
        val tokens = mapOf(
            "--sessions-typography-font" to "../evil",
            "--sessions-typography-heading-font" to "custom:a/b",
        )
        assertEquals(emptyList<String>(), brandFontStylesheets(tokens, origin))
    }
}
