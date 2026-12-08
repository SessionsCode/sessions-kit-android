package website.sessions.kit

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.BrandTheme

/** `sessions-kit/theme-fixtures.json`, which iOS reads too (contract 7). */
class ThemeFixturesTest {
    private fun color(hex: String?): Color? = hex?.let { BrandTheme.parseHex(it) }

    @Test
    fun everyCaseResolvesItsAppearanceAndReads() {
        val root = Fixtures.read("theme-fixtures.json").jsonObject
        val minimum = root.getValue("minimumContrast").jsonPrimitive.double
        val cases = root.getValue("cases").jsonArray
        assertTrue(cases.size >= 10)
        cases.forEach { element ->
            val case = element.jsonObject
            val name = case.getValue("name").jsonPrimitive.content
            fun field(key: String) = case[key]?.jsonPrimitive?.content
            val theme = SessionsTheme.custom(
                accent = color(field("accent"))!!,
                background = color(field("background")),
                surface = color(field("surface")),
                text = color(field("text")),
            ) as SessionsTheme.Custom
            val brand = ThemeTokens.custom(theme, systemDark = case["systemDark"]?.jsonPrimitive?.boolean ?: false)
            val dark = case.getValue("isDark").jsonPrimitive.boolean
            assertEquals("$name: isDark", if (dark) BrandColorScheme.Dark else BrandColorScheme.Light, brand.colorScheme)

            val surfaces = mapOf(
                "page" to brand.surfaceSecondaryBackground,
                "card" to brand.surfacePrimaryBackground,
                "raised" to brand.surfaceTertiaryBackground,
            )
            fun reads(what: String, text: Color, ground: Color) {
                val ratio = ThemeTokens.contrast(text, ground)
                assertTrue("$name: $what ${ThemeTokens.hex(text)} on ${ThemeTokens.hex(ground)} is $ratio", ratio >= minimum)
            }
            surfaces.forEach { (surface, ground) ->
                reads("text on $surface", brand.surfacePrimaryText, ground)
                reads("subdued text on $surface", brand.surfacePrimaryTextSubdued, ground)
                reads("accent text on $surface", brand.accentText, ground)
            }
            reads("accent-on ink", brand.accentOn, brand.accent)
        }
    }
}
