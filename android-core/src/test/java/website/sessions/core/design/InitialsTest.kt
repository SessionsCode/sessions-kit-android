package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

/** The letters a face shows without a photo: the same rule as iPhone's `Avatar.initials(for:)` and web's `getInitials`. */
class InitialsTest {
    @Test fun firstAndLastWordForTwoOrMore() {
        assertEquals("SO", initials("Sam Organizer"))
        assertEquals("NB", initials("Nadia de Beaulieu"))
    }

    @Test fun oneLetterForASingleName() {
        assertEquals("S", initials("Sam"))
    }

    @Test fun skipsLeadingPunctuation() {
        assertEquals("DC", initials("[Demo] Test Co"))
    }

    @Test fun blankReadsAsAQuestionMark() {
        assertEquals("?", initials("  "))
        assertEquals("?", initials(null))
    }
}
