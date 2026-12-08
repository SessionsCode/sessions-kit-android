package website.sessions.kit

import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.BrandRadii
import website.sessions.core.design.BrandTheme

class ThemeTokensTest {
    private val density = Density(2f)

    private fun assertReads(text: Color, ground: Color) {
        val ratio = ThemeTokens.contrast(text, ground)
        assertTrue("contrast $ratio < 4.5 for ${ThemeTokens.hex(text)} on ${ThemeTokens.hex(ground)}", ratio >= 4.5)
    }

    private fun BrandTheme.assertAccessible() {
        assertReads(accentOn, accent)
        listOf(surfaceSecondaryBackground, surfacePrimaryBackground, surfaceTertiaryBackground).forEach { ground ->
            assertReads(accentText, ground)
            assertReads(surfacePrimaryText, ground)
            assertReads(surfacePrimaryTextSubdued, ground)
        }
    }

    @Test
    fun customMapsEachValueToItsToken() {
        val theme = SessionsTheme.custom(
            accent = Color(0xFF0B7A75),
            background = Color(0xFFF4F1EA),
            surface = Color(0xFFFFFFFF),
            text = Color(0xFF1B1B1F),
        ) as SessionsTheme.Custom
        val brand = ThemeTokens.custom(theme, systemDark = true)
        // A light background makes it light, whatever the system says.
        assertEquals(BrandColorScheme.Light, brand.colorScheme)
        assertEquals("#0b7a75", brand.value("--sessions-color-accent"))
        assertEquals("#f4f1ea", brand.value("--sessions-color-surface-secondary-background"))
        assertEquals("#ffffff", brand.value("--sessions-color-surface-primary-background"))
        assertEquals("#1b1b1f", brand.value("--sessions-color-surface-primary-text"))
        assertEquals(Color.White, brand.accentOn)
        brand.assertAccessible()
    }

    @Test
    fun aPaleAccentGetsBlackInkAndADarkerTextShade() {
        val theme = SessionsTheme.custom(accent = Color(0xFFFFD23F)) as SessionsTheme.Custom
        val brand = ThemeTokens.custom(theme, systemDark = false)
        assertEquals(Color.Black, brand.accentOn)
        // Yellow can't be read on white: as text it walks darker until it does.
        assertNotEquals(brand.accent, brand.accentText)
        brand.assertAccessible()
    }

    @Test
    fun customFollowsTheSystemWhenNoBackgroundSays() {
        val theme = SessionsTheme.custom(accent = Color(0xFF3D5AFE)) as SessionsTheme.Custom
        val dark = ThemeTokens.custom(theme, systemDark = true)
        assertEquals(BrandColorScheme.Dark, dark.colorScheme)
        dark.assertAccessible()
        val light = ThemeTokens.custom(theme, systemDark = false)
        assertEquals(BrandColorScheme.Light, light.colorScheme)
        light.assertAccessible()
    }

    @Test
    fun cornersScaleTheBrandRadii() {
        fun radii(corners: SessionsCorners) =
            ThemeTokens.custom(SessionsTheme.custom(Color.Blue, corners = corners) as SessionsTheme.Custom, false).radii
        assertEquals(BrandRadii.Standard, radii(SessionsCorners.Rounded))
        val square = radii(SessionsCorners.Square)
        assertEquals(0.dp, square.md)
        assertEquals(0.dp, square.card)
        assertEquals(0.dp, square.round)
        val pill = radii(SessionsCorners.Pill)
        assertEquals(pill.full, pill.button)
        assertEquals(BrandRadii.Standard.card, pill.card)
        // A 24 base doubles the web's 12: every step doubles.
        val doubled = radii(SessionsCorners.Radius(24.dp))
        assertEquals(BrandRadii.Standard.md * 2, doubled.md)
        assertEquals(BrandRadii.Standard.lg * 2, doubled.lg)
    }

    @Test
    fun appTakesTheHostsMaterialScheme() {
        val scheme = lightColorScheme(
            primary = Color(0xFF00658E),
            onPrimary = Color(0xFFFFFFFF),
            surface = Color(0xFFF8F9FF),
            surfaceContainerLow = Color(0xFFF2F3F9),
            onSurface = Color(0xFF191C20),
            onSurfaceVariant = Color(0xFF41474D),
        )
        val brand = ThemeTokens.app(scheme, Shapes(medium = RoundedCornerShape(12.dp)), density)
        assertEquals(BrandColorScheme.Light, brand.colorScheme)
        assertEquals("#00658e", brand.value("--sessions-color-accent"))
        assertEquals("#ffffff", brand.value("--sessions-color-accent-on"))
        assertEquals("#f8f9ff", brand.value("--sessions-color-surface-secondary-background"))
        assertEquals("#f2f3f9", brand.value("--sessions-color-surface-primary-background"))
        assertEquals("#191c20", brand.value("--sessions-color-surface-primary-text"))
        // Material's default 12 dp medium shape is the web's base: Sessions' own radii.
        assertEquals(BrandRadii.Standard.md, brand.radii.md)
        brand.assertAccessible()
    }

    @Test
    fun appFollowsADarkScheme() {
        val brand = ThemeTokens.app(darkColorScheme(), null, density)
        assertEquals(BrandColorScheme.Dark, brand.colorScheme)
        brand.assertAccessible()
    }

    @Test
    fun anOnPrimaryThatDoesntReadIsReplaced() {
        // A host that left onPrimary white on a pale primary.
        val scheme = lightColorScheme(primary = Color(0xFF9EE6FF), onPrimary = Color.White)
        val brand = ThemeTokens.app(scheme, null, density)
        assertEquals(Color.Black, brand.accentOn)
        brand.assertAccessible()
    }

    @Test
    fun appShapesBecomeTheRadiusScale() {
        val shapes = Shapes(
            extraSmall = RoundedCornerShape(2.dp),
            small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(6.dp),
            large = RoundedCornerShape(8.dp),
            extraLarge = RoundedCornerShape(12.dp),
        )
        val brand = ThemeTokens.app(lightColorScheme(), shapes, density)
        assertEquals("6px", brand.value("--sessions-radius-base"))
        assertEquals(BrandRadii.Standard.md / 2, brand.radii.md)
    }

    @Test
    fun aHostTextThatDoesntReadIsAdjusted() {
        val theme = SessionsTheme.custom(accent = Color(0xFF5B8DEF), background = Color.White, text = Color(0xFFBBBBBB)) as SessionsTheme.Custom
        val brand = ThemeTokens.custom(theme, systemDark = false)
        assertNotEquals("#bbbbbb", brand.value("--sessions-color-surface-primary-text"))
        brand.assertAccessible()
    }

    @Test
    fun theCrossoverFollowsToneOf() {
        // White reads better on #707070 than black does; black better on #777777.
        assertTrue(ThemeTokens.isDark(Color(0xFF707070)))
        assertTrue(!ThemeTokens.isDark(Color(0xFF777777)))
        assertTrue(!ThemeTokens.isDark(Color(0xFF808080)))
    }

    @Test
    fun hexIsLowercaseRgb() {
        assertEquals("#0b7a75", ThemeTokens.hex(Color(0xFF0B7A75)))
        assertEquals("#000000", ThemeTokens.hex(Color.Black))
    }
}
