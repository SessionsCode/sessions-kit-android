package website.sessions.buyer.data

import website.sessions.core.model.Id

/**
 * What checkout asks of the buyer for each guest — the business's setting
 * (`registration.participants.guestDetails`). The web's `GuestDetailsRequirement`.
 */
enum class GuestDetailsRequirement {
    /** Neither is needed; whatever the buyer gives is kept. */
    None,

    /** A name, the email optional. The default. */
    Name,

    /** Both a name and an email. */
    NameAndEmail,
    ;

    companion object {
        fun from(wire: String?): GuestDetailsRequirement = when (wire) {
            "none" -> None
            "nameAndEmail" -> NameAndEmail
            else -> Name
        }
    }
}

/** One guest the buyer brings, beyond the primary place. [key] is stable for the row's life. */
data class PartyGuest(val key: String, val name: String = "", val email: String = "")

/** A guest just taken off a booking and the spot (bare id) they sat in, kept for a few seconds' Undo. */
data class RemovedPartyGuest(val guest: PartyGuest, val spot: String?)

/** What stops a guest being booked. */
enum class GuestProblem { Name, Email }

/**
 * The people one booking is for: the buyer's own place (or the one person they book for) plus the
 * guests they add, each with the details the business asks for and, on a map, a spot of their own.
 * Checkout sends one session item per person, which the server writes as one booking with an
 * admission each. The rules mirror the web's `BookingParty.ts` and `SessionSheetModel`.
 */
object BookingParty {
    /** The most places one booking takes — the web's `MAX_SEATS_PER_ORDER`. */
    const val MAX_SIZE = 10

    /** Stands in for a guest's address on a quote; `.invalid` never delivers. */
    const val QUOTE_GUEST_EMAIL = "guest@quote.invalid"

    private val EMAIL = Regex(".+@.+\\..+")

    /** What stops [guest] being booked under [requirement], or null when nothing does. */
    fun problem(guest: PartyGuest, requirement: GuestDetailsRequirement): GuestProblem? {
        val name = guest.name.trim()
        val email = guest.email.trim()
        // An address given is checked whatever the setting: a typo would send the guest's
        // confirmation nowhere.
        if (email.isNotEmpty() && !EMAIL.containsMatchIn(email)) return GuestProblem.Email
        if (requirement == GuestDetailsRequirement.None) return null
        if (name.isEmpty()) return GuestProblem.Name
        if (requirement == GuestDetailsRequirement.NameAndEmail && email.isEmpty()) return GuestProblem.Email
        return null
    }

    /** Every guest has what the business asks for. */
    fun complete(guests: List<PartyGuest>, requirement: GuestDetailsRequirement): Boolean =
        guests.all { problem(it, requirement) == null }

    /**
     * Whether "Add a guest" can add one more person: the session takes guests, it doesn't sell
     * ticket types (a ticket order counts its people on the steppers), the buyer isn't joining a
     * waitlist, they're signed in (booking for someone else needs an account to manage it from),
     * no family member is picked, and the party is under [MAX_SIZE].
     */
    fun canAddGuest(
        participantsMode: ParticipantsMode,
        sellsTicketTypes: Boolean,
        joinsWaitlist: Boolean,
        signedIn: Boolean,
        familyMemberSelected: Boolean,
        partySize: Int,
    ): Boolean = participantsMode != ParticipantsMode.SelfOnly &&
        !sellsTicketTypes &&
        !joinsWaitlist &&
        signedIn &&
        !familyMemberSelected &&
        partySize < MAX_SIZE

    /**
     * Which picked spot each row of the party sits in — the web's `assignPartySpots`. A row keeps
     * its spot for as long as the spot stays picked, whatever order a re-read lists the holds in; a
     * newly picked spot fills the first row without one; a spot let go of frees its row. Rows past
     * the party's size are dropped.
     */
    fun assignSpots(previous: List<String?>, selected: List<String>, rows: Int): List<String?> {
        val picked = selected.toSet()
        val next = MutableList(rows) { index -> previous.getOrNull(index)?.takeIf { it in picked } }
        val placed = next.filterNotNull().toMutableSet()
        for (spot in selected) {
            if (spot in placed) continue
            val empty = next.indexOf(null)
            if (empty == -1) break
            next[empty] = spot
            placed += spot
        }
        return next
    }

    /**
     * Whether the one person booked instead of the buyer (the first row switched to a guest) has
     * what the business asks for: a name, and an email only under [GuestDetailsRequirement.NameAndEmail]
     * — with none, the booker gets the confirmation. A typed address must look like one. The web's
     * `#primaryGuestMeetsRequirement` with the row's name check.
     */
    fun primaryGuestProblem(name: String, email: String, requirement: GuestDetailsRequirement): GuestProblem? {
        val typed = email.trim()
        if (typed.isNotEmpty() && !EMAIL.containsMatchIn(typed)) return GuestProblem.Email
        if (name.isBlank()) return GuestProblem.Name
        if (requirement == GuestDetailsRequirement.NameAndEmail && typed.isEmpty()) return GuestProblem.Email
        return null
    }

    /**
     * The guests as a price preview sends them: one still being typed goes under a stand-in that
     * satisfies what the business asks for ("Guest 2", from [placeholder] with the row's number, and
     * [quotedEmail]), so the quote counts them — names don't change the price, and the server refuses
     * a guest missing what is required, which would leave the total a place short. Never for
     * booking. The web's `#quotedGuest`.
     */
    fun quoted(
        guests: List<PartyGuest>,
        placeholder: (number: Int) -> String,
        firstNumber: Int = 1,
        requirement: GuestDetailsRequirement = GuestDetailsRequirement.Name,
    ): List<PartyGuest> = guests.mapIndexed { index, guest ->
        guest.copy(
            name = guest.name.takeIf { it.isNotBlank() } ?: placeholder(firstNumber + index),
            email = quotedEmail(guest.email, requirement),
        )
    }

    /**
     * A guest's address as a price preview sends it: theirs once it looks like one; otherwise
     * [QUOTE_GUEST_EMAIL] where the business needs one, and nothing where it doesn't.
     */
    fun quotedEmail(email: String, requirement: GuestDetailsRequirement): String = when {
        EMAIL.containsMatchIn(email.trim()) -> email
        requirement == GuestDetailsRequirement.NameAndEmail -> QUOTE_GUEST_EMAIL
        else -> ""
    }

    /** A guest as checkout sends them: blanks are absent, not empty strings. */
    internal fun participant(guest: PartyGuest): GuestParticipant =
        GuestParticipant(guest.name.trim().ifEmpty { null }, guest.email.trim().ifEmpty { null })
}

/** One guest's line in the order: who they are and the spot they sit in, if the session has a map. */
data class PartyGuestOrder(val guest: PartyGuest, val spotId: Id? = null)
