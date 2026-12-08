package website.sessions.core.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The same cases as the iOS `BrandRadiiTests` in `BrandThemeTests.swift`, on
 * radius tokens exactly as `serializeSessionsCssVariables(expandTheme(patch))`
 * emits them.
 */
class BrandRadiiTest {
    private fun tokens(
        xs: Int, sm: Int, base: Int, lg: Int, xl: Int,
        button: Int, sheet: Int, card: Int, field: Int,
    ) = mapOf(
        "--sessions-radius-xs" to "${xs}px",
        "--sessions-radius-sm" to "${sm}px",
        "--sessions-radius-base" to "${base}px",
        "--sessions-radius-lg" to "${lg}px",
        "--sessions-radius-xl" to "${xl}px",
        "--sessions-radius-full" to "9999px",
        "--sessions-button-border-radius" to "${button}px",
        "--sessions-sheet-border-radius" to "${sheet}px",
        "--sessions-card-border-radius" to "${card}px",
        "--sessions-field-border-radius" to "${field}px",
    )

    private fun assertDp(expected: Dp, actual: Dp) = assertEquals(expected.value, actual.value, 0.01f)

    @Test fun defaultScaleRendersAsBefore() {
        val radii = BrandRadii.fromTokens(tokens(4, 8, 12, 16, 24, button = 12, sheet = 16, card = 12, field = 12))
        assertEquals(BrandRadii.Standard, radii)
        assertDp(14.dp, radii.button)
        assertDp(18.dp, radii.card)
        assertDp(24.dp, radii.sheet)
        assertDp(18.dp, radii.field)
        // Material keeps its own sheet and field shapes until the brand moves them.
        assertNull(radii.sheetShape)
        assertNull(radii.fieldShape)
    }

    @Test fun squareBrandSquaresEverything() {
        val radii = BrandRadii.fromTokens(tokens(0, 0, 0, 0, 0, button = 0, sheet = 0, card = 0, field = 0))
        listOf(radii.xs, radii.sm, radii.md, radii.lg, radii.xl, radii.button, radii.card, radii.sheet, radii.field)
            .forEach { assertDp(0.dp, it) }
        // `full` stays 9999px on the wire; round still squares, capped at base × 8.
        assertDp(999.dp, radii.full)
        assertDp(0.dp, radii.round)
        assertNotNull(radii.sheetShape)
        assertNotNull(radii.fieldShape)
    }

    @Test fun stepsScaleAndComponentsFollowTheirSetting() {
        val radii = BrandRadii.fromTokens(tokens(12, 24, 36, 48, 72, button = 9999, sheet = 48, card = 72, field = 36))
        assertDp(30.dp, radii.sm)
        assertDp(42.dp, radii.md)
        assertDp(54.dp, radii.lg)
        assertDp(72.dp, radii.xl)
        // Button set to the brand's `full` step: a pill, not 14 × 9999 / 12.
        assertEquals(radii.full, radii.button)
        assertDp(108.dp, radii.card)
        assertDp(72.dp, radii.sheet)
        assertDp(54.dp, radii.field)
        assertEquals(BrandRadii.Standard, radii.nested)
    }

    @Test fun unparseableLengthsReadAsUnset() {
        assertEquals(12f, BrandRadii.pixels("12px"))
        assertEquals(0f, BrandRadii.pixels("0"))
        assertNull(BrandRadii.pixels("1rem"))
        assertNull(BrandRadii.pixels("-4px"))
        assertNull(BrandRadii.pixels(null))
    }
}
