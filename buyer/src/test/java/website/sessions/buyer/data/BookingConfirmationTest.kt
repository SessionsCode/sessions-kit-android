package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.model.Id
import java.time.Instant

/** The booked confirmation's facts: what paid, and which "what happens next" steps show, as the web's. */
class BookingConfirmationTest {
    private val now = Instant.parse("2026-11-23T12:00:00Z")
    private val start = Instant.parse("2026-12-01T21:30:00Z")

    @Test fun aPassSaysWhatIsLeftAfterThisBooking() {
        val pass = BookingCreditOption(Id("p1"), "Drop-In Class", creditsRemaining = 3)
        assertEquals(BookedPayment.Credit("Drop-In Class", 2, entitlementId = Id("p1")), BookedPayment.of(pass, units = 1, amountDue = 0))
        assertEquals(BookedPayment.Credit("Drop-In Class", 0, entitlementId = Id("p1")), BookedPayment.of(pass, units = 3, amountDue = 0))
    }

    @Test fun anUnlimitedMembershipNamesItselfAlone() {
        val membership = BookingCreditOption(Id("m1"), "Unlimited", creditsRemaining = null, kind = BookingCreditOption.Kind.Membership)
        assertEquals(BookedPayment.Credit("Unlimited", null, membership = true, entitlementId = Id("m1")), BookedPayment.of(membership, units = 1, amountDue = 0))
    }

    @Test fun aCreditCarriesItsOwnArtworkFromTheSheet() {
        val pass = BookingCreditOption(Id("p1"), "Drop-In Class", creditsRemaining = 3, artUrl = "https://example.com/p.png")
        assertEquals(
            BookedPayment.Credit("Drop-In Class", 2, artUrl = "https://example.com/p.png", entitlementId = Id("p1")),
            BookedPayment.of(pass, units = 1, amountDue = 0),
        )
    }

    @Test fun aCardSaysItsAmountAndFreeSaysNothing() {
        assertEquals(BookedPayment.Card(4200), BookedPayment.of(null, units = 1, amountDue = 4200))
        assertNull(BookedPayment.of(null, units = 1, amountDue = 0))
    }

    @Test fun justBookedLeadsWithTheConfirmationThenCancellationThenCheckIn() {
        val closes = Instant.parse("2026-12-01T09:30:00Z")
        val steps = WhatHappensNext.steps(true, closes, start, "Harbour Yoga Downtown", ticketed = false, now = now)
        assertEquals(
            listOf(NextStep.ConfirmationSent(), NextStep.FreeCancellationCloses(closes), NextStep.CheckIn(start, "Harbour Yoga Downtown")),
            steps,
        )
    }

    @Test fun theReminderStepSitsAfterTheConfirmationAndBeforeTheDoor() {
        val closes = Instant.parse("2026-12-01T09:30:00Z")
        val steps = WhatHappensNext.steps(true, closes, start, "Hall", ticketed = false, reminder = ReminderStep.Offered, now = now)
        assertEquals(
            listOf(NextStep.ConfirmationSent(), NextStep.Reminder(on = false), NextStep.FreeCancellationCloses(closes), NextStep.CheckIn(start, "Hall")),
            steps,
        )
        assertEquals(
            NextStep.Reminder(on = true, event = true),
            WhatHappensNext.steps(true, null, start, "Hall", ticketed = true, reminder = ReminderStep.On, now = now)[1],
        )
    }

    @Test fun aTestModeBookingSaysSoOnTheDoorStepJustBookedOrReopened() {
        assertEquals(
            listOf(
                NextStep.ConfirmationSent(),
                NextStep.Reminder(on = false),
                NextStep.CheckIn(start, "Hall", TestBookingFate.Cleared),
            ),
            WhatHappensNext.steps(true, null, start, "Hall", ticketed = false, reminder = ReminderStep.Offered, testBooking = TestBookingFate.Cleared, now = now),
        )
        assertEquals(
            listOf(NextStep.CheckIn(start, "Hall", TestBookingFate.Deleted)),
            WhatHappensNext.steps(false, null, start, "Hall", ticketed = false, testBooking = TestBookingFate.Deleted, now = now),
        )
        assertEquals(
            listOf(NextStep.ShowTickets(start, "Hall", TestBookingFate.Cleared)),
            WhatHappensNext.steps(false, null, start, "Hall", ticketed = true, testBooking = TestBookingFate.Cleared, now = now),
        )
        assertEquals(TestBookingFate.Cleared, TestBookingFate.of("cleared"))
        assertNull(TestBookingFate.of("kept"))
        assertNull(TestBookingFate.of(null))
    }

    @Test fun noReminderStepReopenedOrForASessionAlreadyStarted() {
        assertEquals(
            listOf(NextStep.CheckIn(start, "Hall")),
            WhatHappensNext.steps(false, null, start, "Hall", ticketed = false, reminder = ReminderStep.Offered, now = now),
        )
        assertEquals(
            listOf(NextStep.ConfirmationSent()),
            WhatHappensNext.steps(true, null, now.minusSeconds(60), "Hall", ticketed = false, reminder = ReminderStep.Offered, now = now),
        )
    }

    @Test fun reopenedLaterTheConfirmationIsLongSent() {
        val steps = WhatHappensNext.steps(false, null, start, "Harbour Yoga Downtown", ticketed = false, now = now)
        assertEquals(listOf(NextStep.CheckIn(start, "Harbour Yoga Downtown")), steps)
    }

    @Test fun aWindowAlreadyClosedIsLeftOut() {
        val steps = WhatHappensNext.steps(false, now.minusSeconds(60), start, null, ticketed = false, now = now)
        assertEquals(listOf(NextStep.CheckIn(start, null)), steps)
    }

    @Test fun aTicketedSessionShowsItsTicketsRatherThanCheckingIn() {
        assertEquals(
            listOf(NextStep.ConfirmationSent(tickets = true), NextStep.ShowTickets(start, "Hall")),
            WhatHappensNext.steps(true, null, start, "Hall", ticketed = true, now = now),
        )
        assertEquals(
            listOf(NextStep.ShowTickets(start, null)),
            WhatHappensNext.steps(false, null, start, " ", ticketed = true, now = now),
        )
    }

    @Test fun aBlankPlaceIsNoPlace() {
        assertEquals(listOf(NextStep.CheckIn(start, null)), WhatHappensNext.steps(false, null, start, " ", ticketed = false, now = now))
    }

    @Test fun aStartedClassHasNothingLeftToCheckInTo() {
        assertEquals(emptyList<NextStep>(), WhatHappensNext.steps(false, null, now.minusSeconds(60), "Hall", ticketed = false, now = now))
    }

    @Test fun aGuestOnlyCheckoutNamesEachBookingItMadeInOrder() {
        val guests = BookingConfirmation.guestsBooked(
            bookings = listOf(CheckoutBooking(Id("b1"), Id("s6"), "6"), CheckoutBooking(Id("b2"), Id("s7"), "7")),
            names = listOf(" Goo Bar ", ""),
            payment = BookedPayment.Card(4000),
            confirmationCode = "ABC123",
            receiptUrl = "/receipts/r1",
        )
        assertEquals(listOf(Id("b1"), Id("b2")), guests.map { it.id })
        assertEquals(listOf("Goo Bar", null), guests.map { it.name })
        assertEquals(listOf("6", "7"), guests.map { it.spotLabel })
        assertEquals(listOf("ABC123", "ABC123"), guests.map { it.confirmationCode })
        // The order's one payment is said once, on the first guest's card.
        assertEquals(BookedPayment.Card(4000), guests[0].landedPayment)
        assertEquals("/receipts/r1", guests[0].receiptUrl)
        assertNull(guests[1].landedPayment)
        assertNull(guests[1].receiptUrl)
    }

    @Test fun aCheckoutWithMoreBookingsThanNamesLeavesTheRestUnnamed() {
        val guests = BookingConfirmation.guestsBooked(listOf(CheckoutBooking(Id("b1")), CheckoutBooking(Id("b2"))), listOf("Goo Bar"), null, null, null)
        assertEquals(listOf("Goo Bar", null), guests.map { it.name })
    }
}
