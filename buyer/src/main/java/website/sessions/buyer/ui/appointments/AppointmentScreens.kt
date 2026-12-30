package website.sessions.buyer.ui.appointments

import androidx.compose.runtime.saveable.rememberSaveable
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.util.listedNames
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.cachingResponses
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.buyer.ui.util.businessCurrency
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInPurpose
import website.sessions.buyer.app.SignInIntent
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.EmptyState
import website.sessions.core.design.InlineError
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.core.model.Id
import website.sessions.core.util.Money
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.rememberDateFormatters
import website.sessions.core.util.stringsLocale
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.buyer.data.checkoutTaxRows
import website.sessions.buyer.ui.checkout.CheckoutTrayBar
import website.sessions.core.design.SummaryToggleRow
import website.sessions.core.design.SummaryTrayScaffold
import website.sessions.buyer.data.AppointmentCheckoutResult
import website.sessions.buyer.data.AppointmentPricing
import website.sessions.buyer.data.AppointmentSlots
import website.sessions.buyer.data.AppointmentQuote
import website.sessions.buyer.data.AppointmentSelection
import website.sessions.buyer.data.AppointmentsRepository
import website.sessions.buyer.data.BookableActivity
import website.sessions.buyer.data.BookingCreditOption
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.buyer.ui.checkout.GuestBuyerForm
import website.sessions.buyer.ui.checkout.GuestAccountOfferCard
import website.sessions.buyer.ui.checkout.GuestAccountOfferKind
import website.sessions.buyer.app.CompletedGuest
import website.sessions.buyer.data.GuestBuyer
import website.sessions.buyer.data.BookingSlot
import website.sessions.buyer.data.RegistrationFormState
import website.sessions.buyer.data.RemainingCount
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.checkout.CheckoutPaymentSection
import website.sessions.buyer.data.TestCard
import website.sessions.buyer.ui.sessions.PayOption
import website.sessions.buyer.ui.sessions.PayWithList
import website.sessions.buyer.ui.sessions.heldGiftCardLine
import website.sessions.buyer.data.HeldGiftCard
import website.sessions.buyer.data.HeldGiftCardSplit
import website.sessions.buyer.ui.leagues.toServerUiText
import website.sessions.buyer.ui.registration.RegistrationBlocksForm
import website.sessions.buyer.ui.rememberViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import android.text.format.DateFormat

object BookingRoutes {
    const val BOOKING = "booking/{id}"
    fun booking(id: Id) = "booking/${android.net.Uri.encode(id.raw)}"
}

/** A price, or the localized "Free" for zero. */
@Composable
private fun money(subunits: Int) = Money.formatOrFree(subunits, stringResource(R.string.common_free), businessCurrency())

// region View models

class BookingSectionViewModel(private val repository: AppointmentsRepository) : ViewModel() {
    private val _activities = MutableStateFlow<List<BookableActivity>>(emptyList())
    val activities: StateFlow<List<BookableActivity>> = _activities.asStateFlow()

    fun load(handle: String) {
        // The services kept from the last visit draw with the page; the fresh list follows.
        if (_activities.value.isEmpty()) fromResponseCache { repository.bookableActivities(handle) }?.let { _activities.value = it }
        viewModelScope.launch {
            suspendRunCatching { cachingResponses { repository.bookableActivities(handle) } }.onSuccess { _activities.value = it }
        }
    }
}

/** Services, day, slot and checkout for one bookable activity — the web's booking grid and sheet. */
class AppointmentBookingViewModel(private val repository: AppointmentsRepository) : ViewModel() {
    data class State(
        val activity: BookableActivity,
        val primaryId: Id?,
        val addOnIds: Set<Id> = emptySet(),
        val day: LocalDate,
        val slots: List<BookingSlot> = emptyList(),
        /** The server's next opening past the loaded week. */
        val nextAvailabilityAfterWindow: Instant? = null,
        val loadingSlots: Boolean = false,
        val slot: BookingSlot? = null,
        val creditId: Id? = null,
        val tipPercent: Int = 0,
        val form: RegistrationFormState,
        val quote: AppointmentQuote? = null,
        val submitting: Boolean = false,
        val booked: Boolean = false,
        /** Couldn't load the week's times. */
        val slotsError: UiText? = null,
        /** The checkout's own failure, shown in the checkout sheet. */
        val error: UiText? = null,
        /** A signed-out buyer's details, at a business that takes guests. */
        val guest: GuestBuyer? = null,
        /** Checking out as that guest — set when the checkout opens signed out. */
        val asGuest: Boolean = false,
        /** Who booked as a guest, snapshotted as it landed, for the account offer; null signed in. */
        val completedGuest: CompletedGuest? = null,
        /** The gift cards the signed-in buyer holds at this business that can pay. */
        val heldGiftCards: List<HeldGiftCard> = emptyList(),
        /** The buyer's pick: true pays with the held gift card, false doesn't; null until they pick. */
        val giftCardChosen: Boolean? = null,
    ) {
        /** Where "Next available" goes from [day]: a later open day in the loaded week first. */
        fun nextAvailability(zone: java.time.ZoneId): Instant? =
            AppointmentSlots.nextOpening(day, slots, nextAvailabilityAfterWindow, zone)

        val durationMinutes get() = AppointmentPricing.durationMinutes(activity, primaryId, addOnIds)
        val basePrice get() = AppointmentPricing.basePrice(activity, primaryId, addOnIds)
        val increments get() = AppointmentPricing.increments(activity, primaryId, addOnIds)

        /**
         * A pass or membership spends its credit cost for every increment the booking
         * occupies — what the server debits — so it's offered only while it holds enough
         * for all of them. A menu-priced booking takes no pass: the server offers none and
         * checkout refuses one.
         */
        val creditOptions
            get() = if (activity.pricingMode != BookableActivity.PricingMode.Duration) emptyList()
            else BookingCreditOption.offered(activity.creditOptions, increments, places = 1)
        val tipAmount: Int?
            get() = if (activity.acceptsTips && creditId == null && tipPercent > 0) basePrice * tipPercent / 100 else null

        /**
         * What the booking charges before any gift card, whichever way it is paid — the quote's
         * total, tax and tip in, once it lands — so choosing the gift card or a pass can't take it away.
         */
        val chargeBeforeGiftCard: Int get() = quote?.total ?: (basePrice + (tipAmount ?: 0))

        /**
         * The gift card the buyer holds here that this checkout offers — the best of them, as a
         * product's checkout picks — never to a guest, nor on a booking billed later (no money moves
         * now), nor on a free one.
         */
        val heldGiftCard: HeldGiftCard?
            get() = if (asGuest || activity.defersPayment || basePrice <= 0) null
            else HeldGiftCard.preferred(heldGiftCards, chargeBeforeGiftCard)

        /**
         * Paying with the held gift card: chosen by default, even when it covers only part (the card
         * takes the rest). Picking the card, or a pass or membership, spends none.
         */
        val paysWithGiftCard: Boolean get() = creditId == null && heldGiftCard != null && (giftCardChosen ?: true)

        /** What the held gift card pays of the charge, and what it leaves to the card. */
        val giftCardSplit: HeldGiftCardSplit? get() = heldGiftCard?.split(chargeBeforeGiftCard)

        /** What the card is charged now: the charge, less what the gift card pays while it does. */
        val amountDue: Int
            get() = if (paysWithGiftCard) giftCardSplit?.remainder ?: chargeBeforeGiftCard else chargeBeforeGiftCard
        val serviceIds: List<Id>?
            get() = if (activity.pricingMode != BookableActivity.PricingMode.Services) null
            else listOfNotNull(primaryId) + activity.addOns.map { it.id }.filter { it in addOnIds }
        val canSubmit get() = !submitting && !booked && slot != null && form.isComplete &&
            (activity.pricingMode == BookableActivity.PricingMode.Duration || primaryId != null) &&
            (!asGuest || guest?.isComplete == true)
    }

    private val _status = MutableStateFlow<LoadStatus<Unit>>(LoadStatus.Idle)
    val status: StateFlow<LoadStatus<Unit>> = _status.asStateFlow()
    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    /** Paid for but not fulfilled; the next submit only completes it — minting again would charge twice. */
    private var paidPurchaseId: Id? = null
    private var windowStart: LocalDate = LocalDate.now()
    private var slotJob: Job? = null
    private var quoteJob: Job? = null
    private val zone get() = java.time.ZoneId.systemDefault()

    /** A slot the opener picked already (Sessions Kit's `SessionsSheet(activity, start)`), chosen once the times load. */
    private var pendingStart: Instant? = null

    fun load(handle: String, activityId: String, initialStart: Instant? = null) {
        if (_state.value != null) return
        pendingStart = initialStart
        _status.value = LoadStatus.Loading
        viewModelScope.launch {
            try {
                val activity = repository.bookableActivities(handle).firstOrNull { it.id.raw == activityId }
                    ?: error("This service isn’t available")
                _state.value = State(
                    activity = activity,
                    primaryId = activity.primaryServices.firstOrNull()?.id,
                    day = initialStart?.atZone(zone)?.toLocalDate() ?: LocalDate.now(),
                    form = RegistrationFormState(activity.blocks),
                    guest = GuestBuyer.from(activity.guestCheckout),
                )
                _status.value = LoadStatus.Loaded(Unit)
                reloadSlots(force = true)
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _status.value = LoadStatus.Failed(e.message ?: "Couldn’t load this service")
            }
        }
    }

    fun selectPrimary(id: Id) {
        _state.update { it?.copy(primaryId = id, slot = null) }
        reloadSlots(force = true)
    }

    fun toggleAddOn(id: Id) {
        _state.update { s -> s?.copy(addOnIds = if (id in s.addOnIds) s.addOnIds - id else s.addOnIds + id, slot = null) }
        reloadSlots(force = true)
    }

    fun selectDay(day: LocalDate) {
        _state.update { it?.copy(day = day, slot = null) }
        reloadSlots(force = false)
    }

    fun selectSlot(slot: BookingSlot) {
        _state.update { it?.copy(slot = slot) }
        requote()
    }

    /** Pays with the card ([id] null) or a held pass or membership: either spends no gift card. */
    fun selectCredit(id: Id?) {
        _state.update { it?.copy(creditId = id, giftCardChosen = false) }
        requote()
    }

    /** Pays with the gift card the buyer holds here; the card takes what it leaves. */
    fun selectGiftCard() {
        _state.update { it?.copy(creditId = null, giftCardChosen = true) }
        requote()
    }

    /**
     * Reads the gift cards the signed-in buyer holds at this business, as the checkout opens (a
     * buyer may have just signed in), and prices the booking with the one that pays.
     */
    fun loadHeldGiftCards() {
        val s = _state.value ?: return
        if (s.asGuest) return
        viewModelScope.launch {
            val cards = repository.heldGiftCards(s.activity.businessId)
            _state.update { it?.copy(heldGiftCards = cards) }
            if (cards.isNotEmpty()) requote()
        }
    }

    fun selectTip(percent: Int) {
        _state.update { it?.copy(tipPercent = percent) }
        requote()
    }

    fun updateForm(form: RegistrationFormState) = _state.update { it?.copy(form = form) }

    /**
     * Jumps to the day "Next available" names. [displayZone] is the zone the
     * screen draws the strip and the button's label in (the business's), so
     * the day it lands on is the day the label promised.
     */
    fun showNextAvailability(displayZone: java.time.ZoneId) {
        val next = _state.value?.nextAvailability(displayZone) ?: return
        selectDay(next.atZone(displayZone).toLocalDate())
    }

    private fun reloadSlots(force: Boolean) {
        val s = _state.value ?: return
        val inWindow = !s.day.isBefore(windowStart) && s.day.isBefore(windowStart.plusDays(7))
        if (!force && inWindow) return
        if (!inWindow) windowStart = s.day
        slotJob?.cancel()
        _state.update { it?.copy(loadingSlots = true) }
        slotJob = viewModelScope.launch {
            try {
                val from = windowStart.atStartOfDay(zone).toInstant()
                val window = repository.slots(s.activity.id, from, from.plusSeconds(7 * 86_400L), _state.value?.serviceIds)
                _state.update { it?.copy(slots = window.slots, nextAvailabilityAfterWindow = window.nextAvailability, loadingSlots = false, slotsError = null) }
                pendingStart?.let { start ->
                    pendingStart = null
                    window.slots.firstOrNull { it.startAt == start }?.let(::selectSlot)
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it?.copy(loadingSlots = false, slotsError = e.toServerUiText(R.string.appointments_slots_error)) }
            }
        }
    }

    private fun selection(s: State): AppointmentSelection? {
        val slot = s.slot ?: return null
        return AppointmentSelection(
            s.activity, slot.startAt, s.serviceIds, s.creditId?.takeIf { id -> s.creditOptions.any { it.id == id } }, s.tipAmount, s.form.formData(),
            buyer = if (s.asGuest) s.guest?.input else null,
            previewBuyer = if (s.asGuest) s.guest?.previewInput else null,
            giftCardCode = s.heldGiftCard?.code?.takeIf { s.paysWithGiftCard },
        )
    }

    /** Whether the checkout that's opening is a guest's (signed out, business takes guests). */
    fun setAsGuest(asGuest: Boolean) = _state.update { it?.copy(asGuest = asGuest && it.guest != null) }

    fun updateGuest(guest: GuestBuyer) {
        val emailChanged = _state.value?.guest?.email != guest.email
        _state.update { it?.copy(guest = guest) }
        if (emailChanged) requote()
    }

    fun requote() {
        quoteJob?.cancel()
        val s = _state.value ?: return
        val selection = selection(s)
        if (selection == null || s.creditId != null) {
            _state.update { it?.copy(quote = null) }
            return
        }
        quoteJob = viewModelScope.launch {
            delay(250)
            val quote = runCatching { repository.quote(selection) }.getOrNull()
            _state.update { it?.copy(quote = quote) }
        }
    }

    fun submit(pay: suspend (clientSecret: String, stripeAccountId: String?) -> CheckoutOutcome) {
        val s = _state.value ?: return
        val selection = selection(s) ?: return
        if (!s.canSubmit) return
        _state.update { it?.copy(submitting = true, error = null) }
        paidPurchaseId?.let { purchase ->
            viewModelScope.launch { fulfil(purchase) }
            return
        }
        viewModelScope.launch {
            try {
                when (val result = repository.checkout(selection, s.quote?.taxCalculationId)) {
                    is AppointmentCheckoutResult.Failed -> fail(result.message.orUiText(R.string.design_generic_error))
                    is AppointmentCheckoutResult.Completed -> _state.update { it?.copy(submitting = false, booked = true, completedGuest = CompletedGuest.of(it.asGuest, it.guest)) }
                    is AppointmentCheckoutResult.NeedsPayment -> when (val outcome = pay(result.clientSecret, result.stripeAccountId)) {
                        is CheckoutOutcome.Completed -> fulfil(result.purchaseId)
                        is CheckoutOutcome.Canceled -> _state.update { it?.copy(submitting = false) }
                        is CheckoutOutcome.Failed -> fail(outcome.message.orUiText(R.string.common_payment_failed))
                    }
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                fail(e.toServerUiText(R.string.design_generic_error))
            }
            // The challenge token is single use: once a checkout minted with it
            // didn't complete, the next attempt needs a fresh one.
            _state.update { st -> if (st != null && st.asGuest && !st.booked) st.copy(guest = st.guest?.resetChallenge()) else st }
        }
    }

    private suspend fun fulfil(purchaseId: Id) {
        try {
            repository.complete(purchaseId)
            paidPurchaseId = null
            _state.update { it?.copy(submitting = false, booked = true, completedGuest = CompletedGuest.of(it.asGuest, it.guest)) }
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            paidPurchaseId = purchaseId
            fail(e.toServerUiText(R.string.appointments_booking_unfinished))
        }
    }

    private fun fail(message: UiText) = _state.update { it?.copy(submitting = false, error = message) }
}

// endregion

// region Section

/** "Book a time": the business's bookable activities with a practitioner filter. */
@Composable
fun BookingSection(handle: String, navController: NavController, modifier: Modifier = Modifier) {
    val container = Deps.current
    val vm = rememberViewModel { BookingSectionViewModel(container.appointments) }
    val activities by vm.activities.collectAsState()
    LaunchedEffect(handle) { vm.load(handle) }
    BookingList(activities, navController, modifier)
}

@Composable
fun BookingList(activities: List<BookableActivity>, navController: NavController, modifier: Modifier = Modifier) {
    if (activities.isEmpty()) return
    val brand = LocalBrandTheme.current
    var filter by remember { mutableStateOf<Id?>(null) }
    val practitioners = activities.flatMap { it.practitioners }.distinctBy { it.id }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader(stringResource(R.string.appointments_title), subtitle = stringResource(R.string.appointments_subtitle))
        if (practitioners.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Chip(stringResource(R.string.appointments_all_practitioners), filter == null) { filter = null }
                practitioners.forEach { p -> key(p.id.raw) { Chip(p.name, filter == p.id) { filter = p.id } } }
            }
        }
        activities.filter { a -> filter == null || a.practitioners.any { it.id == filter } }.forEach { activity ->
            key(activity.id.raw) {
            SessionsCard(Modifier.fillMaxWidth().clickable { navController.navigate(BookingRoutes.booking(activity.id)) }, padding = Spacing.md) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(64.dp).clip(brand.radii.nested.smShape).background(brand.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (activity.imageUrl != null) {
                            AsyncImage(model = activity.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp))
                        } else {
                            Icon(Icons.Filled.EventAvailable, contentDescription = null, tint = brand.accentText)
                        }
                    }
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(activity.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                        if (activity.practitioners.isNotEmpty()) {
                            Text(listedNames(activity.practitioners.map { it.name }, narrow = true), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
                        }
                        pricingSummary(activity)?.let {
                            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                }
            }
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .clip(brand.radii.roundShape)
            .background(if (selected) brand.accent else brand.surfacePrimaryBackground)
            .border(BorderStroke(1.dp, if (selected) brand.accent else brand.surfacePrimaryBorder), brand.radii.roundShape)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
    ) {
        Text(label, style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold), color = if (selected) brand.accentOn else brand.surfacePrimaryText)
    }
}

// endregion

// region Booking screen

/**
 * "From $45" / "$40 per 30 min" / "30 min · Free" in the person's language —
 * [AppointmentPricing.summary]'s wording, localized.
 */
@Composable
private fun pricingSummary(activity: BookableActivity): String? = when (activity.pricingMode) {
    BookableActivity.PricingMode.Services -> activity.primaryServices.minOfOrNull { it.price }
        ?.let { stringResource(R.string.appointments_from_price, money(it)) }
    BookableActivity.PricingMode.Duration -> {
        val minutes = activity.incrementMinutes * maxOf(activity.minIncrements, 1)
        if (activity.pricePerIncrement == 0) {
            stringResource(R.string.appointments_duration_free, minutes)
        } else {
            stringResource(R.string.appointments_per_increment, money(activity.pricePerIncrement), activity.incrementMinutes)
        }
    }
}

/** "10-class pack · 10 left", or "· uses 3 of 10 left" — [BookingCreditOption.label], localized. */
@Composable
private fun creditLabel(option: BookingCreditOption, units: Int): String =
    creditBalance(option, units)?.let { "${option.name} · $it" } ?: option.name

/**
 * What a pass or membership holds for this booking, on its own: "3 left", "uses 3 of 10 left" when
 * it spends more than one credit, or null for an unlimited one. iPhone's `creditBalance`.
 */
@Composable
internal fun creditBalance(option: BookingCreditOption, units: Int): String? {
    val remaining = option.creditsRemaining ?: return null
    val spent = option.credits(units)
    return if (spent > 1) {
        pluralStringResource(R.plurals.appointments_credits_uses, remaining, spent, remaining)
    } else {
        pluralStringResource(R.plurals.appointments_credits_left, remaining, remaining)
    }
}

/** A date in the person's locale's own order, from a skeleton such as `EEEMMMd`. */
@Composable
private fun rememberDatePattern(skeleton: String): DateTimeFormatter {
    val locale = stringsLocale()
    return remember(locale, skeleton) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppointmentBookingScreen(
    activityId: String,
    navController: NavController,
    /** A slot already chosen (Sessions Kit's `SessionsSheet(activity, start)`): the screen opens on its day, with it picked. */
    initialStart: Instant? = null,
) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val handle = LocalBusiness.current.requireHandle
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { AppointmentBookingViewModel(container.appointments) }
    val status by vm.status.collectAsState()
    val state by vm.state.collectAsState()
    var checkingOut by remember { mutableStateOf(false) }
    val formatters = rememberDateFormatters(chrome?.timezone)
    val weekday = rememberDatePattern("EEE")
    val dayTitle = rememberDatePattern("EEEEMMMMd")
    val shortDay = rememberDatePattern("EEEMMMd")

    LaunchedEffect(handle, activityId) { vm.load(handle, activityId, initialStart) }

    ScreenScaffold(
        // The activity's name, a skeleton until it loads (an action word only if it can't).
        title = state?.activity?.name ?: if (status is LoadStatus.Failed) stringResource(R.string.appointments_book_title) else null,
        onBack = { navController.popBackStack() },
    ) { padding ->
        LoadStateContent(
            status,
            onRetry = { vm.load(handle, activityId) },
            skeleton = { AppointmentBookingSkeleton() },
            modifier = Modifier.padding(padding),
        ) {
            val s = state ?: return@LoadStateContent
            Column {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xl),
                ) {
                    s.activity.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                    }
                    if (s.activity.practitioners.isNotEmpty()) {
                        Text(
                            stringResource(R.string.appointments_with, listedNames(s.activity.practitioners.map { it.name })),
                            style = SessionsType.rowTitle,
                            color = brand.surfacePrimaryText,
                        )
                    }
                    if (s.activity.pricingMode == BookableActivity.PricingMode.Services) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            SectionHeader(stringResource(R.string.appointments_service))
                            s.activity.primaryServices.forEach { service ->
                                key(service.id.raw) {
                                    ServiceRow(service.name, service.description, money(service.price), service.durationMinutes, s.primaryId == service.id, radio = true) {
                                        vm.selectPrimary(service.id)
                                    }
                                }
                            }
                            if (s.activity.addOns.isNotEmpty()) {
                                Text(
                                    stringResource(R.string.appointments_add_ons),
                                    style = SessionsType.rowTitleStrong,
                                    color = brand.surfacePrimaryText,
                                    modifier = Modifier.padding(top = Spacing.sm),
                                )
                                s.activity.addOns.forEach { service ->
                                    key(service.id.raw) {
                                        ServiceRow(
                                            service.name,
                                            service.description,
                                            stringResource(R.string.appointments_add_on_price, money(service.price)),
                                            service.durationMinutes,
                                            service.id in s.addOnIds,
                                            radio = false,
                                        ) {
                                            vm.toggleAddOn(service.id)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        SectionHeader(stringResource(R.string.appointments_choose_time))
                        val openDays = s.slots.map { it.startAt.atZone(formatters.zone).toLocalDate() }.toSet()
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            (0L until 28L).map { LocalDate.now().plusDays(it) }.forEach { day ->
                                key(day.toEpochDay()) {
                                    val selected = day == s.day
                                    Column(
                                        Modifier
                                            .width(48.dp)
                                            .clip(brand.radii.mdShape)
                                            .background(if (selected) brand.accent else brand.surfacePrimaryBackground)
                                            .clickable { vm.selectDay(day) }
                                            .padding(vertical = Spacing.sm),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        val color = if (selected) brand.accentOn else brand.surfacePrimaryText
                                        Text(day.format(weekday), style = SessionsType.caption, color = color)
                                        Text("${day.dayOfMonth}", style = SessionsType.rowTitleStrong, color = color)
                                        Box(
                                            Modifier
                                                .size(5.dp)
                                                .clip(brand.radii.roundShape)
                                                .background(
                                                    when {
                                                        day !in openDays -> Color.Transparent
                                                        selected -> brand.accentOn
                                                        else -> brand.accent
                                                    },
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                        Text(s.day.format(dayTitle), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                        val daySlots = s.slots.filter { it.startAt.atZone(formatters.zone).toLocalDate() == s.day }
                        when {
                            s.loadingSlots && daySlots.isEmpty() -> SlotSkeletons()
                            daySlots.isEmpty() && s.slotsError == null -> EmptyState(
                                title = stringResource(R.string.appointments_no_times),
                                icon = Icons.Outlined.EventBusy,
                                compact = true,
                            ) {
                                s.nextAvailability(formatters.zone)?.let { next ->
                                    SessionsButton(
                                        stringResource(R.string.appointments_next_available, shortDay.format(next.atZone(formatters.zone))),
                                        onClick = { vm.showNextAvailability(formatters.zone) },
                                        variant = ButtonVariant.Secondary,
                                        fullWidth = false,
                                    )
                                }
                            }
                            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                daySlots.forEach { slot ->
                                    key(slot.startAt.toEpochMilli()) {
                                        val selected = s.slot == slot
                                        Column(
                                            Modifier
                                                .width(96.dp)
                                                .clip(brand.radii.smShape)
                                                .background(if (selected) brand.accent else brand.accent.copy(alpha = 0.1f))
                                                .clickable { vm.selectSlot(slot) }
                                                .padding(vertical = Spacing.sm),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            val color = if (selected) brand.accentOn else brand.accent
                                            Text(formatters.time(slot.startAt), style = SessionsType.rowTitleStrong, color = color)
                                            if (slot.spotsRemaining != null && slot.capacity != null && slot.spotsRemaining < slot.capacity &&
                                                RemainingCount.isShown(slot.spotsRemaining, slot.capacity)
                                            ) {
                                                Text(
                                                    pluralStringResource(R.plurals.appointments_spots_left, slot.spotsRemaining, slot.spotsRemaining),
                                                    style = SessionsType.caption,
                                                    color = color,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        InlineError(s.slotsError?.resolve())
                    }
                }
                Column(Modifier.background(brand.surfacePrimaryBackground).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Row {
                        Text(
                            stringResource(R.string.appointments_minutes, s.durationMinutes),
                            style = SessionsType.rowSubtitle,
                            color = brand.surfacePrimaryTextSubdued,
                            modifier = Modifier.weight(1f),
                        )
                        Text(money(s.basePrice), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    }
                    // Signed out, Continue signs the viewer in first and then
                    // opens the checkout for the same slot — same label, no
                    // second tap.
                    SessionsButton(
                        stringResource(R.string.common_continue),
                        onClick = {
                            // Signed out at a business that takes guests, the
                            // checkout collects their details instead.
                            if (container.session.currentUser == null && s.guest != null) {
                                vm.setAsGuest(true)
                                checkingOut = true
                            } else {
                                container.session.whenSignedIn(
                                    SignInIntent.Purpose(SignInPurpose.book(s.activity.name, s.activity.businessName)),
                                ) {
                                    vm.setAsGuest(false)
                                    checkingOut = true
                                }
                            }
                        },
                        enabled = s.slot != null,
                    )
                }
            }
            if (checkingOut) {
                AppointmentCheckoutSheet(vm, formatters, onDismiss = { checkingOut = false })
            }
        }
    }
}

/** A row of slot-pill placeholders, sized like the real 96dp time pills. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotSkeletons() {
    val brand = LocalBrandTheme.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        repeat(6) { index ->
            key(index) {
                Box(Modifier.width(96.dp)) {
                    Box(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), contentAlignment = Alignment.Center) {
                        Text("0", style = SessionsType.rowTitleStrong, color = Color.Transparent)
                    }
                    SkeletonView(Modifier.matchParentSize(), brand.radii.smShape)
                }
            }
        }
    }
}

/** The booking screen's loading state: description, the day strip, slots and the footer, as placeholders. */
@Composable
private fun AppointmentBookingSkeleton() {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            SkeletonText(34, SessionsType.rowSubtitle, lines = 2)
            SkeletonText(18, SessionsType.rowTitle)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SectionHeader(stringResource(R.string.appointments_choose_time))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    repeat(6) { index ->
                        key(index) {
                            Column(
                                Modifier
                                    .width(48.dp)
                                    .clip(brand.radii.mdShape)
                                    .background(brand.surfacePrimaryBackground)
                                    .padding(vertical = Spacing.sm),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                SkeletonText(3, SessionsType.caption)
                                SkeletonText(2, SessionsType.rowTitleStrong)
                                Spacer(Modifier.size(5.dp))
                            }
                        }
                    }
                }
                SkeletonText(16, SessionsType.rowTitleStrong)
                SlotSkeletons()
            }
        }
        Column(Modifier.background(brand.surfacePrimaryBackground).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row {
                SkeletonText(6, SessionsType.rowSubtitle, Modifier.weight(1f))
                SkeletonText(5, SessionsType.rowTitleStrong)
            }
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.padding(vertical = Spacing.md)) {
                    Text("0", style = SessionsType.rowTitleStrong, color = Color.Transparent)
                }
                SkeletonView(Modifier.matchParentSize(), brand.radii.buttonShape)
            }
        }
    }
}

@Composable
private fun ServiceRow(name: String, description: String?, price: String, minutes: Int, selected: Boolean, radio: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth().clickable(onClick = onClick), padding = Spacing.md) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                when {
                    radio && selected -> Icons.Filled.RadioButtonChecked
                    radio -> Icons.Outlined.RadioButtonUnchecked
                    selected -> Icons.Filled.CheckBox
                    else -> Icons.Outlined.CheckBoxOutlineBlank
                },
                contentDescription = null,
                tint = if (selected) brand.accent else brand.surfacePrimaryTextSubdued,
            )
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                description?.takeIf { it.isNotBlank() }?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 2) }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(price, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                if (minutes > 0) {
                    Text(stringResource(R.string.appointments_minutes, minutes), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentCheckoutSheet(vm: AppointmentBookingViewModel, formatters: DateFormatters, onDismiss: () -> Unit) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val chrome = LocalBusiness.current.chrome
    val checkout = rememberStripeCheckout()
    val state by vm.state.collectAsState()
    val noPaymentsMessage = stringResource(R.string.checkout_no_payments)
    // The test card Book pays with at a business in test mode (every demo business).
    var testCard by rememberSaveable { mutableStateOf(TestCard.Success) }
    val s = state ?: return
    LaunchedEffect(Unit) {
        vm.loadHeldGiftCards()
        vm.requote()
    }

    SessionsModalBottomSheet(
        onDismissRequest = { if (!s.submitting) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        val whenLabel = s.slot?.let { formatters.longDateTime(it.startAt, it.endAt) }
        // The details step names itself, as a class's booking step does; booked, the sheet is
        // the appointment's own.
        val heading = @Composable {
            Text(
                if (s.booked) s.activity.name else stringResource(R.string.appointments_your_booking),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
        }
        if (s.booked) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.xl)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                heading()
                val payment = s.creditId?.let { id -> s.creditOptions.firstOrNull { it.id == id } }
                    ?.let { creditLabel(it, s.increments) }
                    // Nothing paid is not news under "You're booked".
                    ?: s.amountDue.takeIf { it > 0 }?.let { money(it) }
                AppointmentBookedView(
                    activity = s.activity,
                    slot = s.slot,
                    whenLabel = whenLabel,
                    requested = s.activity.requiresApproval,
                    payment = payment,
                )
                // Booked as a guest: their Sessions account, a tap away.
                GuestAccountOfferCard(
                    s.completedGuest,
                    GuestAccountOfferKind.Booking,
                    s.activity.businessName,
                    s.activity.businessIconUrl ?: chrome?.iconUrl,
                )
                // Done is a way out, not the next step: subdued.
                SessionsButton(stringResource(R.string.common_done), onClick = onDismiss, variant = ButtonVariant.Secondary)
            }
            return@SessionsModalBottomSheet
        }

        // A pass covers it: what it costs on the pass, never a dollar figure the credits cancel out.
        val quote = s.quote
        val creditOption = s.creditId?.let { id -> s.creditOptions.firstOrNull { it.id == id } }
        val credits = creditOption?.let { option ->
            if (option.creditsRemaining == null) stringResource(R.string.appointments_included)
            else option.credits(s.increments).let { pluralStringResource(R.plurals.appointments_credit_count, it, it) }
        }
        // What the button says after its verb, the one place the booking says what it comes to:
        // "Book | 1 credit", "Book | $45.00", or just "Book" when nothing is charged.
        val buttonAmount = when {
            credits != null -> credits
            s.creditId != null -> null
            s.amountDue > 0 -> money(s.amountDue)
            else -> null
        }
        var showsSummary by remember { mutableStateOf(false) }
        // A refusal is said in the sheet under the summary: put it away so the buyer reads it.
        LaunchedEffect(s.error) { if (s.error != null) showsSummary = false }
        // Booking: the progress line runs — never while Stripe's own sheet stands over it.
        val busy = s.submitting && !checkout.isPresentingPayment
        // Every checkout's bar: the total on one line over a full-width Book, raising what is
        // booked — the appointment, then its tax and tip — as a tray out of it.
        SummaryTrayScaffold(
            open = showsSummary,
            onOpenChange = { showsSummary = it },
            trayLabel = stringResource(R.string.session_booking_order_summary),
            busy = busy,
            surface = brand.surfacePrimaryBackground,
            // No size animation of its own: the bar growing into the summary is already eased.
            modifier = Modifier.fillMaxWidth(),
            tray = {
                AppointmentOrderSummary(
                    name = s.activity.name,
                    whenLabel = whenLabel,
                    amount = credits ?: money(quote?.subtotal ?: s.basePrice),
                    // What changes the price under it; the total is the bar's, right under the tray.
                    adjustments = (
                        if (quote != null && s.creditId == null) {
                            checkoutTaxRows(quote.taxLines, quote.taxTotal, stringResource(R.string.appointments_tax)) +
                                listOfNotNull((stringResource(R.string.appointments_tip) to quote.tipTotal).takeIf { quote.tipTotal > 0 })
                        } else {
                            emptyList()
                        }
                    ) + listOfNotNull(
                        // What the held gift card takes off, while it pays.
                        s.giftCardSplit?.covered?.takeIf { s.paysWithGiftCard && it > 0 }
                            ?.let { stringResource(R.string.checkout_gift_card) to -it },
                    ),
                )
            },
            bar = {
                CheckoutTrayBar(open = showsSummary, busy = busy, surface = brand.surfacePrimaryBackground) {
                    // The service, growing the bar into what is booked; the amount is the button's.
                    SummaryToggleRow(
                        label = s.activity.name,
                        open = showsSummary,
                        onToggle = { showsSummary = !showsSummary },
                        onClickLabel = stringResource(R.string.session_booking_order_summary),
                    )
                    // The summary stays up while it is booked, the progress line running along its top.
                    SessionsButton(
                        stringResource(if (s.activity.requiresApproval) R.string.appointments_request else R.string.appointments_book),
                        trailing = buttonAmount,
                        onClick = {
                            vm.submit { clientSecret, stripeAccountId ->
                                // The activity's own key: a direct charge in the business's Stripe mode.
                                val key = s.activity.stripePublishableKey
                                if (key.isNullOrBlank()) CheckoutOutcome.Failed(noPaymentsMessage)
                                else checkout.awaitPayment(clientSecret, key, chrome?.name ?: s.activity.businessName, stripeAccountId, testCard)
                            }
                        },
                        enabled = s.canSubmit,
                        loading = s.submitting,
                    )
                }
            },
        ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            heading()

            // What is booked, as a class's booking step leads.
            AppointmentSummaryCard(s.activity, whenLabel)

            val guest = s.guest
            if (s.asGuest && guest != null) GuestBuyerForm(guest, onChange = vm::updateGuest)

            // The order's own questions, then how it is paid — the web's order.
            if (s.form.visibleBlocks.isNotEmpty()) {
                RegistrationBlocksForm(s.form, s.activity.businessName, onChange = vm::updateForm)
            }

            // The web's Payment section, with the test cards in test mode.
            val testMode = TestCard.isTestMode(s.activity.stripePublishableKey)
            val heldGiftCard = s.heldGiftCard
            if (s.creditOptions.isNotEmpty() || heldGiftCard != null) {
                val iconUrl = s.activity.businessIconUrl?.let { absoluteAssetUrl(Deps.current.origin, it) }
                // The card is charged by itself, or for what the held gift card leaves.
                val chargesCard = s.creditId == null && s.basePrice > 0 && (!s.paysWithGiftCard || (s.giftCardSplit?.remainder ?: 0) > 0)
                CheckoutPaymentSection(
                    testMode = testMode,
                    testCard = testCard,
                    onTestCardChange = { testCard = it },
                    enabled = !s.submitting,
                    cardSelected = chargesCard,
                ) {
                    // A gift card the buyer holds here leads, as on a product's checkout: chosen until
                    // the buyer picks the card or a pass. Short of the total, it pays what it can.
                    val giftCardOption = heldGiftCard?.let { card ->
                        PayOption(
                            stringResource(R.string.checkout_gift_card),
                            selected = s.paysWithGiftCard,
                            secondary = heldGiftCardLine(card, s.giftCardSplit ?: card.split(s.chargeBeforeGiftCard), businessCurrency()),
                            passOf = s.activity.businessName,
                            passIconUrl = iconUrl,
                            passGiftCard = true,
                        ) { if (!s.submitting) vm.selectGiftCard() }
                    }
                    PayWithList(
                        listOfNotNull(giftCardOption) +
                        listOf(PayOption(stringResource(R.string.checkout_payment_card), s.creditId == null && !s.paysWithGiftCard, cardBrand = if (testMode) testCard.brand else null) { vm.selectCredit(null) }) +
                            s.creditOptions.map { option ->
                                // Each pass or membership as the business's small card, as the
                                // class booking's options draw them — never a bank card's tile.
                                PayOption(
                                    creditLabel(option, s.increments),
                                    s.creditId == option.id,
                                    passOf = s.activity.businessName,
                                    passIconUrl = iconUrl,
                                    passMembership = option.kind == BookingCreditOption.Kind.Membership,
                                ) { vm.selectCredit(option.id) }
                            },
                    )
                }
            } else if (s.basePrice > 0) {
                CheckoutPaymentSection(
                    testMode = testMode,
                    testCard = testCard,
                    onTestCardChange = { testCard = it },
                    enabled = !s.submitting,
                )
            }

            AnimatedVisibility(
                visible = s.activity.acceptsTips && s.creditId == null && s.basePrice > 0,
                enter = sessionsEnter(),
                exit = sessionsExit(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(stringResource(R.string.appointments_tip), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    val tips = listOf(0, 15, 18, 20)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        tips.forEachIndexed { index, percent ->
                            SegmentedButton(
                                selected = s.tipPercent == percent,
                                onClick = { vm.selectTip(percent) },
                                shape = SegmentedButtonDefaults.itemShape(index, tips.size),
                            ) {
                                Text(
                                    if (percent == 0) stringResource(R.string.appointments_no_tip)
                                    else stringResource(R.string.appointments_tip_percent, percent),
                                )
                            }
                        }
                    }
                }
            }

            InlineError(s.error?.resolve())
        }
        }
    }
}

/**
 * What is booked: the appointment and when, at its price, then what changes the price (each tax,
 * the tip) under a rule, on one tinted card. The total is the bar's, right under the tray.
 */
@Composable
private fun AppointmentOrderSummary(name: String, whenLabel: String?, amount: String, adjustments: List<Pair<String, Int>>) {
    val brand = LocalBrandTheme.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(brand.radii.cardShape)
            .background(brand.surfacePrimaryText.copy(alpha = 0.05f))
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                whenLabel?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
            }
            Spacer(Modifier.width(Spacing.sm))
            Text(amount, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        }
        if (adjustments.isNotEmpty()) {
            HorizontalDivider(color = brand.surfacePrimaryBorder)
            adjustments.forEach { (label, cents) -> TotalRow(label, cents) }
        }
    }
}

@Composable
private fun TotalRow(label: String, amount: Int, strong: Boolean = false) {
    val brand = LocalBrandTheme.current
    Row {
        Text(label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
        Text(money(amount), style = if (strong) SessionsType.rowTitleStrong else SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
    }
}

// endregion
