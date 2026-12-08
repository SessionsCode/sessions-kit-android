package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The web `Avatar`'s `avatarColors`: same slots, same bands, initials above AA on any accent. */
class AvatarPaletteTest {
    private val seeds = run {
        val bySlot = linkedMapOf<Int, String>()
        var i = 0
        while (bySlot.size < 16) { val s = "Person $i"; bySlot.putIfAbsent(AvatarPalette.slot(s), s); i++ }
        bySlot.values.toList()
    }

    @Test fun everySlotClearsAaOnAnyAccent() {
        var worst = Double.MAX_VALUE
        for (hue in 0 until 360 step 15) for (l in 10..100 step 3) for (c in 0..32 step 4) {
            val accent = AvatarPalette.fromOklch(l / 100.0, c / 100.0, hue.toDouble())
            for (seed in seeds) {
                val r = AvatarPalette.contrast(AvatarPalette.fill(seed, accent), AvatarPalette.ink(accent))
                if (r < worst) worst = r
            }
        }
        assertTrue("worst $worst", worst >= 4.5)
    }

    @Test fun staysInTheAccentsHueFamily() {
        val accent = 0xFFD50000.toInt()
        val accentHue = AvatarPalette.toOklch(accent).third
        for (seed in seeds) {
            val hue = AvatarPalette.toOklch(AvatarPalette.fill(seed, accent)).third
            val d = kotlin.math.abs(hue - accentHue).let { if (it > 180) 360 - it else it }
            assertTrue("$seed hue $hue", d <= 23)
        }
    }

    @Test fun lightBrandStaysLightWithBlackInitials() {
        val accent = 0xFFF5C518.toInt()
        assertEquals(0xFF000000.toInt(), AvatarPalette.ink(accent))
        for (seed in seeds) assertTrue(AvatarPalette.toOklch(AvatarPalette.fill(seed, accent)).first > 0.72)
    }
}
