package website.sessions.buyer.data

import website.sessions.core.model.Id
import java.time.Instant

/**
 * What paid for a booking just made, for the line under "You’re in!": the web's
 * `summaryPayment` as the booked row says it ("Drop-In Class · 2 remaining", "$42.00").
 */
sealed interface BookedPayment {
    /**
     * A pass or membership, and what is left on it after this booking; null [remaining] is
     * unlimited. [artUrl] is its own artwork, for its mini card.
     */
    data class Credit(
        val name: String,
        val remaining: Int?,
        val membership: Boolean = false,
        val artUrl: String? = null,
        /** The entitlement it is, whose purchase sheet its line opens. */
        val entitlementId: Id? = null,
    ) : BookedPayment

    /** A card, and what it was charged, in subunits; [cards] are the cards read back once it paid. */
    data class Card(val amount: Int, val cards: List<PaidCard> = emptyList()) : BookedPayment

    companion object {
        /**
         * The credit the booking spent ([units] places of it), else the card's [amountDue]; null
         * when nothing paid (a free booking), which leaves the line out.
         */
        fun of(credit: BookingCreditOption?, units: Int, amountDue: Int): BookedPayment? = when {
            credit != null -> Credit(
                credit.name,
                credit.creditsRemaining?.let { maxOf(0, it - credit.credits(units)) },
                membership = credit.kind == BookingCreditOption.Kind.Membership,
                artUrl = credit.artUrl,
                entitlementId = credit.id,
            )
            amountDue > 0 -> Card(amountDue)
            else -> null
        }
    }
}

/**
 * What the booking sheet hands the session page the moment a place is booked: what paid, and the
 * code from the checkout (`purchase.confirmationCode`). The page then reads "You’re in!" with them,
 * and "Confirmation sent · Today" leads its timeline.
 */
data class BookingConfirmation(
    val payment: BookedPayment?,
    val confirmationCode: String?,
    /** The whole party's spots ("5", "6") on a spot-map class, for the landed card's "Spots 5 and 6". */
    val spots: List<String> = emptyList(),
    /** The order's receipt, host-relative, for the payment card's View receipt. */
    val receiptUrl: String? = null,
    /**
     * Booked only for others: each guest's booking, as the "Added" step's rows and the check-in
     * step's codes read them — built from the checkout's own answer ([guestsBooked]), no read.
     */
    val guests: List<BookedGuest> = emptyList(),
    /**
     * The booking just made, when the order is a ticket order the viewer holds: its tickets are the
     * door step's stubs (`TicketStubList`), read back from the booking.
     */
    val ticketsBookingId: Id? = null,
) {
    companion object {
        /**
         * The guests a guest-only checkout just booked, one per booking the order made, in item
         * order: [names] are the people the checkout named in that order (blank for an unnamed
         * one). What paid and the receipt are the order's, so they go on the first row, where
         * one card says them once; every row carries the order's code.
         */
        fun guestsBooked(
            bookings: List<CheckoutBooking>,
            names: List<String>,
            payment: BookedPayment?,
            confirmationCode: String?,
            receiptUrl: String?,
        ): List<BookedGuest> = bookings.mapIndexed { index, booking ->
            BookedGuest(
                id = booking.id,
                name = names.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() },
                spotId = booking.spotId,
                spotLabel = booking.spotLabel,
                confirmationCode = confirmationCode,
                landedPayment = payment.takeIf { index == 0 },
                landedReceiptUrl = receiptUrl.takeIf { index == 0 },
            )
        }
    }
}

/** One booking a checkout made (`purchase.bookings`): its id and the spot it holds. */
data class CheckoutBooking(val id: Id, val spotId: Id? = null, val spotLabel: String? = null)

/**
 * One step of a confirmed booking's "what happens next", in the order they happen — the web's
 * `buildWhatHappensNextRows` for a confirmed outcome.
 */
sealed interface NextStep {
    /** "Confirmation sent · Today" ("Tickets and receipt sent" for a ticket order): only right after booking. */
    data class ConfirmationSent(val tickets: Boolean = false) : NextStep

    /**
     * "Remind me before class" with Turn on, while the app can still ask for notifications; "Reminders
     * on for this class" ([on]) once the buyer allowed them there. Only right after booking, and only
     * for a session still ahead. [event] says "event" for a show, as the About row does.
     */
    data class Reminder(val on: Boolean, val event: Boolean = false) : NextStep

    /** "Free cancellation closes" at [at], with how to cancel until then. */
    data class FreeCancellationCloses(val at: Instant) : NextStep

    /**
     * "Check in at [place]" (or just "Check in") at the session's start. At a business in test mode
     * whose bookings go away, [testBooking] says so under it: a free booking had no checkout that did.
     */
    data class CheckIn(val at: Instant, val place: String?, val testBooking: TestBookingFate? = null) : NextStep

    /**
     * A ticketed show is entered on a ticket, not checked in to: "Show your tickets at the door of
     * [place]" ("…at the door" with no place). [testBooking] as on [CheckIn].
     */
    data class ShowTickets(val at: Instant, val place: String? = null, val testBooking: TestBookingFate? = null) : NextStep
}

object WhatHappensNext {
    /**
     * The steps a confirmed booking shows: the confirmation only when [justBooked] (reopened later
     * it has long been sent), free cancellation only while [freeCancellationUntil] is still ahead,
     * and checking in at [startAt] while it is still ahead — for a [ticketed] session, showing the tickets at the door.
     */
    fun steps(
        justBooked: Boolean,
        freeCancellationUntil: Instant?,
        startAt: Instant?,
        place: String?,
        ticketed: Boolean,
        /** The reminder step's state ([ReminderStep]); null when there is nothing to offer. */
        reminder: ReminderStep? = null,
        /** What becomes of a booking at a business in test mode: said on the door's step. */
        testBooking: TestBookingFate? = null,
        now: Instant = Instant.now(),
    ): List<NextStep> = buildList {
        if (justBooked) add(NextStep.ConfirmationSent(tickets = ticketed))
        // Between the confirmation and the door: a reminder of a session already started reminds no one.
        if (justBooked && reminder != null && (startAt == null || startAt.isAfter(now))) {
            add(NextStep.Reminder(on = reminder == ReminderStep.On, event = ticketed))
        }
        if (freeCancellationUntil != null && freeCancellationUntil.isAfter(now)) {
            add(NextStep.FreeCancellationCloses(freeCancellationUntil))
        }
        // A class already started or over has nothing left to check in to, as on iPhone.
        if (startAt != null && startAt.isAfter(now)) {
            val named = place?.takeIf { it.isNotBlank() }
            add(if (ticketed) NextStep.ShowTickets(startAt, named, testBooking) else NextStep.CheckIn(startAt, named, testBooking))
        }
    }
}

/**
 * What becomes of a booking at a business in test mode (`BusinessStripe.testRecordClearing`), when it
 * goes away. A booking that stays (`kept`, or live payments) says nothing.
 */
enum class TestBookingFate {
    /** Cleared a week after it was made. */
    Cleared,

    /** Deleted with a throwaway test business, a day or two on. */
    Deleted,
    ;

    companion object {
        /** From `testRecordClearing` as the wire sends it. */
        fun of(testRecordClearing: String?): TestBookingFate? = when (testRecordClearing) {
            "cleared" -> Cleared
            "deleted" -> Deleted
            else -> null
        }
    }
}

/** The booked page's reminder step: offered while the system hasn't been asked, then on (allowed) or gone. */
enum class ReminderStep { Offered, On }
