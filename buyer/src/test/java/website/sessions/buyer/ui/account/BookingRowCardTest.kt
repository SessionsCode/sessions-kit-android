package website.sessions.buyer.ui.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.design.BookingSummaryPerson

/** The booking row's "who" — the lead staff member, "+N" for the rest — as swift-core's `BookingRowCard` names them. */
class BookingRowCardTest {
    @Test fun namesTheLeadStaffMember() {
        assertEquals("Ana Ruiz", staffLine(listOf(BookingSummaryPerson("Ana Ruiz"))))
    }

    @Test fun countsTheRestAfterTheLead() {
        assertEquals("Ana Ruiz +2", staffLine(listOf(BookingSummaryPerson("Ana Ruiz"), BookingSummaryPerson("Kai"), BookingSummaryPerson("Maya"))))
    }

    @Test fun noStaffOrABlankLeadNamesNoOne() {
        assertNull(staffLine(emptyList()))
        assertNull(staffLine(listOf(BookingSummaryPerson(" "), BookingSummaryPerson("Kai"))))
    }
}
