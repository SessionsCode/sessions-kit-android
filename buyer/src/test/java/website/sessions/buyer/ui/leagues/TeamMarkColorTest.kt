package website.sessions.buyer.ui.leagues

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The web `Avatar`'s hashed backdrop, so a team without colours reads the same on Android. */
class TeamMarkColorTest {
    @Test fun hashesAsTheWebDoes() {
        // Expected values from the web's `hashCode` (Avatar.tsx), run in Node.
        assertEquals(321037913L, TeamMarkColor.hash("The Digletts"))
        assertEquals(9, TeamMarkColor.slot("The Digletts"))
        assertEquals(1088500542L, TeamMarkColor.hash("Bump Set Rum"))
        assertEquals(14, TeamMarkColor.slot("Bump Set Rum"))
        assertEquals(821442863L, TeamMarkColor.hash("Équipe Été"))
        assertEquals(15, TeamMarkColor.slot("Équipe Été"))
    }

    @Test fun slotZeroIsADeepToneOfAMidAccent() {
        // A deep red: the web's `avatarColors` gives oklch(0.44 0.18 29.23).
        val accent = 0xFFD50000.toInt()
        val seed = (0..200).map { "Team $it" }.first { TeamMarkColor.slot(it) == 0 }
        val fill = TeamMarkColor.fill(seed, accent)
        val r = (fill shr 16) and 0xFF
        val g = (fill shr 8) and 0xFF
        val b = fill and 0xFF
        assertTrue("red channel $r", r in 0x90..0xA8)
        assertTrue("green $g / blue $b", g < 0x20 && b < 0x20)
        assertEquals(0xFFFFFFFF.toInt(), TeamMarkColor.ink(accent))
    }

    @Test fun differentTeamsGetDifferentColours() {
        val accent = 0xFF1D4ED8.toInt()
        assertNotEquals(TeamMarkColor.fill("The Digletts", accent), TeamMarkColor.fill("Bump Set Rum", accent))
    }

    @Test fun inkIsWhiteOrBlackByTheAccentsBand() {
        assertEquals(0xFFFFFFFF.toInt(), TeamMarkColor.ink(0xFF1D4ED8.toInt()))
        assertEquals(0xFF000000.toInt(), TeamMarkColor.ink(0xFFFDE68A.toInt()))
    }
}
