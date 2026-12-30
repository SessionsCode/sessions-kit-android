package website.sessions.buyer.ui.booking

import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.rethrowIfCancellation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import website.sessions.core.util.localizedFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.core.util.toUiText
import website.sessions.buyer.data.PlacesAdded
import website.sessions.buyer.data.addPlaces
import website.sessions.core.design.UserFacingException
import website.sessions.core.model.AdmissionAge
import website.sessions.core.model.Id
import website.sessions.buyer.data.BookableSession
import website.sessions.buyer.data.BookingManagementRepository
import website.sessions.buyer.data.ManagedBooking
import website.sessions.buyer.data.ManagedTicket
import website.sessions.buyer.data.ParticipantsMode
import website.sessions.buyer.data.PickedSeat
import website.sessions.buyer.data.PriceCount
import website.sessions.buyer.data.ReleaseCredits
import website.sessions.buyer.data.seatPriceCounts
import website.sessions.buyer.ui.sessions.MAX_SEATS_PER_ADDITION
import website.sessions.buyer.data.SeatAdditionQuote
import website.sessions.buyer.data.SeatReleaseQuote
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.buyer.data.TicketType
import java.time.Instant
import java.time.format.DateTimeFormatter

/** The booking's own sheets. */
enum class BookingSheet { Update, Reschedule, ChangeSpot, CheckIn, Tickets }

/** What the viewer reads back after a change. */
sealed interface BookingNotice {
    /** A string resource and its arguments. */
    data class Res(val res: Int, val args: List<Any> = emptyList()) : BookingNotice

    /** A string resource whose one argument is "N people". */
    data class People(val res: Int, val count: Int) : BookingNotice

    /** The server's own words, or the generic failure when blank. */
    data class Raw(val text: String?) : BookingNotice

    /** Several said together: "Added 1 person. Removed 2 people." */
    data class Joined(val parts: List<BookingNotice>) : BookingNotice
}

/**
 * The actions on the viewer's own booking — Update (add or give back places),
 * Reschedule, Change spot, the check-in code or tickets, and whether they're
 * coming. The Kotlin counterpart to the iOS `BookingManagementModel`.
 */
class BookingManagementViewModel(
    private val repository: BookingManagementRepository,
    private val sessions: SessionBookingRepository,
    private val keys: SpotHolderKeys,
) : ViewModel() {

    private val _booking = MutableStateFlow<ManagedBooking?>(null)
    val booking: StateFlow<ManagedBooking?> = _booking.asStateFlow()

    /**
     * A read has come back, with the booking or without it — so a view holding a place for it
     * (the confirmation's ticket stubs) stops waiting on a read that failed.
     */
    private val _settled = MutableStateFlow(false)
    val settled: StateFlow<Boolean> = _settled.asStateFlow()

    private val _notice = MutableStateFlow<BookingNotice?>(null)
    val notice: StateFlow<BookingNotice?> = _notice.asStateFlow()

    private val _working = MutableStateFlow(false)
    val working: StateFlow<Boolean> = _working.asStateFlow()

    private var onChanged: () -> Unit = {}

    fun bind(bookingId: Id, onChanged: () -> Unit) {
        this.onChanged = onChanged
        if (_booking.value?.id != bookingId) load(bookingId)
    }

    fun load(bookingId: Id) {
        // The booking kept from the last visit draws at once; the fresh one follows.
        if (_booking.value?.id != bookingId) fromResponseCache { repository.booking(bookingId) }?.let { _booking.value = it }
        viewModelScope.launch {
            suspendRunCatching { cachingResponses { repository.booking(bookingId) } }.onSuccess { _booking.value = it }
            _settled.value = true
        }
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun say(notice: BookingNotice) {
        _notice.value = notice
    }

    /** After a change: reread here and tell the screen. */
    private suspend fun changed(notice: BookingNotice?) {
        // The booking moved on: a change staged in Update was staged against the old one.
        updateStale = true
        notice?.let { _notice.value = it }
        val id = _booking.value?.id ?: return
        suspendRunCatching { repository.booking(id) }.onSuccess { _booking.value = it }
        onChanged()
    }

    /** A review was written, updated or deleted: say so and reread who is left to review. */
    fun reviewed(message: Int) {
        viewModelScope.launch { changed(BookingNotice.Res(message)) }
    }

    // region Attendance

    fun respondToAttendance(coming: Boolean, business: String) {
        val booking = _booking.value ?: return
        viewModelScope.launch {
            _working.value = true
            try {
                val error = repository.respondToAttendance(booking.id, coming, booking.startAt)
                if (error != null) {
                    _notice.value = BookingNotice.Raw(error)
                } else {
                    changed(BookingNotice.Res(if (coming) R.string.attendance_confirmed_toast else R.string.attendance_declined_toast, listOf(business)))
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _notice.value = BookingNotice.Raw(e.message)
            } finally {
                _working.value = false
            }
        }
    }

    // endregion

    // region Update booking

    data class UpdateState(
        val session: BookableSession? = null,
        val removing: Set<Id> = emptySet(),
        val adding: Map<Id, Int> = emptyMap(),
        val plainAdd: Int = 0,
        /** The door age rule, re-confirmed for the whole party before it grows. */
        val ageRuleAccepted: Boolean = false,
        val ageRuleInvalid: Boolean = false,
        val ageRuleNudge: Int = 0,
        val release: SeatReleaseQuote? = null,
        val addition: SeatAdditionQuote? = null,
        /** What giving the marked places back returns is being priced. */
        val quotingRelease: Boolean = false,
        /** What the new places cost is being priced. */
        val quotingAddition: Boolean = false,
        /** The refund for the marked places didn't come: its half says so, with Try again. */
        val releaseFailed: Boolean = false,
        /** The cost of the new places didn't come. */
        val additionFailed: Boolean = false,
        val submitting: Boolean = false,
        val error: UiText? = null,
        /** Paid for, not yet added: finishing only completes this purchase. */
        val paidPurchase: Id? = null,
        /** Seats picked on the map for new tickets, in the order they were picked. */
        val seatPicks: List<PickedSeat> = emptyList(),
        /** The ticket type each picked seat goes on, by seat; unset is the first type. */
        val seatTypes: Map<Id, Id> = emptyMap(),
        /** The session's seat-hold key, which the picked seats are held under. */
        val holderKey: String? = null,
        /** A seat a ticket's + is holding, and the type it goes on once the hold lands. */
        val pendingSeatType: Pair<Id, Id>? = null,
        /** A seat a ticket's − is letting go, and the type to take one of once it has gone. */
        val pendingSeatRelease: Pair<Id, Id>? = null,
    ) {
        /**
         * The types a place can be added with, one person at a time: a group package sells its
         * people together at checkout, and the server refuses one on an addition.
         */
        val ticketTypes: List<TicketType> get() = session?.addableTicketTypes.orEmpty()

        /** Either half of the change is still being priced. */
        val quoting: Boolean get() = quotingRelease || quotingAddition

        /**
         * Every half that is staged has its quote, so saving says what it does: never a Pay or a
         * Remove whose money the buyer hasn't seen. Places already paid for need no quote.
         */
        val isQuoted: Boolean
            get() = (removing.isEmpty() || release != null) && (addedCount == 0 || paidPurchase != null || addition != null)
        val roomLeft: Int? get() = addition?.placesLeft ?: session?.remainingCapacity

        /** A seated show: places are seats on its map. */
        val seated: Boolean get() = session?.sections?.any { it.assigned } == true

        /** A seated show with ticket types adds by picking seats; without them it only gives places back. */
        val addsSeats: Boolean get() = seated && ticketTypes.isNotEmpty()

        val addedCount: Int
            get() = when {
                addsSeats -> seatPicks.size
                ticketTypes.isEmpty() -> plainAdd
                else -> adding.values.sum()
            }

        /**
         * Whether the party can grow here — the web's `canAddPlaces`. A class each buyer books only
         * for themselves ([ParticipantsMode.SelfOnly]) has no guest to bring, as at the booking
         * step, and the server refuses one; a seated show without ticket types only gives places back.
         * Places marked to go never stop new ones joining beside them: one change does both.
         */
        val canAdd: Boolean
            get() = session != null &&
                session.participantsMode != ParticipantsMode.SelfOnly &&
                (!seated || addsSeats)

        /** The most seats one pick takes: ten, or the places left when fewer. */
        val pickCap: Int get() = minOf(MAX_SEATS_PER_ADDITION, roomLeft ?: MAX_SEATS_PER_ADDITION)

        /**
         * Opened from Invite a guest (or Get more tickets), Update stages one new place: never over a
         * change already staged — a dismissed sheet keeps its rows, so a second Invite a guest
         * doesn't stack another — and never where a seat must be picked first, where it opens to the
         * map. The web's `addOnOpen`.
         */
        val stagesGuestOnOpen: Boolean
            get() = canAdd && !addsSeats && addedCount == 0 && removing.isEmpty() && paidPurchase == null &&
                (roomLeft ?: Int.MAX_VALUE) > 0

        /**
         * Whether the session takes one more guest at all, before anything is staged: not a class
         * each buyer books only for themselves, not a seated show without ticket types, and with
         * room left — [canAdd]'s rule over the session alone. What routes Invite a guest here
         * rather than to a booking of the guest's own.
         */
        val takesGuest: Boolean
            get() = session != null &&
                session.participantsMode != ParticipantsMode.SelfOnly &&
                (!seated || addsSeats) &&
                (session.remainingCapacity ?: Int.MAX_VALUE) > 0

        /**
         * What the marked places return, split into what the places added in the same change
         * spend and what really goes back on the pass: the bar, the release lines and the new
         * places' line all read this one answer (the web's `creditsCovering`/`creditsBack`).
         */
        val releaseCredits: ReleaseCredits
            get() = ReleaseCredits.split(
                release?.restoredCredits ?: 0,
                addition?.creditsFromReleasing ?: 0,
                combined = addedCount > 0 && removing.isNotEmpty(),
            )

        /**
         * The sheet once the new places have joined: they clear, and so do the marks when the
         * server gave them back first ([released] > 0) — their credit paid for the new places, so
         * the closing sheet mustn't read "−1 person · 1 credit back". Otherwise the marks stay for
         * the give-back that follows.
         */
        fun afterPlacesAdded(released: Int): UpdateState {
            val gone = released > 0
            return copy(
                adding = emptyMap(),
                plainAdd = 0,
                seatPicks = emptyList(),
                seatTypes = emptyMap(),
                addition = null,
                paidPurchase = null,
                removing = if (gone) emptySet() else removing,
                release = if (gone) null else release,
            )
        }

        /** One new place, at the first ticket type the business lists, when [stagesGuestOnOpen]. */
        fun withGuestStaged(): UpdateState {
            if (!stagesGuestOnOpen) return this
            val type = ticketTypes.firstOrNull() ?: return copy(plainAdd = 1)
            return if (ceiling(type) >= 1) copy(adding = adding + (type.id to 1)) else this
        }

        /**
         * The map's picks as they now stand. A seat a ticket's + held lands on the type it was
         * picked for. A seat a ticket's − let go took a ticket of its type: when that seat sold at
         * another type, a seat of the type pressed takes the type it had, so only the pressed
         * type's count goes down. [settled] (the map no longer holding) drops a + or − whose seat
         * never came or went — a refused hold, a failed release — rather than let it land on a
         * later pick.
         */
        fun withSeatPicks(picks: List<PickedSeat>, settled: Boolean): UpdateState {
            var types = seatTypes.filterKeys { id -> picks.any { it.id == id } }
            val landed = pendingSeatType?.takeIf { (seat, _) -> picks.any { it.id == seat } }
            if (landed != null) types = types + landed
            val released = pendingSeatRelease?.takeIf { (seat, _) -> picks.none { it.id == seat } }
            if (released != null) {
                val (edgeId, typeId) = released
                val edgeType = seatPicks.firstOrNull { it.id == edgeId }?.let(::typeOf)
                if (edgeType != null && edgeType != typeId) {
                    val next = copy(seatPicks = picks, seatTypes = types)
                    picks.lastOrNull { next.typeOf(it) == typeId }?.let { types = types + (it.id to edgeType) }
                }
            }
            return copy(
                seatPicks = picks,
                seatTypes = types,
                pendingSeatType = if (landed != null || settled) null else pendingSeatType,
                pendingSeatRelease = if (released != null || settled) null else pendingSeatRelease,
            )
        }

        /** How many of the picked seats go on [type]. */
        fun seatCount(type: TicketType): Int = seatPicks.count { typeOf(it) == type.id }

        fun typeOf(seat: PickedSeat): Id? = seatTypes[seat.id]?.takeIf { id -> ticketTypes.any { it.id == id } } ?: ticketTypes.firstOrNull()?.id

        fun ceiling(type: TicketType): Int {
            var limit = (adding[type.id] ?: 0) + maxOf(0, (roomLeft ?: Int.MAX_VALUE) - addedCount)
            type.maxPerOrder?.let { limit = minOf(limit, it) }
            type.available?.let { limit = minOf(limit, it) }
            return limit
        }

        val priceInputs: List<PriceCount>?
            get() = when {
                addsSeats -> seatPriceCounts(ticketTypes, seatPicks, seatTypes).ifEmpty { null }
                ticketTypes.isEmpty() -> null
                // In the business's order, as the web sends them.
                else -> ticketTypes.mapNotNull { type -> adding[type.id]?.takeIf { it > 0 }?.let { PriceCount(type.id, it) } }.ifEmpty { null }
            }

        /**
         * The marked places, as the addition is quoted and saved with them: in one change the new
         * places are priced with these gone, since what they give back can be the credit that pays for
         * them (`addBookingSeats`).
         */
        val releasingWith: List<Id>?
            get() = removing.takeIf { it.isNotEmpty() && paidPurchase == null }?.toList()
    }

    private val _update = MutableStateFlow(UpdateState())
    val update: StateFlow<UpdateState> = _update.asStateFlow()
    private var releaseQuoteJob: Job? = null
    private var additionQuoteJob: Job? = null

    /** Update was opened to bring someone: stage one new place as it opens. Read once. */
    private var addsGuestOnOpen = false

    /** The staged change was made against a booking that has since changed. */
    private var updateStale = false

    /** Opens Update booking next; [addingGuest] stages one new place as it opens. */
    internal fun prepareUpdate(addingGuest: Boolean) {
        addsGuestOnOpen = addingGuest
    }

    /**
     * Invite a guest: [join] opens Update booking holding one new place when the booking can still
     * change and the session takes another guest ([UpdateState.takesGuest]); otherwise [otherwise]
     * starts the guest's own booking. The session is read first, and kept for the sheet.
     */
    internal fun inviteGuest(sessionAvailability: String?, join: () -> Unit, otherwise: () -> Unit) {
        val booking = _booking.value
        val sessionId = booking?.sessionId
        if (sessionId == null || !invitesGuestIntoBooking(booking.canUpdate, sessionAvailability)) {
            otherwise()
            return
        }
        viewModelScope.launch {
            val kept = !updateStale && _update.value.session?.id == sessionId
            val state = if (kept) {
                _update.value
            } else {
                val key = keys.key(sessionId)
                val session = suspendRunCatching { sessions.session(sessionId, key) }.getOrNull()
                UpdateState(session = session, holderKey = key)
            }
            if (!state.takesGuest) {
                otherwise()
                return@launch
            }
            // Update opens on the session just read rather than reading it again.
            _update.value = state
            updateStale = false
            addsGuestOnOpen = true
            join()
        }
    }

    fun startUpdate() {
        val addGuest = addsGuestOnOpen
        addsGuestOnOpen = false
        val sessionId = _booking.value?.sessionId ?: return
        // A dismissed sheet keeps its rows: reopened, it picks up the change it was holding.
        val kept = !updateStale && _update.value.session?.id == sessionId
        updateStale = false
        if (kept) {
            if (addGuest) stageGuestOnOpen()
            return
        }
        // Opens on the session as it was last kept (this sheet's last visit, or the booking
        // card's read ahead, [prefetchUpdate]), so the card, steppers and map draw on the first
        // frame; the fresh read follows and is kept for next time.
        val key = keys.key(sessionId)
        _update.value = UpdateState(session = sessions.keptSession(sessionId, key), holderKey = key)
        viewModelScope.launch {
            val session = suspendRunCatching { cachingResponses { sessions.session(sessionId, key) } }.getOrNull()
            _update.update { it.copy(session = session ?: it.session, holderKey = key) }
            if (addGuest) stageGuestOnOpen()
        }
    }

    /**
     * Reads ahead what Update booking opens on — the session as this device books it — while the
     * booking card offers Update, so the sheet's first frame has its card, its ticket types and
     * (with the booked room's kept seats) its map. Kept, never held. iPhone opens on the booked
     * page's own read of the session.
     */
    fun prefetchUpdate() {
        val booking = _booking.value ?: return
        val sessionId = booking.sessionId ?: return
        if (!booking.canUpdate || prefetchedFor == sessionId) return
        prefetchedFor = sessionId
        val key = keys.key(sessionId)
        if (sessions.keptSession(sessionId, key) != null) return
        viewModelScope.launch { suspendRunCatching { cachingResponses { sessions.session(sessionId, key) } } }
    }

    private var prefetchedFor: Id? = null

    private fun stageGuestOnOpen() {
        val before = _update.value
        val after = before.withGuestStaged()
        if (after == before) return
        _update.value = after
        requote()
    }

    /**
     * Marks a place to give back, or keeps it again. Places being added stay: one change can do
     * both. A ticket sold in a set brings the rest of a set with it ([setMates]), since a buyer gives
     * a set back whole.
     */
    fun toggleRemoving(ticket: ManagedTicket) {
        val booking = _booking.value
        _update.update {
            val marking = ticket.id !in it.removing
            val ids = setMates(ticket, booking, it.removing, marking)
            it.copy(removing = if (marking) it.removing + ids else it.removing - ids)
        }
        requoteRelease()
        // The new places are quoted with the marks gone: what they give back can be the credit that
        // pays for them.
        if (_update.value.addedCount > 0) requoteAddition()
    }

    fun setAgeRuleAccepted(accepted: Boolean) {
        _update.update { it.copy(ageRuleAccepted = accepted, ageRuleInvalid = it.ageRuleInvalid && !accepted) }
    }

    /**
     * The seats the map holds for new tickets, as they change. [settled] is the map no longer
     * holding: a + or − still waiting then lost its seat (a refused hold, a failed release), so its
     * staged type change is dropped rather than landing on a later pick.
     */
    fun setSeatPicks(picks: List<PickedSeat>, settled: Boolean = true) {
        val current = _update.value
        val waiting = current.pendingSeatType != null || current.pendingSeatRelease != null
        if (current.seatPicks == picks && !(settled && waiting)) return
        _update.update { it.withSeatPicks(picks, settled) }
        if (current.seatPicks != picks) requoteAddition()
    }

    /** A ticket's + is holding [seatId]: once it lands, it goes on [type]. */
    fun stageSeatTicket(seatId: Id, type: TicketType) {
        _update.update { it.copy(pendingSeatType = seatId to type.id) }
    }

    /** A ticket's − is letting [edge] go: once it has gone, one fewer [type] ticket. */
    fun releaseSeatTicket(type: TicketType, edge: PickedSeat) {
        _update.update { it.copy(pendingSeatRelease = edge.id to type.id) }
    }

    fun setAdding(type: TicketType?, count: Int) {
        _update.update { s ->
            val room = maxOf(0, (s.roomLeft ?: Int.MAX_VALUE) - s.addedCount)
            if (type == null) {
                s.copy(plainAdd = maxOf(0, minOf(count, s.plainAdd + room)))
            } else {
                val clamped = maxOf(0, minOf(count, s.ceiling(type)))
                s.copy(adding = if (clamped == 0) s.adding - type.id else s.adding + (type.id to clamped))
            }
        }
        requoteAddition()
    }

    /** Both halves of the change quoted again: what comes back, and what it costs. */
    fun requote() {
        requoteRelease()
        requoteAddition()
    }

    /** What giving the marked places back returns, quoted on its own. */
    fun requoteRelease() {
        releaseQuoteJob?.cancel()
        val booking = _booking.value ?: return
        val removing = _update.value.removing
        _update.update { it.copy(release = null, releaseFailed = false, quotingRelease = removing.isNotEmpty()) }
        if (removing.isEmpty()) return
        releaseQuoteJob = viewModelScope.launch {
            val quote = suspendRunCatching { repository.releaseQuote(booking.id, removing.toList()) }.getOrNull()
            _update.update { it.copy(release = quote, quotingRelease = false, releaseFailed = quote == null) }
        }
    }

    /** What the new places cost. */
    fun requoteAddition() {
        additionQuoteJob?.cancel()
        val booking = _booking.value ?: return
        val s = _update.value
        _update.update { it.copy(addition = null, additionFailed = false, quotingAddition = s.addedCount > 0) }
        if (s.addedCount == 0) return
        additionQuoteJob = viewModelScope.launch {
            // Quoted as the steppers settle, not on every tap.
            delay(250)
            val quote = suspendRunCatching { repository.additionQuote(booking.id, s.addedCount, s.priceInputs, s.releasingWith) }.getOrNull()
            _update.update { it.copy(addition = quote, quotingAddition = false, additionFailed = quote == null) }
        }
    }

    /**
     * Adds the staged places — paying first with [pay] when they cost something — then gives back
     * the marked ones: in that order, so a payment stopped or refused leaves the party as it was.
     * When the marks' credit is what pays for the new places, the server gives them back first
     * instead, with nothing to charge. [done] runs once the sheet can close.
     */
    fun submitUpdate(
        pay: suspend (clientSecret: String, publishableKey: String, stripeAccountId: String?) -> Boolean?,
        done: () -> Unit,
        onAdded: () -> Unit = {},
    ) {
        val booking = _booking.value ?: return
        val s = _update.value
        viewModelScope.launch {
            _update.update { it.copy(submitting = true, error = null) }
            try {
                val count = s.addedCount
                // A booked party is sent its confirmation again with the new places on it; a
                // queued one hears when it is let in.
                val emailed = booking.status == "confirmed"
                var added: BookingNotice.People? = null
                // The marked places the server gave back first, because their credit paid for the new ones.
                var released = 0
                if (count > 0) {
                    // A queued party is asked when its offer is accepted, and places
                    // already paid for were confirmed before they were paid for.
                    val age = (s.session?.admissionAge as? AdmissionAge.Minimum)
                        ?.takeIf { booking.status == "confirmed" }
                    if (age != null && s.paidPurchase == null && !s.ageRuleAccepted) {
                        _update.update { it.copy(ageRuleInvalid = true, ageRuleNudge = it.ageRuleNudge + 1) }
                        return@launch
                    }
                    val outcome = addPlaces(
                        paidPurchase = s.paidPurchase,
                        publishableKey = s.session?.stripePublishableKey,
                        add = {
                            repository.addSeats(
                                booking.id,
                                count,
                                s.priceInputs,
                                s.holderKey.takeIf { s.addsSeats },
                                ageRuleAccepted = if (age != null) true else null,
                                releasing = s.releasingWith,
                            )
                        },
                        pay = pay,
                        complete = { repository.completeAddition(it) },
                        remember = { purchase -> _update.update { it.copy(paidPurchase = purchase) } },
                    )
                    when (outcome) {
                        is PlacesAdded.Added -> {
                            released = outcome.released
                            onAdded()
                            // Said once it is paid, as the booked screen says it of a new booking.
                            added = BookingNotice.People(
                                if (emailed) R.string.manage_update_toast_added_emailed else R.string.manage_update_toast_added,
                                count,
                            )
                            _update.update { it.afterPlacesAdded(outcome.released) }
                        }
                        PlacesAdded.Canceled -> return@launch
                        PlacesAdded.PaymentsUnavailable -> {
                            _update.update { it.copy(error = UiText.Res(R.string.session_payments_unavailable)) }
                            return@launch
                        }
                        is PlacesAdded.Failed -> {
                            // Given back first, then refused: the marks have gone all the same.
                            if (outcome.released > 0) {
                                _update.update { it.copy(removing = emptySet(), release = null) }
                                changed(BookingNotice.People(R.string.manage_update_toast, outcome.released))
                                updateStale = false
                                requote()
                            }
                            _update.update { it.copy(error = outcome.message.orUiText(R.string.manage_error_generic)) }
                            return@launch
                        }
                    }
                }
                if (released > 0) {
                    changed(BookingNotice.Joined(listOf(added!!, BookingNotice.People(R.string.manage_update_toast, released))))
                    done()
                    return@launch
                }
                if (s.removing.isNotEmpty()) {
                    val error = suspendRunCatching { repository.cancelSeats(booking.id, s.removing.toList()) }
                        .fold({ it?.orUiText(R.string.manage_error_generic) }, { it.toUiText(R.string.manage_error_generic) })
                    if (error != null) {
                        // The new places joined, the marked ones didn't go: say what was added,
                        // keep the marks staged on the booking as it now is, and say why.
                        if (added != null) {
                            changed(added)
                            updateStale = false
                            requoteRelease()
                        }
                        _update.update { it.copy(error = error) }
                        return@launch
                    }
                    changed(
                        if (added != null) {
                            BookingNotice.Joined(listOf(added, BookingNotice.People(R.string.manage_update_toast, s.removing.size)))
                        } else {
                            BookingNotice.People(R.string.manage_update_toast, s.removing.size)
                        },
                    )
                    done()
                    return@launch
                }
                if (added != null) {
                    changed(added)
                    done()
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                // A paid purchase stays remembered: the retry only completes it.
                _update.update { it.copy(error = e.toUiText(R.string.manage_error_generic)) }
            } finally {
                _update.update { it.copy(submitting = false) }
            }
        }
    }

    // endregion

    // region Reschedule

    data class RescheduleState(
        val slots: List<Pair<Instant, Instant>>? = null,
        val failed: Boolean = false,
        val moving: Boolean = false,
        val error: String? = null,
    )

    private val _reschedule = MutableStateFlow(RescheduleState())
    val reschedule: StateFlow<RescheduleState> = _reschedule.asStateFlow()

    fun loadSlots(from: Instant, to: Instant) {
        val booking = _booking.value ?: return
        _reschedule.update { it.copy(slots = null, failed = false) }
        viewModelScope.launch {
            suspendRunCatching { repository.rescheduleSlots(booking.id, from, to) }
                .onSuccess { slots -> _reschedule.update { it.copy(slots = slots) } }
                .onFailure { _reschedule.update { it.copy(failed = true) } }
        }
    }

    fun moveTo(startAt: Instant, done: () -> Unit) {
        val booking = _booking.value ?: return
        viewModelScope.launch {
            _reschedule.update { it.copy(moving = true, error = null) }
            try {
                val error = repository.reschedule(booking.id, startAt)
                if (error != null) {
                    _reschedule.update { it.copy(error = error) }
                } else {
                    changed(BookingNotice.Res(R.string.reschedule_moved, listOf(MOVED_FORMAT.withZone(java.time.ZoneId.systemDefault()).format(startAt))))
                    done()
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _reschedule.update { it.copy(error = "") }
            } finally {
                _reschedule.update { it.copy(moving = false) }
            }
        }
    }

    // endregion

    // region Change spot

    fun changeSpot(spot: Id, label: String, holderKey: String, onError: (String) -> Unit, done: () -> Unit) {
        val booking = _booking.value ?: return
        viewModelScope.launch {
            _working.value = true
            try {
                repository.changeSpot(booking.id, spot, holderKey)
                    .onSuccess { newLabel ->
                        changed(BookingNotice.Res(R.string.change_spot_toast, listOf(newLabel ?: label)))
                        done()
                    }
                    .onFailure { onError(it.message.orEmpty()) }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                onError(e.message.orEmpty())
            } finally {
                _working.value = false
            }
        }
    }

    // endregion

    // region Tickets

    private val _downloadingPdf = MutableStateFlow(false)
    /** The tickets' PDF is on its way down. */
    val downloadingPdf: StateFlow<Boolean> = _downloadingPdf.asStateFlow()

    /**
     * Downloads the tickets' PDF with the viewer's session into [directory]
     * (named as the server names it), then hands the file to [then]; a failure
     * is the web's "Couldn't make your tickets' PDF".
     */
    fun downloadTicketsPdf(directory: java.io.File, then: (java.io.File) -> Unit) {
        val booking = _booking.value ?: return
        val url = booking.ticketsPdfUrl ?: return
        if (_downloadingPdf.value) return
        viewModelScope.launch {
            _downloadingPdf.value = true
            try {
                val download = repository.ticketsPdf(url)
                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    directory.mkdirs()
                    java.io.File(directory, TicketPdfFiles.fileName(download.filename)).apply { writeBytes(download.bytes) }
                }
                then(file)
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _notice.value = BookingNotice.Res(
                    if (booking.tickets.size == 1) R.string.tickets_pdf_failed_one else R.string.tickets_pdf_failed_other,
                )
            } finally {
                _downloadingPdf.value = false
            }
        }
    }

    fun shareTicket(ticket: ManagedTicket, then: (String) -> Unit) {
        viewModelScope.launch {
            _working.value = true
            try {
                repository.shareTicket(ticket.id)
                    .onSuccess { url ->
                        then(url)
                        _booking.value?.id?.let { id -> suspendRunCatching { repository.booking(id) }.onSuccess { _booking.value = it } }
                    }
                    .onFailure { _notice.value = BookingNotice.Res(R.string.tickets_share_load_error) }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _notice.value = BookingNotice.Res(R.string.tickets_share_load_error)
            } finally {
                _working.value = false
            }
        }
    }

    fun sendTicket(ticket: ManagedTicket, title: String, email: String, onError: (String) -> Unit, done: () -> Unit) {
        viewModelScope.launch {
            _working.value = true
            try {
                val error = repository.sendTicket(ticket.id, email)
                if (error != null) onError(error) else {
                    changed(BookingNotice.Res(R.string.tickets_share_sent_toast, listOf(title)))
                    done()
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                onError(e.message.orEmpty())
            } finally {
                _working.value = false
            }
        }
    }

    /** Turns a ticket's link off; throws the refusal so the confirmation reports it. */
    suspend fun stopSharingNow(ticket: ManagedTicket) {
        repository.stopSharing(ticket.id)?.let { throw UserFacingException(it) }
        _booking.value?.id?.let { id -> suspendRunCatching { repository.booking(id) }.onSuccess { _booking.value = it } }
        onChanged()
    }

    // endregion
}

// Lazy: building it asks the platform for the pattern.
private val MOVED_FORMAT: DateTimeFormatter by lazy { localizedFormatter("yMMMdjmm") }

/**
 * [ticket], and on a group rate the rest of a set with it: marking one marks that many of the same
 * price — the others from the end of the list, never the booker's own or one already through the
 * door — and undoing one undoes as many. A ticket handed to a friend breaks a set, so seven left of
 * two sets of four mark the three left of the broken one first, then whole sets. The web's
 * `toggleSeat`.
 */
/**
 * Invite a guest is Bring a guest reached from the booking card: it joins the booking — Update
 * booking, opened holding one new place — while the booking can still change and the session has
 * room. Sold out, the guest's own booking (the waitlist) is the app's to start. The web's
 * `addGuestSheet`.
 */
internal fun invitesGuestIntoBooking(canUpdate: Boolean, sessionAvailability: String?): Boolean =
    canUpdate && sessionAvailability != "soldOut"

/**
 * A new place's number, counted on from the places the booking already holds: a party of three
 * adding two reads "Guest 4" and "Guest 5", never a second "Guest 2" beside the one it has. It is
 * the number the place keeps once it is the booking's. The web's `newSeat`.
 */
internal fun newGuestNumber(index: Int, held: Int): Int = held + index + 1

internal fun setMates(ticket: ManagedTicket, booking: ManagedBooking?, removing: Set<Id>, marking: Boolean): Set<Id> {
    val priceId = ticket.priceId
    if (ticket.quantityStep <= 1 || priceId == null || booking == null) return setOf(ticket.id)
    val others = booking.tickets.filter {
        it.id != ticket.id && it.priceId == priceId && !it.checkedIn &&
            !(it.participantId != null && it.participantId == booking.bookerParticipantId) &&
            (it.id in removing) != marking
    }
    val held = booking.tickets.filter { it.priceId == priceId }
    val broken = held.size % ticket.quantityStep
    val marked = held.count { it.id in removing }
    val count = if (broken > 0 && marked == (if (marking) 0 else broken)) broken else ticket.quantityStep
    return setOf(ticket.id) + others.asReversed().take(count - 1).map { it.id }
}
