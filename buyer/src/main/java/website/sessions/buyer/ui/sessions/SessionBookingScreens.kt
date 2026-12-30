package website.sessions.buyer.ui.sessions

import website.sessions.core.design.CardBrandTile
import website.sessions.core.design.SessionsCloseButton
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.SpotMapStageShape
import website.sessions.core.design.SpotMapAccessKind
import website.sessions.core.design.SpotMapAccessSwatch
import website.sessions.core.design.SpotMapCanvas
import website.sessions.core.design.spotMapGroundBand
import website.sessions.core.design.SpotMapFit
import kotlin.math.abs
import website.sessions.core.design.SpotMapTurn
import website.sessions.core.design.SpotMapZoomScroll
import website.sessions.core.design.SpotMapTargetLayer
import website.sessions.core.design.SpotMapTargets
import website.sessions.core.design.turned
import website.sessions.buyer.ui.util.openMaps
import website.sessions.buyer.ui.appointments.creditBalance
import website.sessions.buyer.ui.session.CheckInPlace
import website.sessions.buyer.ui.session.BookingAssembly
import website.sessions.buyer.ui.session.bleed
import androidx.compose.runtime.CompositionLocalProvider
import website.sessions.buyer.ui.session.BookingLanding
import website.sessions.buyer.ui.session.BookingSuccessDisc
import website.sessions.buyer.ui.session.LocalBookingAssembly
import website.sessions.buyer.ui.session.bookingAssemblyStep
import website.sessions.buyer.ui.session.rememberReminderStep
import androidx.compose.ui.graphics.toArgb
import website.sessions.buyer.ui.widget.BookingSurfaces
import website.sessions.buyer.ui.widget.NextBooking
import androidx.compose.ui.zIndex
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.saveable.rememberSaveable
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SummaryToggleRow
import website.sessions.core.design.SummaryTrayScaffold
import website.sessions.buyer.ui.LocalBusiness
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.error
import androidx.compose.ui.graphics.SolidColor
import website.sessions.core.design.rememberReduceMotion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import website.sessions.core.util.listedNames
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.buyer.ui.util.businessCurrency
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CancellationException
import java.time.Instant
import website.sessions.buyer.R
import website.sessions.core.design.InlineError
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.sessionsEnter
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.design.sessionsExit
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.core.util.toUiText
import website.sessions.buyer.data.BookingCreditOption
import website.sessions.buyer.data.HeldBookingMembership
import website.sessions.buyer.data.HeldGiftCard
import website.sessions.buyer.data.HeldGiftCardSplit
import website.sessions.buyer.data.BookingInstructor
import website.sessions.buyer.data.EventDateLine
import website.sessions.buyer.data.checkoutTaxRows
import website.sessions.buyer.data.OperationException
import website.sessions.buyer.data.TicketHandOff
import website.sessions.buyer.data.applying
import website.sessions.buyer.data.quotedForSeats
import website.sessions.buyer.data.seatQuote
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.text.rememberTextMeasurer
import website.sessions.core.design.SPOT_ICON_FILL
import website.sessions.core.design.SpotMapSpot
import website.sessions.core.design.drawMapSpot
import website.sessions.core.design.spotMapColors
import website.sessions.core.design.StageIconSwatch
import website.sessions.core.design.drawSpotMapMarking
import website.sessions.core.design.drawStageEdge
import website.sessions.core.design.drawStageMark
import website.sessions.core.design.stageMark
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.composed
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.text.style.TextDecoration
import website.sessions.core.design.Pill
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import website.sessions.core.util.openCustomTab
import website.sessions.buyer.data.SeatMapStage
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.buyer.data.Attendee
import website.sessions.buyer.data.AvailabilityLabels
import website.sessions.buyer.data.FamilyMember
import website.sessions.buyer.data.WaitlistJoin
import website.sessions.buyer.data.WaitingRoomPlace
import website.sessions.buyer.data.WaitingRoomSocketOutcome
import website.sessions.buyer.data.WaitingRoomStatus
import website.sessions.buyer.data.waitOnWaitingRoomSocket
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.ui.checkout.GuestBuyerForm
import website.sessions.buyer.ui.checkout.GuestAccountOfferCard
import website.sessions.buyer.ui.checkout.GuestAccountOfferKind
import website.sessions.buyer.app.CompletedGuest
import website.sessions.buyer.data.GuestBuyer
import website.sessions.buyer.data.ParticipantsMode
import website.sessions.buyer.app.SignInPurpose
import website.sessions.buyer.app.SignInIntent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Avatar
import website.sessions.core.design.initials
import website.sessions.core.util.localizedFormatter
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.model.MembershipHold
import website.sessions.core.model.Id
import website.sessions.core.util.Money
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.rememberDateFormatters
import website.sessions.core.util.stringsLocale
import website.sessions.core.util.LoadStatus
import website.sessions.core.design.ErrorState
import website.sessions.buyer.data.AppointmentCheckoutResult
import website.sessions.buyer.data.BuyablePass
import website.sessions.buyer.data.CheckoutResult
import website.sessions.buyer.data.BookedPayment
import website.sessions.buyer.data.PaidCard
import website.sessions.buyer.data.BookingConfirmation
import website.sessions.buyer.data.CheckoutBooking
import website.sessions.buyer.data.NextStep
import website.sessions.buyer.ui.booking.BookingManagementSheets
import website.sessions.buyer.ui.booking.CheckInRowButtons
import website.sessions.buyer.ui.booking.CheckInStub
import website.sessions.buyer.ui.booking.TicketStubList
import website.sessions.buyer.ui.booking.TicketStubListSkeleton
import website.sessions.buyer.ui.booking.rememberBookingManagement
import website.sessions.buyer.ui.session.BookedGuestsStep
import website.sessions.buyer.data.WhatHappensNext
import website.sessions.buyer.ui.session.AboutSessionRow
import website.sessions.buyer.ui.session.AddToCalendarMenuItem
import website.sessions.buyer.ui.SheetHero
import website.sessions.core.design.BookingSummaryPerson
import website.sessions.core.design.bookingSummaryWith
import website.sessions.core.design.PartyPlaces
import website.sessions.core.design.SpotOccupant
import website.sessions.core.design.rememberPartyPlacesWords
import website.sessions.buyer.data.toMapSpot
import website.sessions.buyer.ui.session.WhatHappensNextTimeline
import website.sessions.buyer.ui.session.TimelineRow
import website.sessions.buyer.ui.session.BookedPaymentChip
import website.sessions.buyer.ui.session.landedChipLines
import website.sessions.buyer.ui.session.bookedPartyLine
import website.sessions.buyer.ui.session.placesSeatsLabel
import website.sessions.buyer.data.ProductPreview
import website.sessions.buyer.data.AGE_RULE_FIELD
import website.sessions.core.model.AdmissionAge
import website.sessions.core.util.businessZone
import website.sessions.core.vocabulary.Vocabulary
import website.sessions.buyer.data.buyablePassHolds
import website.sessions.buyer.ui.products.rememberShopBoardCopy
import website.sessions.buyer.ui.products.ProductOfferCard
import androidx.compose.ui.draw.drawWithContent
import website.sessions.buyer.ui.session.AdmissionAgeFacts
import website.sessions.buyer.ui.session.AgeRuleConfirmRow
import website.sessions.buyer.data.PerformanceFacts
import website.sessions.buyer.data.Production
import website.sessions.buyer.data.QuoteResult
import website.sessions.buyer.data.RegistrationFormState
import website.sessions.buyer.data.BestAvailable
import website.sessions.buyer.data.BookingParty
import website.sessions.buyer.data.GuestDetailsRequirement
import website.sessions.buyer.data.GuestProblem
import website.sessions.buyer.data.PartyGuest
import website.sessions.buyer.data.RemovedPartyGuest
import website.sessions.buyer.data.PartyGuestOrder
import website.sessions.buyer.data.Seat
import website.sessions.buyer.data.SeatLayout
import website.sessions.buyer.data.SeatSection
import website.sessions.buyer.data.SessionOrder
import website.sessions.buyer.data.SessionQuote
import website.sessions.buyer.data.BookableSession
import website.sessions.buyer.data.RemainingCount
import website.sessions.buyer.data.ShowtimeSummary
import website.sessions.buyer.data.ShowtimesBlock
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.buyer.data.SpotIds
import website.sessions.buyer.data.picksToRelease
import website.sessions.buyer.data.TicketSelection
import website.sessions.buyer.data.TicketType
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.checkout.CardPaymentDetails
import website.sessions.buyer.ui.checkout.CheckoutPaymentSection
import website.sessions.buyer.ui.checkout.TestModeTag
import website.sessions.buyer.ui.checkout.AppliedCheckoutCode
import website.sessions.buyer.ui.checkout.CheckoutCodeKind
import website.sessions.buyer.ui.checkout.CheckoutCodeSheet
import website.sessions.buyer.ui.checkout.CheckoutCodes
import website.sessions.buyer.data.TestCard
import website.sessions.buyer.ui.registration.RegistrationBlocksForm
import website.sessions.buyer.ui.rememberViewModel
import java.time.format.DateTimeFormatter
import java.time.ZoneId
import java.util.Locale
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import website.sessions.core.util.formatShortDateTime
import website.sessions.core.util.keepTimeTogether
import kotlin.math.max
import kotlin.math.min
import website.sessions.buyer.ui.showtimes.Poster
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.input.pointer.PointerEventPass
import website.sessions.core.design.ButtonVariant
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import website.sessions.buyer.ui.session.CheckInCodePeek
import website.sessions.core.design.Peekable

/** The most seats one addition to a booking takes — the web's `MAX_SEATS_PER_ADDITION`. */
const val MAX_SEATS_PER_ADDITION = 10

/** The most seats one order picks where every seat is a ticket — the web's `MAX_SEATS_PER_ORDER`. */
const val MAX_SEATS_PER_ORDER = 10

object SessionBookingRoutes {
    const val SESSION = "book/{id}"
    fun session(id: Id) = "book/${android.net.Uri.encode(id.raw)}"
}

/**
 * The picker's button: the line's and the waitlist's own words, else "Continue" — tickets or a place,
 * as the web sheet's `continueToCheckout`. "Get tickets" is the session page's button that opened it.
 */
@StringRes
internal fun bookingActionLabel(inWaitingRoom: Boolean, joinsWaitlist: Boolean): Int = when {
    inWaitingRoom -> R.string.waiting_room_action
    joinsWaitlist -> R.string.session_booking_join_waitlist
    else -> R.string.common_continue
}

/**
 * The subdued line under a ticket type's price saying what part of it is a fee — "Includes $2.50
 * booking fee". The fee is charged per ticket, so a group rate (priced per set) takes [eachFormat]
 * ("… each"). [unnamedFee] names a fee the business left unnamed.
 */
internal fun ticketFeeLine(
    type: TicketType,
    money: (Int) -> String,
    format: String,
    eachFormat: String,
    unnamedFee: String,
): String? {
    if (type.feeAmount <= 0) return null
    val name = feeNameInSentence(type.feeName ?: unnamedFee)
    return (if (type.soldInSets) eachFormat else format).format(money(type.feeAmount), name)
}

/** A fee's name inside a sentence: "Booking fee" reads "booking fee"; one opening on an acronym ("HST levy") keeps its capitals. */
internal fun feeNameInSentence(name: String): String {
    val letters = name.takeWhile { !it.isWhitespace() }.filter { it.isLetter() }
    if (name.isEmpty() || (letters.length >= 2 && letters.all { it.isUpperCase() })) return name
    return name.substring(0, 1).lowercase() + name.substring(1)
}

@Composable
private fun money(subunits: Int) = Money.formatOrFree(subunits, stringResource(R.string.common_free), businessCurrency())

/** A bar's amount: "Free" for nothing due, but $0.00 when a gift card pays it all, under its line. */
@Composable
private fun barMoney(s: SessionBookingViewModel.State, subunits: Int) =
    if (s.giftCardPaysInFull) Money.format(subunits, businessCurrency()) else money(subunits)

@Composable
private fun ticketsLabel(count: Int) = pluralStringResource(R.plurals.session_booking_tickets, count, count)

/**
 * "Seat E11", or "Seats W1, C1" for a wheelchair space and its companion. On a class, whose places
 * are never seats ([BookableSession.saysTickets]): "Spot 18", "Spots 18 and 27".
 */
@Composable
private fun seatsLabel(detail: BookableSession, labels: List<String>): String? =
    placesSeatsLabel(labels, spots = !detail.saysTickets)

/** A mutation's own error message, a GraphQL error's, or [fallback] — never an exception's technical text. */
private fun Throwable.userText(@StringRes fallback: Int): UiText =
    if (this is OperationException) errors.firstOrNull()?.message.orUiText(fallback) else toUiText(fallback)

// region View model


/** What a session checkout's button says after its verb ([SessionBookingViewModel.State.payButtonAmount]). */
sealed interface PayButtonAmount {
    /** Just the verb: "Book", "Join waitlist". */
    data object None : PayButtonAmount

    /** "Pay | $16.95". */
    data class Money(val subunits: Int) : PayButtonAmount

    /** "Book | 1 credit", "Book | Included", "Book | 1 credit + $3.00": [credits] null on an unlimited pass or membership. */
    data class Credits(val credits: Int?, val plus: Int) : PayButtonAmount
}

/**
 * Booking one session: ticket types and party size, a held seat on a seat
 * map, payment, codes, tip and the form — the web's session sheet.
 */
class SessionBookingViewModel(
    private val repository: SessionBookingRepository,
    private val keys: SpotHolderKeys,
    /** Whether a pick can be more than one seat: a companion seat with its wheelchair space. Off when moving one booking's seat. */
    private val picksPairs: Boolean = true,
    /**
     * Open on the session as it was last kept (the session page's [SessionBookingRepository.prefetch],
     * or this sheet's last visit) while the fresh read is on its way, so "Your booking" draws at its
     * size on its first frame. iPhone's cached detail and kept seats.
     */
    private val opensOnKeptAnswer: Boolean = false,
) : ViewModel() {
    data class State(
        val detail: BookableSession,
        val holderKey: String,
        val tickets: TicketSelection,
        val selectedSectionId: Id? = null,
        val seats: List<Seat> = emptyList(),
        val seatRadius: Double = 0.5,
        val loadingSeats: Boolean = false,
        /**
         * The section's seats failed to load with none on screen: the map says so, with Try again
         * ([SessionBookingViewModel.retrySeats]), never an empty room with nothing to pick. A load
         * that fails over seats already drawn keeps them.
         */
        val seatsFailed: Boolean = false,
        /**
         * Try again is fetching the seats: [seatsFailed] stays true, the error and its button in
         * place, until the try lands, so TalkBack's focus isn't dropped by a swap to the skeleton.
         */
        val retryingSeats: Boolean = false,
        /** Bare ids of the seats this buyer holds, in the order held: one seat, or a wheelchair space and its companion seat. */
        val heldSeatIds: List<String> = emptyList(),
        /** Whether a pick can be more than one seat. */
        val picksPairs: Boolean = true,
        /** Tickets the pick added per type — a companion seat's space brings a ticket — so they can be taken back when it shrinks. */
        val ticketsAddedForPick: Map<Id, Int> = emptyMap(),
        /**
         * A seated show's quoted bands (a hand-off's `?tickets=`, [TicketHandOff]), one per seat, for
         * the first seats picked: "2 Adult, 1 Student & senior" makes the first two seats Adult and the
         * third Student & senior, as on the web and iPhone. Dropped the moment the buyer changes a type.
         */
        val ticketQuote: List<Id>? = null,
        val holding: Boolean = false,
        /** The holds `holding` waits on are all seat taps': another tap may still join them. */
        val seatTapping: Boolean = false,
        val seatMessage: UiText? = null,
        val creditId: Id? = null,
        /**
         * Whether the sheet has already put the buyer on a credit. The server lists credits
         * soonest-to-lapse first, so the first is the one to spend (the web's and iOS's default
         * too); done once, so a buyer who picks the card keeps it across reloads.
         */
        val creditPreselected: Boolean = false,
        /** The pass picked to buy and book with (the web's "Buy a pass"); null pays another way. */
        val buyPassId: Id? = null,
        /** The held gift card ([heldGiftCard]) is the way to pay; the card otherwise, when no credit or pass is picked. */
        val giftCardChosen: Boolean = false,
        /** The server's quote for the pass to buy, tax in, and which pass it priced. */
        val passQuote: ProductPreview? = null,
        val passQuoteId: Id? = null,
        val tipPercent: Int = 0,
        /** The donation as typed, in dollars. */
        val donationText: String = "",
        /** The codes the preview credited ([SessionBookingViewModel.tryCode]); blank for none. */
        val discountCode: String = "",
        val giftCardCode: String = "",
        val form: RegistrationFormState,
        val quote: SessionQuote? = null,
        val submitting: Boolean = false,
        val booked: Boolean = false,
        /** On the waitlist after joining; the position when the business shows it. */
        val waitlisted: Boolean = false,
        val waitlistPosition: Int? = null,
        val bookedAdmissions: Int = 0,
        val bookedSeatLabels: List<String> = emptyList(),
        /** Booked: what paid and the checkout's confirmation code, for "You’re in!". */
        val confirmation: BookingConfirmation? = null,
        val attendee: Attendee = Attendee.Myself,
        val guestName: String = "",
        val guestEmail: String = "",
        val error: UiText? = null,
        /**
         * A signed-out *buyer's* details at a business that takes guests —
         * not [Attendee.Guest], which books another person.
         */
        val guestBuyer: GuestBuyer? = null,
        /** Checking out as that guest buyer — set when the checkout opens signed out. */
        val asGuestBuyer: Boolean = false,
        /**
         * Who booked (or joined the waitlist) as a guest buyer, snapshotted as it landed: the
         * confirmation offers them their Sessions account. Null for a signed-in booking.
         */
        val completedGuest: CompletedGuest? = null,
        /**
         * Adding tickets to a booking: each tap holds one more seat under the
         * key (or lets a picked one go), up to [pickCap], instead of one seat.
         */
        val multiPick: Boolean = false,
        /**
         * Every seat a multi-seat pick's map has drawn (or a restore read), by bare id, so the pick
         * can name and let go of a seat in a section no longer on screen.
         */
        val seatsSeen: Map<String, Seat> = emptyMap(),
        val pickCap: Int? = null,
        /** The buyer's place in a high-demand session's waiting room; null before joining and after an admission lapses. */
        val waitingRoom: WaitingRoomPlace? = null,
        /** The ticket that keeps that place across reconnects. */
        val waitingRoomTicket: String? = null,
        /** When the seats this buyer holds lapse, as the last hold or read said. */
        val seatHoldExpiresAt: Instant? = null,
        /** The order was just lowered to what is left after a refused Continue, for the notice to say so. */
        val placesAdjusted: Boolean = false,
        /**
         * Pay just found the session sold out, whatever this copy of it says — taken from the
         * refusal rather than a fresh read, which would rewrite the checkout under the buyer.
         */
        val soldOutAtPay: Boolean = false,
        /**
         * Drawn from the kept answers while the fresh read is on its way: what the sheet looks like,
         * not what it books — holds, the guest buyer and the hold's clock wait for the fresh read.
         */
        val fromKeptAnswer: Boolean = false,
        /**
         * The seats on screen are the kept read's, drawn still and quieted while this sheet's own
         * come: the map's size, not seats to pick.
         */
        val seatsFromKeptAnswer: Boolean = false,
        /**
         * [creditId] is the kept answer's first credit, put on the first frame so the total never
         * opens on the card price and flips; the fresh read picks again unless the buyer has.
         */
        val creditFromKeptAnswer: Boolean = false,
        /** The guests the buyer brings beyond the primary place, in row order. */
        val partyGuests: List<PartyGuest> = emptyList(),
        /**
         * The spot (bare id) each person in the party sits in, the primary place first, or null for a
         * row still to pick — see [BookingParty.assignSpots]. Empty with no map, or on a ticket order.
         */
        val partySpots: List<String?> = emptyList(),
        /** The door age rule's checkbox, ticked. */
        val ageRuleAccepted: Boolean = false,
        /** Pay was tapped with it unticked, or the server refused for it: the row shows the error. */
        val ageRuleInvalid: Boolean = false,
        /** Counts each refusal, so the sheet scrolls back to the row every time, not only the first. */
        val ageRuleNudge: Int = 0,
    ) {
        /**
         * Whether picking and paying wait behind the session's waiting room: a high-demand on-sale
         * taking bookings, and the buyer not yet admitted. The server refuses seats and checkout
         * without the admission on every client, so the app queues exactly as the web does.
         */
        val inWaitingRoom: Boolean
            get() = detail.highDemand && detail.registrationOpen && !detail.soldOut && !booked && !waitlisted &&
                waitingRoom !is WaitingRoomPlace.Admitted && waitingRoom != WaitingRoomPlace.NotRequired

        /** The admission to send with seats and checkout, while it lasts. */
        val admissionToken: String?
            get() = (waitingRoom as? WaitingRoomPlace.Admitted)?.takeIf { !admissionLapsed }?.token

        /** When the buyer's turn ends, once admitted on a high-demand show. */
        val admissionDeadline: Instant?
            get() = if (detail.highDemand && !booked) (waitingRoom as? WaitingRoomPlace.Admitted)?.expiresAt else null

        /** Admitted, and the turn has run out. */
        val admissionLapsed: Boolean
            get() = (waitingRoom as? WaitingRoomPlace.Admitted)?.expiresAt?.let { !it.isAfter(Instant.now()) } == true

        /**
         * The seats held for new tickets ([heldSeatIds] in a multi-seat pick), in the order they were
         * picked — a wheelchair space before its companion seat.
         */
        val picked: List<Seat>
            get() = if (!multiPick) emptyList()
            else heldSeatIds.mapNotNull { id -> (seats.firstOrNull { it.bareId == id } ?: seatsSeen[id])?.copy(state = Seat.State.Selected) }

        /** The held seats, in the order they were held. */
        val heldSeats: List<Seat> get() = heldSeatIds.mapNotNull { id -> seats.firstOrNull { it.bareId == id } }

        /** The held seats in seat order — C7 and C8, not the order they were held — as the web's readout lists them. */
        val heldSeatsInOrder: List<Seat> get() = heldSeats.sortedWith(compareBy({ it.rowLabel }, { it.x }))

        val heldSeatLabels: List<String> get() = heldSeatsInOrder.map { it.label }

        /** The first seat held — the one a single-seat pick is. */
        val heldSeat: Seat? get() = heldSeats.firstOrNull()

        /** The primary place plus every guest. */
        val partySize: Int get() = 1 + partyGuests.size

        /** Places in the order: one a ticket on a ticket order, else one a person in the party. */
        val places: Int get() = if (tickets.sellsTicketTypes) tickets.partySize else partySize

        /** Every guest has what the business asks for. */
        val partyComplete: Boolean get() = BookingParty.complete(partyGuests, detail.guestDetails)

        /** Each person in the party sits in a spot of their own: a map, and no ticket types. */
        val seatsParty: Boolean get() = !multiPick && picksPairs && !tickets.sellsTicketTypes && detail.sections.isNotEmpty()

        /** Whether "Add a guest" can add one more person — the web's `canAddPartyGuest`. */
        fun canAddPartyGuest(signedIn: Boolean): Boolean = !booked && !waitlisted && offersPartyGuests(signedIn)

        /**
         * Whether this booking takes guests at all, whatever is happening now: what keeps "Who's
         * coming" on screen through the booking being made and handed to the booked page, rather
         * than turning it into the "Who's attending" picker as the booking lands. iPhone's
         * `offersPartyGuests`.
         */
        fun offersPartyGuests(signedIn: Boolean): Boolean =
            !multiPick && picksPairs && BookingParty.canAddGuest(
                participantsMode = detail.participantsMode,
                sellsTicketTypes = tickets.sellsTicketTypes,
                joinsWaitlist = joinsWaitlist,
                signedIn = signedIn,
                familyMemberSelected = attendee is Attendee.Family,
                partySize = partySize,
            )

        /**
         * Whether the booking lists its people: a class with a spot each, or one the buyer can bring
         * guests to. A ticket order counts its people on the steppers instead; a waitlist join books one.
         */
        fun showsPartyList(signedIn: Boolean): Boolean =
            !multiPick && picksPairs && !tickets.sellsTicketTypes && !joinsWaitlist &&
                (detail.requiresSeat || offersPartyGuests(signedIn) || partySize > 1)

        /**
         * Whether there is anything to choose before paying — ticket types, a seat map, or a waiting
         * room to wait in. With nothing, Pay sits on the "Your booking" sheet itself; with choices,
         * Continue stacks the checkout over it. Guests don't add a step of their own.
         */
        val hasChoices: Boolean get() = detail.ticketTypes.isNotEmpty() || detail.sections.isNotEmpty() || detail.highDemand

        /**
         * Whether Pay is its own checkout sheet, stacked over "Your booking": a booking with [hasChoices]
         * that has something to pay. A free session's checkout would have no way to pay in it, so its
         * tickets and seats are booked from "Your booking" itself, whose button then says what it does
         * ("Book", or "Get tickets"). A waiting room keeps its step: the line is waited in before
         * anything is picked. The web's `hasCheckoutStep`, iPhone's.
         */
        val hasCheckoutStep: Boolean get() = hasChoices && (!detail.isFree || detail.highDemand)

        /** The bare id's seat on the map, as drawn now or seen earlier. */
        fun seatFor(bareId: String): Seat? = seats.firstOrNull { it.bareId == bareId } ?: seatsSeen[bareId]

        /**
         * How many seats one pick can take: a companion seat comes with its wheelchair space, so two
         * while the order can grow to two tickets. One when the session sells one admission, as on the web.
         * Bounded by the ticket types' own limits rather than the web's ten-seat cap: the native pick is
         * one seat or one pair, never a party of seats.
         */
        val maxSeats: Int
            get() = when {
                // An addition to a booking takes up to its cap of seats, pairs too.
                multiPick -> pickCap ?: MAX_SEATS_PER_ADDITION
                seatDriven -> min(MAX_SEATS_PER_ORDER, max(1, tickets.largestParty))
                picksPairs && tickets.sellsTicketTypes -> max(1, tickets.largestParty)
                // One spot a person in the party.
                picksPairs -> max(1, partySize)
                else -> 1
            }
        val selectedSection: SeatSection? get() = detail.sections.firstOrNull { it.id == selectedSectionId }

        /**
         * The seat step the web's: every picked seat is a ticket. A tap adds a seat (and its ticket)
         * to the party or lets one go, and a ticket type's + and − pick or let go the seat beside it.
         * Not one admission's single seat, nor a booking's addition or seat move.
         */
        val seatDriven: Boolean get() = !multiPick && picksPairs && detail.requiresSeat && tickets.sellsTicketTypes

        /**
         * Whether a ticket's + has a seat to pick: room in the order and a free seat on the map — the
         * web's `hasFreeSpot`. With no seats on screen (a section not opened yet) the + adds a ticket alone.
         */
        val canAddSeat: Boolean
            get() = !seatDriven || seats.isEmpty() ||
                (heldSeatIds.size < maxSeats && seats.any { it.kind == Seat.KIND_SPOT && it.bareId !in heldSeatIds && it.freeFor(heldSeatIds) })

        /**
         * A pass or membership spends its credit cost for every place in the party — what the
         * server debits — so it's offered only while it holds enough for all of them, and an
         * unlimited pass only in a class that starts before it expires.
         */
        val creditOptions get() =
            BookingCreditOption.offered(detail.creditOptions, maxOf(1, places), startsAt = detail.startAt)
        val subtotal get() = tickets.subtotal(detail.price) * (if (tickets.sellsTicketTypes) 1 else partySize)

        /**
         * The passes to buy and book with, while one holds enough for the whole party. Never on a
         * waitlist join (nothing is paid yet) or for a guest buyer, who has no account to keep it in.
         */
        val buyablePasses: List<BuyablePass>
            get() = if (joinsWaitlist || asGuestBuyer) emptyList() else detail.buyablePasses.filter { it.covers(maxOf(1, places)) }

        /** The pass being bought with this booking, while it is still offered. */
        val buyingPass: BuyablePass? get() = buyPassId?.let { id -> buyablePasses.firstOrNull { it.id == id } }

        /**
         * The gift card the buyer holds here, while it can pay — the web's `GiftCardPaymentOption`
         * row. Never on a waitlist join or a booking whose payment is collected later (no money
         * moves now), nor beside an applied discount code. A gift card code applied from the code
         * sheet stands in for it while applied: the row stays, unpicked, and picking it again puts
         * that code aside. A party it doesn't cover still takes it: it pays what it can, the card the rest.
         */
        val heldGiftCard: HeldGiftCard?
            get() = detail.giftCard?.takeIf {
                !joinsWaitlist && !asGuestBuyer && !detail.defersPayment && subtotal > 0 && discountCode.isBlank()
            }

        /** Paying with the held gift card: picked, while no credit or pass to buy is. */
        val paysWithGiftCard: Boolean get() = giftCardChosen && creditId == null && buyingPass == null && heldGiftCard != null

        /**
         * What the held gift card pays and leaves to the card, sized against the order before any
         * tip or donation (which ride only the card, as on the web).
         */
        val giftCardSplit: HeldGiftCardSplit?
            get() = heldGiftCard?.split(currentQuote?.let { it.total - it.tipTotal - it.donationTotal } ?: subtotal)

        /**
         * Paying by card for the session itself: no credit picked, no pass bought, no gift card.
         * Tip, donation and codes ride only this, as on the web.
         */
        val paysByCard: Boolean get() = creditId == null && buyingPass == null && !paysWithGiftCard

        /** The pass's quote, once it has priced the pass being bought. */
        val buyingPassQuote: ProductPreview? get() = passQuote?.takeIf { buyingPass != null && passQuoteId == buyPassId }

        val tipAmount: Int? get() = if (detail.acceptsTips && paysByCard && tipPercent > 0) subtotal * tipPercent / 100 else null

        /** A hold that failed, in the session's own noun: a class's places are spots, never seats. */
        @get:StringRes
        val holdFailedMessage: Int
            get() = if (detail.saysTickets) R.string.session_booking_hold_failed else R.string.session_booking_spot_hold_failed

        /** A place someone else just took, in the session's own noun. */
        @get:StringRes
        val seatTakenMessage: Int
            get() = if (detail.saysTickets) R.string.session_booking_seat_taken else R.string.session_booking_spot_taken

        /**
         * Whether the bar's total opens the order summary: not over an empty ticket basket, which has
         * nothing to itemize (the bar says "0 tickets").
         */
        val opensOrderSummary: Boolean get() = !(detail.ticketTypes.isNotEmpty() && tickets.partySize == 0)

        /** Whether to ask for a donation: the activity takes them, and the card pays now. */
        val showsDonation: Boolean get() = detail.acceptsDonations && paysByCard && !joinsWaitlist

        /** The typed donation in cents, or null when none is asked for or typed. */
        val donationAmount: Int?
            get() {
                if (!showsDonation) return null
                return Money.parseTyped(donationText)?.takeIf { it > 0 }
            }

        /** The picked pass or membership, while it still covers the party — what checkout spends. */
        val spendingCreditId: Id? get() = creditId?.takeIf { id -> creditOptions.any { it.id == id } }

        /**
         * What the party's [place]th place costs (1 is the first row's), for its row: what it takes
         * off the pass or membership paying — held, or bought with this booking — while that covers
         * the party up to it (nothing more on an unlimited one), else the class's price, which the
         * place is then paid with. Null for a free class. iPhone's and the web's `placeCost`.
         */
        fun placeCost(place: Int): PlaceCost? {
            val option = creditOptions.firstOrNull { it.id == spendingCreditId }
            if (option != null && option.covers(place)) {
                return if (option.isUnlimited) PlaceCost.Included else PlaceCost.Credits(option.creditCost)
            }
            val pass = buyingPass
            if (option == null && pass != null && pass.covers(place)) {
                return if (pass.isUnlimited) PlaceCost.Included else PlaceCost.Credits(pass.creditCost)
            }
            return if (detail.price > 0) PlaceCost.Price(detail.price) else null
        }

        /**
         * What "Bring a guest" adds: one more place on the pass or membership paying, held or bought
         * with this booking, while it covers the party with them in it — else the class's price, which
         * the guest's place is then paid with. Null for a free class. iPhone's `nextPlaceCost`.
         */
        val nextPlaceCost: PlaceCost? get() = placeCost(maxOf(1, places) + 1)

        /** Per-ticket fees the picked pass or membership leaves to money — the web's `passFeeCents`. */
        val passFeeCents: Int get() = if (spendingCreditId == null) 0 else tickets.feeOnEntitlement

        /** The server's quote for what's picked now, priced with the same credit. */
        private val currentQuote: SessionQuote? get() = quote?.takeIf { it.creditId == spendingCreditId }

        /**
         * The quote to show. On a pass or membership it is shown when the pass leaves money to pay:
         * priced with the pass, its tax is the fee's and its total is what the card pays. The server's
         * answer decides, not [passFeeCents], which only knows the ticket types.
         */
        val shownQuote: SessionQuote?
            get() = currentQuote?.takeIf { spendingCreditId == null || it.total > 0 }

        /** What a pass or membership checkout charges: the quote once it lands, the fee alone until then. */
        val creditAmountDue: Int get() = currentQuote?.total ?: passFeeCents

        /**
         * What the gift card code applied from its sheet takes off, as the quote credits it: never
         * more than the total, and 0 without one or while anything but the card pays. The quote's
         * `total` never takes a gift card off; its credits say what the card covers.
         */
        val appliedGiftCardCredit: Int
            get() = currentQuote?.takeIf { paysByCard && giftCardCode.isNotBlank() }
                ?.let { minOf(it.giftCardTotal, it.total).coerceAtLeast(0) } ?: 0

        /**
         * What the gift card the order spends takes off it, as the summary's gift card line says:
         * the held card while it pays, else the code applied from its sheet. 0 without either.
         */
        val giftCardCovered: Int
            get() = giftCardSplit?.takeIf { paysWithGiftCard }?.covered ?: appliedGiftCardCredit

        /** What Pay charges now: the quote once it lands, past any gift card; the local price until then. */
        val amountDue: Int
            get() = buyingPass?.let { pass -> buyingPassQuote?.amountDue ?: pass.effectivePrice }
                ?: giftCardSplit?.takeIf { paysWithGiftCard }?.remainder
                ?: shownQuote?.let { it.total - appliedGiftCardCredit }
                ?: if (spendingCreditId != null) creditAmountDue else subtotal + (tipAmount ?: 0) + (donationAmount ?: 0)
        val joinsWaitlist get() = detail.joinsWaitlist(attendee, soldOutAtPay)

        /**
         * The buyer's memberships here on hold on this session's day, as the payment list leads with
         * them: none on a waitlist join, which pays nothing, or with nothing to charge — the web's
         * `heldMembershipItems`.
         */
        val shownHeldMemberships: List<HeldBookingMembership>
            get() = if (joinsWaitlist || subtotal <= 0) emptyList() else detail.heldMemberships

        /**
         * What the Continue bar on "Your booking" says the order comes to: [amountDue], what the
         * summary totals and Pay charges, so a pass or membership that covers the class reads Free
         * rather than its list price — iPhone's bar. With ticket types, nothing picked is 0, not Free.
         */
        val barAmount: Int
            get() = when {
                detail.ticketTypes.isNotEmpty() && tickets.partySize == 0 -> 0
                else -> amountDue
            }

        /**
         * A gift card pays the whole order: the checkout reads as a free one does (no card form,
         * Book), except that what is due says $0.00 under the gift card line rather than "Free".
         */
        val giftCardPaysInFull: Boolean get() = giftCardCovered > 0 && amountDue == 0

        /**
         * What the checkout's button says after its verb, the one place a checkout says what it
         * comes to (the bar never repeats it): "Pay | $16.95" while the card is charged; credits
         * when a pass or membership covers the places, "Book | 1 credit" or "Book | 1 credit +
         * $3.00"; nothing on a free order, one a gift card pays in full (#7001), or the waitlist.
         * The web's `BookingPrimaryAction` and `checkoutBarAmount`.
         */
        val payButtonAmount: PayButtonAmount
            get() {
                if (joinsWaitlist) return PayButtonAmount.None
                val credit = spendingCreditId?.let { id -> creditOptions.firstOrNull { it.id == id } }
                if (credit != null) {
                    return PayButtonAmount.Credits(
                        credits = if (credit.isUnlimited) null else credit.credits(places),
                        plus = amountDue.coerceAtLeast(0),
                    )
                }
                if (giftCardPaysInFull) return PayButtonAmount.None
                return if (amountDue > 0) PayButtonAmount.Money(amountDue) else PayButtonAmount.None
            }

        /**
         * The minimum age this checkout asks the buyer to confirm, or null: only a session with a
         * minimum age, and never on joining its waitlist, which is not a checkout.
         */
        val ageRuleToConfirm: AdmissionAge.Minimum?
            get() = (detail.admissionAge as? AdmissionAge.Minimum)?.takeIf { !joinsWaitlist }

        /**
         * The hold was lost under the buyer: nothing on the checkout can be completed. Not when the
         * session sold out and takes a waitlist — the checkout turns into joining it.
         */
        fun holdLost(hold: PlaceHoldModel.State): Boolean =
            hold.lost && !(hold.ending == PlaceHoldEnding.SoldOut && joinsWaitlist)

        /** What Pay becomes once the hold is lost, or null while it is Pay. */
        fun lostHoldAction(hold: PlaceHoldModel.State): LostHoldAction? = when {
            !holdLost(hold) -> null
            hold.ending == PlaceHoldEnding.FewerLeft && tickets.sellsTicketTypes -> LostHoldAction.ChangeOrder
            else -> LostHoldAction.Close
        }
        /** Seats still to pick before every ticket has one, on a map with no general-admission pool; 0 elsewhere. */
        val seatsStillNeeded: Int
            get() = if (!detail.seatsEveryTicket || joinsWaitlist) 0 else maxOf(0, max(1, places) - heldSeatIds.size)
        val seatReady get() = !detail.requiresSeat || joinsWaitlist || when {
            detail.seatsEveryTicket -> heldSeatIds.size == max(1, places)
            // Everyone in the party needs a spot of their own.
            !tickets.sellsTicketTypes -> heldSeatIds.size >= max(1, places)
            else -> heldSeatIds.isNotEmpty() && heldSeatIds.size <= max(1, tickets.partySize)
        }
        val ticketsReady get() = detail.ticketTypes.isEmpty() || tickets.partySize > 0
        val selectedFamilyMember: FamilyMember? get() = (attendee as? Attendee.Family)?.let { a -> detail.familyMembers.firstOrNull { it.id == a.id } }
        val attendeeReady: Boolean
            get() = attendee in detail.attendeeOptions && when (attendee) {
                Attendee.Myself -> true
                is Attendee.Family -> selectedFamilyMember?.eligible == true
                // A name; the email only when the business asks for one — without it the
                // confirmation comes to the booker.
                Attendee.Guest -> BookingParty.primaryGuestProblem(guestName, guestEmail, detail.guestDetails) == null
            }
        val canSubmit
            // Drawn from the kept answer, Pay waits for the fresh read: its pass may be spent by now,
            // and its places aren't held yet.
            get() = !fromKeptAnswer && !submitting && !booked && !waitlisted && !inWaitingRoom && detail.registrationOpen && (!detail.soldOut || joinsWaitlist) &&
                ticketsReady && seatReady && attendeeReady && partyComplete && !holding && form.isComplete &&
                ageRuleReady && (!asGuestBuyer || guestBuyer?.isComplete == true)

        /** The door's age rule is ticked, or none is asked: until then Pay looks and is disabled. */
        val ageRuleReady: Boolean get() = ageRuleToConfirm == null || ageRuleAccepted

        companion object {
            val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        }
    }

    private val _status = MutableStateFlow<LoadStatus<Unit>>(LoadStatus.Idle)
    val status: StateFlow<LoadStatus<Unit>> = _status.asStateFlow()
    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    /** The general-admission places Continue holds on a capped session, and the countdown beside Pay — for held seats too. */
    val placeHold = PlaceHoldModel(
        scope = viewModelScope,
        // Outlives the screen: a hold that lands after the buyer left is let go from here.
        requestScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        request = { places ->
            val s = _state.value
            if (s == null) null else repository.holdPlaces(s.detail.id, places, s.holderKey, s.admissionToken)
        },
        sendRelease = {
            _state.value?.let { repository.releasePlaces(it.detail.id, it.holderKey) }
        },
    )

    init {
        // Each row of the party keeps its spot while it stays picked; a new pick fills the first
        // row without one. Settles in one pass: the second sees nothing to change.
        viewModelScope.launch {
            state.collect { s ->
                if (s != null && s.withPartySpots() !== s) _state.update { it?.withPartySpots() }
            }
        }
        // The held seats' countdown, for a single pick (an addition to a booking shows none).
        viewModelScope.launch {
            state.collect { s ->
                val expiresAt = s?.seatHoldExpiresAt
                placeHold.setSeatHold(
                    if (s == null || s.multiPick || s.heldSeatIds.isEmpty() || expiresAt == null) null
                    else PlaceHoldModel.SeatHold(expiresAt, s.heldSeatIds.size, s.detail.seatHoldSeconds * 1000L),
                )
            }
        }
    }

    /** Paid for but not fulfilled; the next submit only completes it — minting again would charge twice. */
    private var paidPurchaseId: Id? = null

    /** A pass order paid for whose fulfilment failed: a retry only completes it, never charges again. */
    private var paidPassPurchaseId: Id? = null
    private var quoteJob: Job? = null
    private var passQuoteJob: Job? = null
    private var waitingRoomJob: Job? = null
    /** The release [removePartyGuest] sent, which Undo waits on before it holds that spot again. */
    private var partyReleaseJob: Job? = null

    /** Set before the first [load]: picks several seats for an addition to a booking. */
    private var multiPick = false

    fun useMultiPick() {
        multiPick = true
    }

    /** Bumped whenever the picks are let go or kept: a hold reply from before is stale. */
    private var pickGeneration = 0

    /** Seat taps the map has shown whose holds or releases are still on their way — see [runSeatTap]. */
    private var seatTapsPending = 0
    private val seatTapQueue = Mutex()

    /** Bare ids picked on the map whose hold hasn't answered yet, counted per tap: a seat read meanwhile mustn't drop them. */
    private val pendingSeatIds = mutableMapOf<String, Int>()

    /** Bare ids let go on the map whose release hasn't gone out yet: a seat read meanwhile still sees them held. */
    private val pendingReleaseIds = mutableMapOf<String, Int>()

    /** Counts every tap the map shows, so a refused tap knows whether another came after it. */
    private var seatTapCount = 0

    private fun MutableMap<String, Int>.count(ids: List<String>) = ids.forEach { this[it] = (this[it] ?: 0) + 1 }

    private fun MutableMap<String, Int>.uncount(ids: List<String>) = ids.forEach { id ->
        val left = (this[id] ?: 1) - 1
        if (left > 0) this[id] = left else remove(id)
    }

    /**
     * Bare ids of the seats this picker held itself. Leaving lets only these
     * go: a seat the key already held (from the booking screen, say) stays.
     */
    private val heldHere = mutableSetOf<String>()

    /** Loads (or reloads) the session; [then] gets the new state once it lands. */
    fun load(id: String, then: ((State) -> Unit)? = null) {
        val sessionId = Id(id)
        if (_state.value == null) {
            // An addition's map (multi-pick) opens on the room as last kept too — the booked
            // room's seats at the least — still and quieted until its own seats land.
            val kept = if (opensOnKeptAnswer) keptState(sessionId) else null
            if (kept != null) {
                _state.value = kept
                _status.value = LoadStatus.Loaded(Unit)
            } else {
                _status.value = LoadStatus.Loading
            }
        }
        viewModelScope.launch {
            try {
                val key = keys.key(sessionId)
                val previous = _state.value
                val forGuest = previous?.attendee == Attendee.Guest
                // Kept for the next time the sheet opens, as the session page's read ahead is.
                val detail = (if (opensOnKeptAnswer) cachingResponses { repository.session(sessionId, key, forGuest) } else repository.session(sessionId, key, forGuest))
                    ?: error("session not bookable")
                val attendee = previous?.attendee?.takeIf { it in detail.attendeeOptions }
                    ?: detail.attendeeOptions.firstOrNull() ?: Attendee.Myself
                var tickets = TicketSelection(detail.ticketTypes, detail.remainingCapacity, detail.maxTicketsPerOrder, listed = detail.listedTicketTypes)
                previous?.tickets?.let { old -> detail.ticketTypes.forEach { tickets = tickets.withQuantity(it, old.quantity(it)) } }
                val heldSeatIds = if (multiPick) previous?.heldSeatIds.orEmpty()
                else previous?.heldSeatIds?.ifEmpty { null } ?: detail.viewerHeldSpotIds.map { SpotIds.bare(it.raw) }
                // A hand-off's bands, on the first load of the session they were quoted for. On a
                // seated show the seats are the order, so they wait for the first seats picked;
                // otherwise they are the party.
                var ticketQuote = previous?.ticketQuote
                val firstRead = previous == null || previous.fromKeptAnswer
                val quoted = if (firstRead && tickets.sellsTicketTypes) TicketHandOff.take(sessionId.raw) else null
                if (quoted != null) {
                    if (detail.requiresSeat && picksPairs && !multiPick) {
                        ticketQuote = tickets.seatQuote(quoted, MAX_SEATS_PER_ORDER).ifEmpty { null }
                        ticketQuote?.let { tickets = tickets.quotedForSeats(heldSeatIds.size, it) }
                    } else {
                        tickets = tickets.applying(quoted)
                    }
                }
                val loaded = State(
                    detail = detail,
                    holderKey = key,
                    tickets = tickets,
                    selectedSectionId = previous?.selectedSectionId,
                    seats = previous?.seats.orEmpty(),
                    seatRadius = previous?.seatRadius ?: 0.5,
                    // The kept seats stay, still, until this sheet's own land.
                    seatsFromKeptAnswer = previous?.seatsFromKeptAnswer ?: false,
                    // A multi-seat pick takes the key's holds from the map, section by section.
                    heldSeatIds = heldSeatIds,
                    picksPairs = picksPairs,
                    ticketsAddedForPick = previous?.ticketsAddedForPick.orEmpty(),
                    ticketQuote = ticketQuote,
                    multiPick = multiPick,
                    seatsSeen = previous?.seatsSeen.orEmpty(),
                    pickCap = previous?.pickCap,
                    // A form drawn from the kept answer is kept only while it still asks the same.
                    form = previous?.takeUnless { it.fromKeptAnswer && it.detail.blocks != detail.blocks }?.form
                        ?: RegistrationFormState(detail.blocks),
                    attendee = attendee,
                    guestName = previous?.guestName.orEmpty(),
                    guestEmail = previous?.guestEmail.orEmpty(),
                    partyGuests = previous?.partyGuests.orEmpty(),
                    partySpots = previous?.partySpots.orEmpty(),
                    // A guest-only session books other people, which needs an
                    // account to book them from — the web signs that viewer in.
                    guestBuyer = previous?.guestBuyer
                        ?: GuestBuyer.from(detail.guestCheckout).takeIf { detail.participantsMode != ParticipantsMode.GuestOnly },
                    asGuestBuyer = previous?.asGuestBuyer ?: false,
                    waitingRoom = previous?.waitingRoom,
                    waitingRoomTicket = previous?.waitingRoomTicket,
                    seatHoldExpiresAt = detail.viewerHoldExpiresAt?.takeIf { detail.viewerHeldSpotIds.isNotEmpty() }
                        ?: previous?.seatHoldExpiresAt,
                    placesAdjusted = previous?.placesAdjusted ?: false,
                    buyPassId = previous?.buyPassId,
                    giftCardChosen = previous?.giftCardChosen ?: false,
                    passQuote = previous?.passQuote,
                    passQuoteId = previous?.passQuoteId,
                )
                // The kept answer's credit is picked again from the fresh read, unless the buyer
                // picked a way to pay meanwhile.
                val keepsCredit = previous != null && previous.creditPreselected && !previous.creditFromKeptAnswer
                _state.value = if (keepsCredit) {
                    loaded.copy(creditId = previous!!.creditId, creditPreselected = true).withCoveringCredit()
                } else {
                    loaded.copy(creditId = loaded.creditOptions.firstOrNull()?.id, creditPreselected = true)
                }
                _status.value = LoadStatus.Loaded(Unit)
                // Nothing held to spend, on the first load: start on buying a pass, on its first — an
                // intro offer whenever the buyer can take one, the offer made for exactly this buyer (the
                // web's default) — unless it costs as much as one place paid by card. A buyer
                // who then picks the card keeps it.
                if (!keepsCredit) {
                    // A gift card the buyer holds comes next in the server's order: it leads when
                    // no pass or membership does, ahead of a pass to buy.
                    _state.update { st -> st?.takeIf { it.creditId == null && it.heldGiftCard != null }?.copy(giftCardChosen = true) ?: st }
                    _state.value?.takeIf { it.creditId == null && it.buyPassId == null && !it.paysWithGiftCard }
                        ?.let { BuyablePass.preselected(it.buyablePasses, cardSubtotal = it.detail.price) }
                        ?.let { selectBuyPass(it.id) }
                }
                waitInLine()
                _state.value?.let { then?.invoke(it) }
                val current = _state.value ?: return@launch
                when {
                    detail.sections.isNotEmpty() && !detail.opensSectionFirst -> loadSeats(seatedSections(current))
                    current.selectedSectionId != null -> selectSection(current.selectedSectionId)
                }
                // Seats this key held on an earlier visit come back as picked,
                // even in a section the map hasn't opened.
                if (multiPick && detail.opensSectionFirst && detail.viewerHeldSpotIds.isNotEmpty()) restorePicks()
                requote()
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                // The kept answer was never this sheet's to book from: the read failing says so.
                if (_state.value?.fromKeptAnswer == true) _state.value = null
                if (_state.value == null) _status.value = LoadStatus.Failed(e.message ?: "session booking load failed")
            }
        }
    }

    /**
     * The sheet as the kept answers draw it: the session, its first offered credit, and — in a room
     * of a few sections — every seat, nothing picked, still. Null when the session was never kept.
     * No network: safe before the first frame.
     */
    private fun keptState(sessionId: Id): State? {
        val key = keys.key(sessionId)
        val detail = repository.keptSession(sessionId, key) ?: return null
        // Kept booking for themselves: a session only for guests prices from the guest read.
        if (detail.attendeeOptions.firstOrNull() == Attendee.Guest) return null
        val seats = repository.keptSeats(detail, key)
        val state = State(
            detail = detail,
            holderKey = key,
            tickets = TicketSelection(detail.ticketTypes, detail.remainingCapacity, detail.maxTicketsPerOrder, listed = detail.listedTicketTypes),
            seats = seats.orEmpty(),
            seatRadius = seats?.let { SeatLayout.seatRadius(it) } ?: 0.5,
            picksPairs = picksPairs,
            form = RegistrationFormState(detail.blocks),
            attendee = detail.attendeeOptions.firstOrNull() ?: Attendee.Myself,
            fromKeptAnswer = true,
            seatsFromKeptAnswer = seats != null,
        )
        return state.copy(creditId = state.creditOptions.firstOrNull()?.id, creditPreselected = true, creditFromKeptAnswer = true)
    }

    /**
     * Waits in the session's waiting room until admitted: enters it for a socket URL, joins the
     * line over the socket, and takes the room's updates as they come. A dropped socket reconnects
     * with the same ticket, so the place is kept; leaving the screen clears the view model, which
     * closes the socket, and the place lapses on its own.
     */
    private fun waitInLine() {
        if (waitingRoomJob?.isActive == true || _state.value?.inWaitingRoom != true) return
        waitingRoomJob = viewModelScope.launch {
            var attempt = 0
            while (true) {
                val s = _state.value ?: return@launch
                if (!s.inWaitingRoom) return@launch
                if (s.waitingRoom == null) _state.update { it?.copy(waitingRoom = WaitingRoomPlace.Joining) }
                try {
                    val url = repository.enterWaitingRoom(s.detail.id)
                    if (url == null) {
                        _state.update { it?.copy(waitingRoom = WaitingRoomPlace.NotRequired) }
                        return@launch
                    }
                    val outcome = waitOnWaitingRoomSocket(repository.connectWaitingRoom(url), s.waitingRoomTicket) { status ->
                        _state.update { it?.showing(status) }
                    }
                    if (outcome == WaitingRoomSocketOutcome.Admitted) return@launch
                    if (outcome == WaitingRoomSocketOutcome.Joined) attempt = 0
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    // Offline for a moment: keep the place shown and try again.
                }
                // Back off a little longer each time, so a deploy that drops every socket is not
                // every buyer reconnecting in the same second.
                val backoff = minOf(30_000L, 1_000L shl minOf(attempt, 5))
                attempt += 1
                delay((backoff * (0.5 + Math.random())).toLong())
            }
        }
    }

    /** Where the room says the buyer stands. */
    private fun State.showing(status: WaitingRoomStatus): State = when (status.state) {
        "waiting" -> copy(
            waitingRoom = WaitingRoomPlace.Waiting(status.ticket, status.position ?: 1, status.estimatedWaitSeconds ?: 0),
            waitingRoomTicket = status.ticket ?: waitingRoomTicket,
        )
        "admitted" -> copy(
            waitingRoom = WaitingRoomPlace.Admitted(status.admissionToken, status.admissionExpiresAt),
            waitingRoomTicket = status.ticket ?: waitingRoomTicket,
        )
        // Refused (the room busy): keep the place shown and try again.
        else -> this
    }

    /** The admission ran out (the server refused it): back to the line. */
    private fun rejoinIfAdmissionLapsed() {
        if (_state.value?.admissionLapsed != true) return
        _state.update { it?.copy(waitingRoom = null, waitingRoomTicket = null) }
        waitInLine()
    }

    fun selectSection(id: Id) {
        val s = _state.value ?: return
        if (s.detail.sections.none { it.id == id && it.assigned }) return
        _state.update { it?.copy(selectedSectionId = id, loadingSeats = it.seats.isEmpty(), seatsFailed = false) }
        viewModelScope.launch { _state.value?.let { loadSeats(seatedSections(it)) } }
    }

    /** Fetches the seats again after they failed to load. */
    fun retrySeats() {
        if (_state.value?.retryingSeats == true) return
        _state.update { it?.copy(retryingSeats = it.seatsFailed, loadingSeats = it.seats.isEmpty() && !it.seatsFailed) }
        viewModelScope.launch { _state.value?.let { loadSeats(seatedSections(it)) } }
    }

    /** The sections whose seats are on screen: every one, unless the map opens section-first. */
    private fun seatedSections(s: State): List<SeatSection> =
        if (!s.detail.opensSectionFirst) s.detail.sections.filter { it.assigned }
        else s.detail.sections.filter { it.id == s.selectedSectionId }

    fun showAllSections() = _state.update { it?.copy(selectedSectionId = null, seats = emptyList(), seatsFailed = false) }

    /** Seats the sections on screen, fetched section by section. */
    private suspend fun loadSeats(sections: List<SeatSection>) {
        // Seats on their way to an empty map show its skeleton, never an empty room — the
        // sheet's first load included, as on iPhone.
        _state.update { st -> if (st != null && st.seats.isEmpty() && !st.retryingSeats) st.copy(loadingSeats = true, seatsFailed = false) else st }
        val s = _state.value ?: return
        if (s.multiPick) return loadPickSeats(sections)
        try {
            var held = s.heldSeatIds.ifEmpty { null }
            val read: suspend () -> List<Seat> = {
                sections.flatMap { section ->
                    val result = repository.sectionSeats(
                        s.detail.id, section.id, s.holderKey, held, section.name.takeIf { sections.size > 1 }, s.maxSeats,
                    ) ?: throw SeatMapMissing()
                    held = held ?: result.heldSpotIds.map { SpotIds.bare(it.raw) }.filter { it !in pendingReleaseIds }.ifEmpty { null }
                    result.seats
                }
            }
            // Kept for the next time the sheet opens, as the session page's read ahead is.
            val seats = if (opensOnKeptAnswer) cachingResponses { read() } else read()
            // Sections the session seats, answered with no seats at all, are a map that didn't come,
            // not an empty room: drawn, it was a map of no height with Continue held back.
            if (sections.isNotEmpty() && seats.isEmpty()) throw SeatMapMissing()
            _state.update { current ->
                current ?: return@update null
                // Spaces before their companion seats, as the checkout deals them.
                val companions = seats.filter { it.isPairedCompanion }.map { it.bareId }.toSet()
                val pick = (current.heldSeatIds.ifEmpty { null } ?: held.orEmpty()).sortedBy { it in companions }
                // A pick restored before its tickets were chosen brings a ticket for each seat.
                current.copy(
                    seats = seats,
                    seatRadius = SeatLayout.seatRadius(seats),
                    heldSeatIds = pick,
                    loadingSeats = false,
                    seatsFailed = false,
                    retryingSeats = false,
                    seatsFromKeptAnswer = false,
                ).fittingTicketsToPick(before = current.heldSeatIds.size).withCoveringCredit()
            }
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            // A section the buyer has since left fails quietly: the one on screen is still loading.
            if (_state.value?.selectedSectionId != s.selectedSectionId) return _state.update { it?.copy(retryingSeats = false) }
            _state.update { it?.withSeatsFailed() }
        }
    }

    /**
     * This sheet's own seats didn't come: the map says so with Try again when there are none on
     * screen — or only the kept read's, which were never this sheet's to pick from.
     */
    private fun State.withSeatsFailed(): State =
        if (seatsFromKeptAnswer) {
            copy(seats = emptyList(), seatsFromKeptAnswer = false, loadingSeats = false, seatsFailed = true, retryingSeats = false)
        } else {
            copy(loadingSeats = false, seatsFailed = seats.isEmpty(), retryingSeats = false)
        }

    /**
     * A section the session seats, answered with no map or with no seats on it: a map that didn't load,
     * not a room with no seats.
     */
    private class SeatMapMissing : IllegalStateException("section seat map missing")

    // region Several seats, for an addition to a booking

    /** The sections' seats, with every seat the key holds picked. */
    private suspend fun loadPickSeats(sections: List<SeatSection>) {
        val s = _state.value ?: return
        try {
            val held = mutableSetOf<String>()
            val read: suspend () -> List<Seat> = {
                sections.flatMap { section ->
                    // Named whenever the house has several sections, so each pick says which.
                    val result = repository.sectionSeats(
                        s.detail.id, section.id, s.holderKey, null, section.name.takeIf { s.detail.sections.size > 1 }, s.maxSeats,
                    ) ?: throw SeatMapMissing()
                    held += result.heldSpotIds.map { SpotIds.bare(it.raw) }
                    result.seats
                }
            }
            // Kept for the next time the sheet opens, as the single pick's are.
            val seats = if (opensOnKeptAnswer) cachingResponses { read() } else read()
            if (sections.isNotEmpty() && seats.isEmpty()) throw SeatMapMissing()
            _state.update { st ->
                st ?: return@update null
                // Spaces before their companion seats, as the checkout deals them.
                val companions = seats.filter { it.isPairedCompanion }.map { it.bareId }.toSet()
                val pick = mergePicks(st.heldSeatIds, seats, held).sortedBy { it in companions }
                st.copy(
                    seats = seats,
                    seatsSeen = st.seatsSeen + seats.associateBy { it.bareId },
                    seatRadius = SeatLayout.seatRadius(seats),
                    loadingSeats = false,
                    seatsFailed = false,
                    retryingSeats = false,
                    // This sheet's own seats: the kept room it opened on gives way, and the map takes taps.
                    seatsFromKeptAnswer = false,
                ).withPick(pick)
            }
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            // A section the buyer has since left fails quietly: the one on screen is still loading.
            if (_state.value?.selectedSectionId != s.selectedSectionId) return _state.update { it?.copy(retryingSeats = false) }
            _state.update { it?.withSeatsFailed() }
        }
    }

    /** Every assigned section's held seats, for a map that opens section-first. */
    private suspend fun restorePicks() {
        val s = _state.value ?: return
        val held = mutableSetOf<String>()
        val seats = s.detail.sections.filter { it.assigned }.flatMap { section ->
            val result = runCatching {
                repository.sectionSeats(s.detail.id, section.id, s.holderKey, null, section.name.takeIf { s.detail.sections.size > 1 }, s.maxSeats)
            }.getOrNull() ?: return@flatMap emptyList()
            held += result.heldSpotIds.map { SpotIds.bare(it.raw) }
            result.seats.filter { it.bareId in held }
        }
        _state.update { st ->
            st ?: return@update null
            val pick = st.heldSeatIds + seats.map { it.bareId }.filter { it !in st.heldSeatIds }
            st.copy(seatsSeen = st.seatsSeen + seats.associateBy { it.bareId }).withPick(pick)
        }
    }

    /** The picks still held, plus seats the key holds that weren't picked here yet. */
    private fun mergePicks(previous: List<String>, loaded: List<Seat>, held: Set<String>): List<String> {
        val loadedIds = loaded.map { it.bareId }.toSet()
        val kept = previous.filter { it in held || it !in loadedIds || it in pendingSeatIds }
        return kept + loaded.map { it.bareId }.filter { it in held && it !in kept && it !in pendingReleaseIds }
    }

    /** The most seats this addition takes, fixed as picking starts with nothing picked. */
    fun setPickCap(cap: Int) = _state.update {
        if (it == null || it.heldSeatIds.isNotEmpty()) it else it.copy(pickCap = maxOf(0, cap)).withPick(it.heldSeatIds)
    }

    /**
     * Holds one more seat for a new ticket — or a companion seat with its wheelchair space — or lets a
     * picked one go, with any companion seat that was only the buyer's beside it. The rest stays held.
     */
    private fun togglePick(seat: Seat) {
        val s = _state.value ?: return
        if (seatTapsBlocked(s)) return
        _state.update { it?.copy(seatMessage = null) }
        when (val tap = SeatLayout.tap(seat, s.seats, s.heldSeatIds) ?: return) {
            is SeatLayout.Tap.Release -> {
                // Gone from the pick at once; the release follows.
                seatTapCount++
                heldHere -= tap.ids.toSet()
                _state.update { st -> st?.withPick(st.heldSeatIds - tap.ids.toSet()) }
                val generation = pickGeneration
                pendingReleaseIds.count(tap.ids)
                runSeatTap {
                    try {
                        repository.release(s.detail.id, s.holderKey, s.idsOf(tap.ids))
                    } catch (e: Exception) {
                        e.rethrowIfCancellation()
                        // Still held: back in the pick, with why — unless the pick has closed since.
                        if (generation == pickGeneration) {
                            heldHere += tap.ids
                            _state.update { st ->
                                st?.copy(seatMessage = e.userText(s.holdFailedMessage))?.withPick(st.heldSeatIds + tap.ids.filterNot { it in st.heldSeatIds })
                            }
                        }
                    } finally {
                        pendingReleaseIds.uncount(tap.ids)
                    }
                }
            }
            is SeatLayout.Tap.Hold -> pickMore(s, seat, tap)
        }
    }

    private fun pickMore(s: State, seat: Seat, tap: SeatLayout.Tap.Hold) {
        val before = s.heldSeatIds
        // Adding never lets another picked seat go. A companion joining its picked space holds the
        // space again with it, so the pair's holds lapse together.
        val ids = tap.ids.filter { it !in before || it in seat.pairedSpaceIds }
        val added = ids.filterNot { it in before }
        val cap = s.pickCap ?: MAX_SEATS_PER_ADDITION
        if (before.size + added.size > cap) {
            _state.update {
                it?.copy(
                    seatMessage = if (cap == 0) UiText.Res(R.string.booking_parity_no_seats_left)
                    else UiText.Res(R.string.session_booking_max_per_order, cap),
                )
            }
            return
        }
        // Picked at once, as the web's map does; the hold follows.
        val tapped = ++seatTapCount
        _state.update { st -> st?.withPick(st.heldSeatIds + added.filterNot { it in st.heldSeatIds }) }
        pendingSeatIds.count(added)
        val generation = pickGeneration
        runSeatTap {
            try {
                settlePick(s, seat, ids, added, before, tapped, generation)
            } finally {
                pendingSeatIds.uncount(added)
            }
        }
    }

    /** The hold behind a pick the map already shows. */
    private suspend fun settlePick(s: State, seat: Seat, ids: List<String>, added: List<String>, before: List<String>, tapped: Int, generation: Int) {
        val (held, error) = try {
            repository.holdAll(s.detail.id, s.idsOf(ids), s.holderKey)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            if (generation == pickGeneration) unpick(s, ids, emptySet(), before, tapped, emptyList(), e.userText(s.holdFailedMessage))
            return
        }
        if (generation != pickGeneration) {
            // Landed after the picks were let go: drop it, and let what it newly held go too.
            val back = s.idsOf(added.filter { it in held })
            if (back.isNotEmpty()) {
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    runCatching { repository.release(s.detail.id, s.holderKey, back) }
                }
            }
            return
        }
        if (ids.all { it in held }) {
            heldHere += added
            return
        }
        // Half a pair is no pick: what was newly held goes back; a picked space that came back
        // lost is gone from the pick.
        val lost = ids.firstOrNull { it !in held } ?: seat.bareId
        val message = when {
            lost != seat.bareId -> UiText.Res(R.string.session_booking_space_taken, seat.label)
            error != null -> error.orUiText(s.holdFailedMessage)
            else -> UiText.Res(s.seatTakenMessage, seat.label)
        }
        unpick(s, ids, held, before, tapped, emptyList(), message)
        heldHere.retainAll(_state.value?.heldSeatIds.orEmpty().toSet())
        loadSeats(seatedSections(s))
    }

    /**
     * Lets the seats picked here go: the addition was left without buying
     * them. Only those — a hold the key made elsewhere stays — and a hold
     * still in flight lets itself go when it lands (`pickGeneration`).
     */
    fun releasePicks() {
        val s = _state.value ?: return
        if (!s.multiPick) return
        pickGeneration++
        val spots = picksToRelease(s.picked, heldHere)
        heldHere.clear()
        _state.update { st ->
            st?.copy(pickCap = null, seatMessage = null, holding = stillHolding)?.withPick(emptyList())
        }
        if (spots.isEmpty()) return
        // Outlives the sheet that asked: the release has to reach the server.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { repository.release(s.detail.id, s.holderKey, spots) }
        }
    }

    /**
     * The seat an addition's ticket + picks, as a new booking's + does: the best free seat beside
     * the party (its own seats and those picked), or the best in the house for the first. Null when
     * none is free or the pick is full. Picking it is [toggleSeat].
     */
    fun seatBeside(): Seat? {
        val s = _state.value ?: return null
        if (!s.multiPick || s.holding || s.heldSeatIds.size >= (s.pickCap ?: MAX_SEATS_PER_ADDITION)) return null
        val free = { seat: Seat -> seat.freeFor(s.heldSeatIds) }
        val owned = s.seats.filter { it.owned }.map { it.bareId }
        val id = if (s.heldSeatIds.isEmpty() && owned.isEmpty()) BestAvailable.spots(s.seats, 1, s.detail.stage, free).firstOrNull()
        else BestAvailable.beside(s.seats, s.heldSeatIds + owned, s.detail.stage, free)
        return s.seats.firstOrNull { it.bareId == id }
    }

    /** The picked seat an addition's ticket − lets go: the one at the party's edge. */
    fun seatAtEdge(): Seat? {
        val s = _state.value ?: return null
        // Not while a pick is in flight: a second − would find the same edge.
        if (!s.multiPick || s.holding || s.heldSeatIds.isEmpty()) return null
        val kept = SeatLayout.withoutEdge(s.heldSeatIds, s.seats, s.detail.stage)
        val dropped = s.heldSeatIds.lastOrNull { it !in kept } ?: s.heldSeatIds.last()
        return s.heldSeats.firstOrNull { it.bareId == dropped }
    }

    /** The picked seats were added to the booking: they are no longer holds to let go. */
    fun keepPicks() {
        pickGeneration++
        heldHere.clear()
        _state.update { it?.copy(heldSeatIds = emptyList(), pickCap = null, seatMessage = null, holding = stillHolding) }
    }

    // endregion

    /**
     * Holds a seat the moment it's picked (swapping away releases the old pick), or lets the held seat
     * go. A companion seat sold with its wheelchair space picks a free space with it, and the order
     * grows to a ticket for each. An addition to a booking picks several ([togglePick]).
     */
    fun toggleSeat(seat: Seat) {
        val s = _state.value ?: return
        // The kept read's seats are the map's size, not seats to pick.
        if (s.seatsFromKeptAnswer) return
        if (s.multiPick) return togglePick(seat)
        if (seatTapsBlocked(s) || s.submitting || s.booked) return
        // A party picks a spot a person: a tap adds one while someone still needs a spot, and a
        // full party's tap on another spot does nothing — the web's multi-select map. Let one go
        // first (on the map or its row) to move them.
        val partyPick = s.seatsParty && s.maxSeats > 1
        if (partyPick && seat.bareId !in s.heldSeatIds && s.heldSeatIds.size >= s.maxSeats) return
        val tap = SeatLayout.tap(seat, s.seats, s.heldSeatIds, adding = s.seatDriven || partyPick) ?: return
        if (tap is SeatLayout.Tap.Hold && (s.seatDriven || partyPick) && s.heldSeatIds.size + tap.ids.count { it !in s.heldSeatIds } > s.maxSeats) {
            if (s.seatDriven) _state.update { it?.copy(seatMessage = UiText.Res(R.string.session_booking_max_per_order, s.maxSeats)) }
            return
        }
        // The map answers the tap at once, as the web's does: the hold or release follows behind
        // it, and a seat the server refuses comes back out of the pick with the reason.
        when (tap) {
            is SeatLayout.Tap.Release -> {
                seatTapCount++
                _state.update {
                    it?.copy(seatMessage = null, heldSeatIds = it.heldSeatIds - tap.ids.toSet())
                        ?.fittingTicketsToPick(before = it.heldSeatIds.size)?.withCoveringCredit()
                }
                pendingReleaseIds.count(tap.ids)
                runSeatTap {
                    try {
                        runCatching { repository.release(s.detail.id, s.holderKey, s.idsOf(tap.ids)) }
                    } finally {
                        pendingReleaseIds.uncount(tap.ids)
                    }
                    requote()
                }
            }
            is SeatLayout.Tap.Hold -> {
                val before = s.heldSeatIds
                val kept = before.filterNot { it in tap.releasing }
                _state.update {
                    it?.copy(seatMessage = null, heldSeatIds = kept + tap.ids.filterNot { id -> id in kept })
                        ?.fittingTicketsToPick(before = it.heldSeatIds.size)?.withCoveringCredit()
                }
                val tapped = ++seatTapCount
                pendingSeatIds.count(tap.ids)
                runSeatTap {
                    try {
                        hold(s, seat, tap, before = before, tapped = tapped)
                    } finally {
                        pendingSeatIds.uncount(tap.ids)
                    }
                }
            }
        }
    }

    /**
     * A seat tap's trip to the server, after the map has shown it. Taps keep coming while one is on
     * its way, so their holds and releases go out one after another, in the order they were tapped
     * (the queue is fair). Continue, and anything else that holds seats, waits on `holding` until
     * the last has answered.
     */
    private fun runSeatTap(work: suspend () -> Unit) {
        seatTapsPending++
        _state.update { it?.copy(holding = true, seatTapping = true) }
        viewModelScope.launch {
            try {
                seatTapQueue.withLock { work() }
            } finally {
                seatTapsPending--
                if (seatTapsPending == 0) _state.update { it?.copy(holding = false, seatTapping = false) }
            }
        }
    }

    /** A seat tap waits only on a hold that isn't a tap's — a ticket stepper's seat, Clear. Taps behind taps don't. */
    private fun seatTapsBlocked(s: State) = s.holding && seatTapsPending == 0

    /** Whether a hold still on its way should leave `holding` set: a seat tap queued behind it. */
    private val stillHolding get() = seatTapsPending > 0

    /**
     * Takes back a tap the server didn't hold. When nothing was tapped since ([tapped] is still the
     * last tap), the pick goes back to what it was ([before] — a seat a swap was leaving is still held, so it stays the buyer's), less
     * any seat the hold lost. Otherwise just this tap's seats leave the pick, and a seat the swap was
     * leaving is let go. What the hold newly took goes back.
     */
    private suspend fun unpick(s: State, ids: List<String>, held: Set<String>, before: List<String>, tapped: Int, releasing: List<String>, message: UiText?) {
        val lost = ids.filter { it !in held }.toSet()
        var letGo = emptyList<String>()
        _state.update { st ->
            st ?: return@update null
            val next = if (tapped == seatTapCount) {
                letGo = emptyList()
                before.filter { it !in lost }
            } else {
                st.heldSeatIds.filterNot { it in ids && (it !in before || it in lost) }.also { n -> letGo = releasing.filter { it !in n } }
            }
            val fitted = st.copy(heldSeatIds = next, seatMessage = message ?: st.seatMessage).fittingTicketsToPick(before = st.heldSeatIds.size)
            if (st.multiPick) fitted else fitted.withCoveringCredit()
        }
        val now = _state.value?.heldSeatIds.orEmpty()
        val back = ids.filter { it in held && it !in now } + letGo
        if (back.isNotEmpty()) runCatching { repository.release(s.detail.id, s.holderKey, s.idsOf(back)) }
        requote()
    }

    /** Lets [ids] go, and — where every seat is a ticket — a ticket with each; [type]'s first when a − asked. */
    private suspend fun release(s: State, ids: List<String>, type: TicketType? = null) {
        runCatching { repository.release(s.detail.id, s.holderKey, s.idsOf(ids)) }
        _state.update {
            it?.copy(heldSeatIds = it.heldSeatIds - ids.toSet(), holding = stillHolding)?.fittingTicketsToPick(before = it.heldSeatIds.size, type = type)
                ?.withCoveringCredit()
        }
        requote()
    }

    /** Every picked seat let go, as the seat card's "Clear" does — with their tickets, where each seat is one. */
    fun clearSeats() {
        val s = _state.value ?: return
        // An addition's picks go as its own do, keeping the addition's cap.
        if (s.multiPick) {
            val cap = s.pickCap
            releasePicks()
            cap?.let(::setPickCap)
            return
        }
        if (s.holding || s.submitting || s.booked || s.heldSeatIds.isEmpty()) return
        _state.update { it?.copy(seatMessage = null, holding = true) }
        viewModelScope.launch { release(s, s.heldSeatIds) }
    }

    /**
     * A ticket stepper's + where every seat is a ticket: one more seat, held, with a [type] ticket —
     * the best seat in the house for the first, then the best beside the party. The web's
     * `increaseSeatTicket`, though a party the buyer started stays where it is rather than being re-seated.
     */
    private fun addSeat(s: State, type: TicketType) {
        if (s.holding || s.submitting || s.booked) return
        if (s.heldSeatIds.size >= s.maxSeats) {
            _state.update { it?.copy(seatMessage = UiText.Res(R.string.session_booking_max_per_order, s.maxSeats)) }
            return
        }
        val free = { seat: Seat -> seat.freeFor(s.heldSeatIds) }
        val owned = s.seats.filter { it.owned }.map { it.bareId }
        val id = if (s.heldSeatIds.isEmpty()) BestAvailable.spots(s.seats, 1, s.detail.stage, free).firstOrNull()
        else BestAvailable.beside(s.seats, s.heldSeatIds + owned, s.detail.stage, free)
        val seat = s.seats.firstOrNull { it.bareId == id } ?: return
        _state.update { it?.copy(seatMessage = null, holding = true) }
        viewModelScope.launch { hold(s, seat, SeatLayout.Tap.Hold(listOf(seat.bareId), releasing = emptyList()), type) }
    }

    /** A ticket stepper's − where every seat is a ticket: a [type] ticket goes, with the seat at the party's edge. */
    private fun removeSeat(s: State, type: TicketType) {
        if (s.holding || s.submitting || s.booked) return
        val kept = SeatLayout.withoutEdge(s.heldSeatIds, s.seats, s.detail.stage)
        val dropped = s.heldSeatIds.filterNot { it in kept }
        if (dropped.isEmpty()) return
        _state.update { it?.copy(seatMessage = null, holding = true) }
        viewModelScope.launch { release(s, dropped, type) }
    }

    /**
     * Holds [tap]'s seats. A tap the map already shows as picked passes [before] (the pick before
     * it) and [tapped] (its place in the taps), and a refusal takes it back ([unpick]); a ticket
     * stepper's seat, held before it shows, passes neither.
     */
    private suspend fun hold(
        s: State,
        seat: Seat,
        tap: SeatLayout.Tap.Hold,
        type: TicketType? = null,
        before: List<String>? = null,
        tapped: Int = 0,
    ) {
        val shown = before != null
        val (held, error, expiresAt) = try {
            repository.holdAll(s.detail.id, s.idsOf(tap.ids), s.holderKey, s.admissionToken)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            if (shown) unpick(s, tap.ids, emptySet(), before!!, tapped, tap.releasing, e.userText(s.holdFailedMessage))
            else _state.update { it?.copy(holding = stillHolding, seatMessage = e.userText(s.holdFailedMessage)) }
            return
        }
        // A turn that ran out while picking: the hold was refused, and the screen goes back to the line.
        if (held.isEmpty() && s.admissionLapsed) {
            if (shown) unpick(s, tap.ids, emptySet(), before!!, tapped, tap.releasing, error.orUiText(s.holdFailedMessage))
            else _state.update { it?.copy(holding = stillHolding, seatMessage = error.orUiText(s.holdFailedMessage)) }
            rejoinIfAdmissionLapsed()
            return
        }
        val kept = s.heldSeatIds.filterNot { it in tap.releasing }
        if (tap.ids.all { it in held }) {
            _state.update { current ->
                current ?: return@update null
                if (shown) {
                    current.copy(seatHoldExpiresAt = expiresAt ?: current.seatHoldExpiresAt)
                } else {
                    val pick = kept + tap.ids.filterNot { it in kept }
                    current.copy(heldSeatIds = pick, holding = stillHolding, seatHoldExpiresAt = expiresAt ?: current.seatHoldExpiresAt)
                        .fittingTicketsToPick(before = current.heldSeatIds.size, type = type).withCoveringCredit()
                }
            }
            runCatching { repository.release(s.detail.id, s.holderKey, s.idsOf(tap.releasing)) }
            requote()
            return
        }
        // Half a pair is no pick: a space without the companion it was taken for, or a companion the
        // hold refused alone. What was newly held goes back; a seat already theirs that came back lost
        // is gone from the pick.
        val lost = tap.ids.firstOrNull { it !in held } ?: seat.bareId
        val message = when {
            // The space beside the tapped companion is the news.
            lost != seat.bareId -> UiText.Res(R.string.session_booking_space_taken, seat.label)
            error != null -> error.orUiText(s.holdFailedMessage)
            else -> UiText.Res(s.seatTakenMessage, seat.label)
        }
        if (shown) {
            unpick(s, tap.ids, held, before!!, tapped, tap.releasing, message)
        } else {
            runCatching { repository.release(s.detail.id, s.holderKey, s.idsOf(tap.ids.filter { it in held && it !in kept })) }
            _state.update { current ->
                current?.copy(heldSeatIds = kept.filter { it !in tap.ids || it in held }, holding = stillHolding, seatMessage = message)
                    ?.fittingTicketsToPick(before = current.heldSeatIds.size)?.withCoveringCredit()
            }
        }
        loadSeats(seatedSections(s))
    }

    private fun State.idsOf(bare: List<String>): List<Id> = bare.mapNotNull { id -> (seats.firstOrNull { it.bareId == id } ?: seatsSeen[id])?.id }

    private fun State.withPick(pick: List<String>) = copy(heldSeatIds = pick, seats = SeatLayout.resolving(seats, pick, maxSeats))

    /** The party's rows matched to the pick; the same instance when nothing moves. */
    private fun State.withPartySpots(): State {
        val next = BookingParty.assignSpots(partySpots, heldSeatIds, if (seatsParty) partySize else 0)
        return if (next == partySpots) this else copy(partySpots = next)
    }

    /**
     * A ticket for each seat in the pick, and the ones it added taken back when it shrinks: a pair
     * swapped for one seat, or let go, leaves the order as the buyer had it. Where every seat is a
     * ticket, each seat the pick gained over [before] brings one ([type]'s, from a +) and each it lost
     * takes one away — a seat added to a party with tickets still unseated seats one of them instead.
     */
    private fun State.fittingTicketsToPick(before: Int = heldSeatIds.size, type: TicketType? = null): State {
        // A multi-seat pick prices each seat itself.
        if (multiPick) return withPick(heldSeatIds)
        if (seatDriven && ticketQuote != null) {
            // A hand-off's quote: the first seats take its bands in turn.
            return copy(tickets = tickets.quotedForSeats(heldSeatIds.size, ticketQuote), ticketsAddedForPick = emptyMap()).withPick(heldSeatIds)
        }
        if (seatDriven) {
            val seats = heldSeatIds.size
            val party = when {
                seats > before && type != null -> tickets.partySize + seats - before
                seats < before -> max(seats, tickets.partySize - (before - seats))
                else -> max(seats, tickets.partySize)
            }
            return copy(tickets = tickets.seatedParty(party, type), ticketsAddedForPick = emptyMap()).withPick(heldSeatIds)
        }
        val (fitted, added) = tickets.fittingParty(heldSeatIds.size, ticketsAddedForPick)
        return copy(tickets = fitted, ticketsAddedForPick = added).withPick(heldSeatIds)
    }

    /** A seat for each ticket no more: a party cut below its pick lets the companion seat go and keeps the wheelchair space. */
    private fun State.fittingPickToParty(): State {
        if (multiPick) return this
        val kept = SeatLayout.trimmed(heldSeatIds, seats, if (tickets.sellsTicketTypes) tickets.partySize else 1)
        val dropped = heldSeatIds.filterNot { it in kept }
        if (dropped.isNotEmpty()) {
            val ids = idsOf(dropped)
            viewModelScope.launch { runCatching { repository.release(detail.id, holderKey, ids) } }
        }
        return withPick(kept)
    }

    fun increment(type: TicketType) {
        // The buyer's own + ends a hand-off's quote; the tickets it came to stay as they are.
        _state.update { it?.copy(ticketQuote = null) }
        val s = _state.value ?: return
        if (s.seatDriven && s.seats.isNotEmpty()) {
            forgetRefusal()
            return addSeat(s, type)
        }
        // A + or − the buyer taps makes every ticket theirs: none is taken back when the pick shrinks.
        _state.update { it?.copy(tickets = it.tickets.increment(type), ticketsAddedForPick = emptyMap())?.withCoveringCredit() }
        forgetRefusal()
        requote()
    }

    fun decrement(type: TicketType) {
        _state.update { it?.copy(ticketQuote = null) }
        val s = _state.value ?: return
        // Tickets still waiting for a seat go before a seat does.
        if (s.seatDriven && s.heldSeatIds.isNotEmpty() && s.heldSeatIds.size >= s.tickets.partySize) {
            forgetRefusal()
            return removeSeat(s, type)
        }
        _state.update { it?.copy(tickets = it.tickets.decrement(type), ticketsAddedForPick = emptyMap())?.fittingPickToParty()?.withCoveringCredit() }
        forgetRefusal()
        requote()
    }

    /**
     * A refusal answers the quantity the buyer asked for; once they change it, it no longer does. Only
     * the buyer's own + and − forget it — an order lowered to fit, or a reload, keeps it.
     */
    private fun forgetRefusal() {
        placeHold.clearRefusal()
        _state.update { it?.copy(placesAdjusted = false) }
    }

    /**
     * Continue, on the way to checkout. On a capped session the places are held first, so the buyer
     * who loses the race for the last ones hears it here, before any card. Seats were held as they
     * were picked; a waitlist place holds nothing. Only a definite refusal keeps them on this screen —
     * a hold that doesn't answer lets them through, since checkout holds again before it charges.
     */
    fun continueToCheckout(open: () -> Unit) {
        if (placeHold.state.value.holding) return
        // A new checkout asks afresh: a tick (or an error) from the last one
        // was about that party, and "I'm 18" doesn't cover a party of four.
        _state.update { it?.copy(ageRuleAccepted = false, ageRuleInvalid = false) }
        val s = _state.value ?: return
        // Drawn from the kept answer: nothing goes on until the fresh read lands.
        if (s.fromKeptAnswer) return
        if (!s.detail.holdsPlaces || s.joinsWaitlist || s.detail.requiresSeat) return open()
        val places = s.places
        _state.update { it?.copy(placesAdjusted = false) }
        viewModelScope.launch {
            when {
                placeHold.take(places) != PlaceHoldModel.TakeResult.Refused -> open()
                // Changed while the hold was on its way: the refusal answers an order that's gone.
                _state.value?.places != places -> placeHold.clearRefusal()
                else -> fitToPlacesLeft()
            }
        }
    }

    /**
     * Fewer places are left than the buyer asked for: when the order is all one ticket type, lower it
     * to what is left — there is only one way to — and say so. With several types, which to cut is
     * the buyer's call. Nothing is held until they continue again.
     */
    private fun fitToPlacesLeft() {
        val left = placeHold.state.value.refusedPlacesLeft ?: return
        val s = _state.value ?: return
        val chosen = s.tickets.types.filter { s.tickets.quantity(it) > 0 }
        if (chosen.size != 1) return
        val type = chosen.single()
        // A group rate drops only to whole sets.
        val fitted = type.wholeSets(left)
        // Only ever lower it: never more than the buyer chose.
        if (fitted < 1 || fitted >= s.tickets.quantity(type)) return
        _state.update { it?.copy(tickets = it.tickets.withQuantity(type, fitted), placesAdjusted = true)?.withCoveringCredit() }
        requote()
    }

    /**
     * Back from a checkout whose hold was lost to the choices under it — with the order lowered to
     * what is left when it is all one ticket type, as a refusal at Continue would have.
     */
    fun changeOrder() = fitToPlacesLeft()

    /**
     * Drops a pass picked for a smaller party once it can't cover this one. Left selected, the
     * order would show a $0 total and no tip for a pass the checkout no longer sends.
     */
    private fun State.withCoveringCredit(): State =
        if (creditId != null && creditOptions.none { it.id == creditId }) copy(creditId = null) else this

    /** Pays with the card ([id] null) or a held pass or membership; either puts back a pass to buy and the gift card. */
    fun selectCredit(id: Id?) {
        passQuoteJob?.cancel()
        _state.update { it?.copy(creditId = id, buyPassId = null, giftCardChosen = false, creditFromKeptAnswer = false) }
        requote()
    }

    /**
     * Pays with the gift card the buyer holds here: it spends no pass, and buys none, and a gift card
     * code applied from the sheet is put aside (an order spends one gift card).
     */
    fun selectGiftCard() {
        passQuoteJob?.cancel()
        _state.update { it?.copy(creditId = null, buyPassId = null, giftCardChosen = true, creditFromKeptAnswer = false, giftCardCode = "") }
        requote()
    }

    /** The pass last picked to buy, so "Buy a pass" picked again after the card comes back to it. */
    private var lastBuyPassId: Id? = null

    /**
     * "Buy a pass" picked as the way to pay: the pass last picked there while it is still offered,
     * else the first — the default the sheet opened on. iPhone's `chooseBuyPass`.
     */
    fun chooseBuyPass() {
        val passes = _state.value?.buyablePasses ?: return
        val id = passes.firstOrNull { it.id == lastBuyPassId }?.id ?: passes.firstOrNull()?.id ?: return
        selectBuyPass(id)
    }

    /** Buys [id] with this booking and books with it ("Buy a pass"), priced by the pass's own quote. */
    fun selectBuyPass(id: Id) {
        val s = _state.value ?: return
        if (s.buyablePasses.none { it.id == id }) return
        lastBuyPassId = id
        _state.update { it?.copy(buyPassId = id, creditId = null, giftCardChosen = false, error = null, creditFromKeptAnswer = false) }
        if (s.passQuoteId == id && s.passQuote != null) return
        passQuoteJob?.cancel()
        passQuoteJob = viewModelScope.launch {
            // A request that fails is asked for again on the web's schedule while the same pass stays
            // picked: a newer pick or a card cancels this job. Without it one dropped request left the
            // untaxed list price on Pay until the buyer picked the pass again.
            for (attempt in 0..PASS_QUOTE_RETRY_DELAYS_MS.size) {
                try {
                    val result = repository.previewPass(id)
                    val message = result.errors.firstOrNull()?.message
                    _state.update {
                        when {
                            it == null || it.buyPassId != id -> it
                            message != null -> it.copy(passQuote = null, passQuoteId = null, error = UiText.Raw(message))
                            else -> it.copy(passQuote = result.preview, passQuoteId = id)
                        }
                    }
                    return@launch
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    // The pass's own price stands until a quote lands; Pay still prices it at the mint.
                }
                val pause = PASS_QUOTE_RETRY_DELAYS_MS.getOrNull(attempt) ?: return@launch
                delay(pause)
                if (_state.value?.buyPassId != id) return@launch
            }
        }
    }

    fun selectTip(percent: Int) {
        _state.update { it?.copy(tipPercent = percent) }
        requote()
    }

    /**
     * The donation as typed, re-priced as the buyer types — [requote] already waits out a
     * burst of keystrokes. Waiting for the field to lose focus left the total showing the
     * old amount, because tapping elsewhere in a Compose sheet doesn't clear focus.
     */
    fun setDonationText(text: String) {
        _state.update { it?.copy(donationText = text) }
        requote()
    }

    /** A guest prices with the viewer's guest passes, so switching to or from one reloads. */
    fun selectAttendee(attendee: Attendee, sessionId: String) {
        val previous = _state.value ?: return
        val switchesCounter = (attendee == Attendee.Guest) != (previous.attendee == Attendee.Guest)
        // Guest passes are a different set of credits: preselect again from the reload.
        _state.update {
            it?.copy(
                attendee = attendee,
                creditId = if (switchesCounter) null else it.creditId,
                creditPreselected = if (switchesCounter) false else it.creditPreselected,
            )
        }
        if ((attendee == Attendee.Guest) != (previous.attendee == Attendee.Guest)) load(sessionId) else requote()
    }

    fun setGuestName(name: String) = _state.update { it?.copy(guestName = name) }
    fun setGuestEmail(email: String) = _state.update { it?.copy(guestEmail = email) }

    // region Party

    private var nextGuestKey = 1

    /**
     * Adds a guest to the booking. On a map they get the best free spot beside the party, which a
     * tap on another spot (after letting this one go) moves — the web's `addPartyGuest`.
     */
    fun addPartyGuest(signedIn: Boolean) {
        val s = _state.value ?: return
        // Drawn from the kept answer: a guest's spot waits for this sheet's own seats.
        if (!s.canAddPartyGuest(signedIn) || s.submitting || s.fromKeptAnswer) return
        val guest = PartyGuest(key = "guest-${nextGuestKey++}")
        _state.update { it?.copy(partyGuests = it.partyGuests + guest)?.let { st -> st.withPick(st.heldSeatIds) }?.withPartySpots()?.withCoveringCredit() }
        _state.value?.takeIf { it.seatsParty && it.seats.isNotEmpty() }?.let(::seatNewGuest)
        retakePlaces()
        requote()
    }

    /**
     * Undo for [removePartyGuest]: puts the guest back as a new row with their name and email, in
     * the spot they let go of if it is still free, else the best free spot beside the party. Does
     * nothing when the order has no room for another guest — the web's `#restorePartyGuest`.
     */
    fun restorePartyGuest(removed: RemovedPartyGuest, signedIn: Boolean) {
        val s = _state.value ?: return
        if (!s.canAddPartyGuest(signedIn) || s.submitting) return
        val guest = PartyGuest(key = "guest-${nextGuestKey++}", name = removed.guest.name, email = removed.guest.email)
        _state.update { it?.copy(partyGuests = it.partyGuests + guest)?.let { st -> st.withPick(st.heldSeatIds) }?.withPartySpots()?.withCoveringCredit() }
        // Holding the spot again before its release has landed would let the server take the
        // release last and free the restored guest's spot; iPhone awaits the release on remove.
        val release = partyReleaseJob?.takeIf { it.isActive }
        if (release == null) {
            _state.value?.takeIf { it.seatsParty && it.seats.isNotEmpty() }?.let { seatNewGuest(it, prefer = removed.spot) }
        } else {
            viewModelScope.launch {
                release.join()
                _state.value?.takeIf { it.seatsParty && it.seats.isNotEmpty() }?.let { seatNewGuest(it, prefer = removed.spot) }
            }
        }
        retakePlaces()
        requote()
    }

    /**
     * Holds a spot for the guest just added: [prefer] when it is still free, else the best free
     * spot beside the party.
     */
    private fun seatNewGuest(s: State, prefer: String? = null) {
        if (s.holding || s.heldSeatIds.size >= s.maxSeats) return
        val free = { seat: Seat -> seat.freeFor(s.heldSeatIds) }
        val owned = s.seats.filter { it.owned }.map { it.bareId }
        val id = prefer?.takeIf { bare -> bare !in s.heldSeatIds && s.seats.any { it.bareId == bare && free(it) } }
            ?: if (s.heldSeatIds.isEmpty()) BestAvailable.spots(s.seats, 1, s.detail.stage, free).firstOrNull()
            else BestAvailable.beside(s.seats, s.heldSeatIds + owned, s.detail.stage, free)
        val seat = s.seats.firstOrNull { it.bareId == id } ?: return
        _state.update { it?.copy(seatMessage = null, holding = true) }
        viewModelScope.launch { hold(s, seat, SeatLayout.Tap.Hold(listOf(seat.bareId), releasing = emptyList())) }
    }

    /**
     * Takes a guest off the booking, and gives their spot back. Answers who left and the spot they
     * sat in, for Undo ([restorePartyGuest]), or null when nobody was taken off.
     */
    fun removePartyGuest(key: String): RemovedPartyGuest? {
        val s = _state.value ?: return null
        // A hold in flight answers the party as it was; wait for it.
        if (s.holding || s.submitting || s.booked) return null
        val index = s.partyGuests.indexOfFirst { it.key == key }
        if (index == -1) return null
        val spot = s.partySpots.getOrNull(index + 1)
        _state.update { st ->
            st ?: return@update null
            st.copy(
                partyGuests = st.partyGuests.filterNot { it.key == key },
                // The rows after theirs move up with their spots.
                partySpots = st.partySpots.filterIndexed { row, _ -> row != index + 1 },
            ).withPick(if (spot == null) st.heldSeatIds else st.heldSeatIds - spot).withPartySpots().withCoveringCredit()
        }
        if (spot != null) {
            val ids = s.idsOf(listOf(spot))
            partyReleaseJob = viewModelScope.launch { runCatching { repository.release(s.detail.id, s.holderKey, ids) } }
        }
        retakePlaces()
        requote()
        return RemovedPartyGuest(s.partyGuests[index], spot)
    }

    /** Lets a row's spot go, so the next tap on the map is theirs. */
    fun releasePartySpot(bareId: String) {
        val s = _state.value ?: return
        val seat = s.seatFor(bareId) ?: return
        if (bareId in s.heldSeatIds) toggleSeat(seat)
    }

    fun setPartyGuestName(key: String, name: String) = _state.update { st ->
        st?.copy(partyGuests = st.partyGuests.map { if (it.key == key) it.copy(name = name) else it })
    }

    fun setPartyGuestEmail(key: String, email: String) = _state.update { st ->
        st?.copy(partyGuests = st.partyGuests.map { if (it.key == key) it.copy(email = email) else it })
    }

    /**
     * A party that grows or shrinks after Continue held its places holds the new count: checkout
     * takes the hold under the same key, and holds again before it charges regardless.
     */
    private fun retakePlaces() {
        val s = _state.value ?: return
        if (!s.detail.holdsPlaces || s.joinsWaitlist || s.detail.requiresSeat) return
        if (placeHold.state.value.hold == null) return
        viewModelScope.launch { placeHold.take(s.places) }
    }

    // endregion

    /**
     * Tries [candidate] as this order's [kind] of code, priced with everything else as it stands:
     * it sticks only when the preview takes money off for it — whatever the preview says about any
     * other input — and then the order is re-priced with it. Null when it took, else why not (the
     * server's words for that code's own field, or ours).
     */
    suspend fun tryCode(kind: CheckoutCodeKind, candidate: String): UiText? {
        val s = _state.value ?: return null
        val giftCard = kind == CheckoutCodeKind.GiftCard
        // A gift card code is tried in the held card's place, as it would be spent.
        val trial = if (giftCard) s.copy(giftCardCode = candidate, giftCardChosen = false) else s.copy(discountCode = candidate)
        val fallback = if (giftCard) R.string.checkout_gift_card_invalid else R.string.checkout_discount_invalid
        val result = try {
            repository.quote(order(trial, quote = true))
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            return e.userText(R.string.design_generic_error)
        }
        val credited = when (result) {
            is QuoteResult.Priced -> if (giftCard) result.quote.giftCardTotal > 0 else result.quote.discountApplied
            is QuoteResult.Rejected ->
                if (giftCard) (result.credits["giftCard"] ?: 0) > 0
                else (result.credits["discountCode"] ?: 0) > 0 || result.discountTotal > 0
        }
        if (!credited) {
            val own = (result as? QuoteResult.Rejected)?.message(if (giftCard) "giftCardCode" else "discountCode")
            return own.orUiText(fallback)
        }
        _state.update {
            // A gift card code replaces the held card for this checkout; the card pays the rest.
            val applied = if (giftCard) it?.copy(giftCardCode = candidate, giftCardChosen = false) else it?.copy(discountCode = candidate)
            if (result is QuoteResult.Priced) applied?.copy(quote = result.quote, error = null) else applied
        }
        requote()
        return null
    }

    /** Takes [kind]'s applied code off the order, and re-prices it. */
    fun removeCode(kind: CheckoutCodeKind) {
        _state.update { if (kind == CheckoutCodeKind.GiftCard) it?.copy(giftCardCode = "") else it?.copy(discountCode = "") }
        requote()
    }
    fun updateForm(form: RegistrationFormState) = _state.update { it?.copy(form = form) }

    /**
     * What an unnamed guest is called in a price preview — "Guest 2" — set by the screen from its
     * strings. Only ever sent to be priced, never booked.
     */
    var quoteGuestName: (number: Int) -> String = { "Guest $it" }

    /**
     * The order as checkout sends it. A [quote] prices it: a guest still being typed goes under a
     * placeholder name so the party is priced as it grows, before everyone is named.
     */
    private fun order(s: State, quote: Boolean = false): SessionOrder {
        // With guests, each person's item names the spot their row sits in.
        val rowSpots = s.partySpots.map { id -> id?.let { s.seatFor(it)?.id } }
        return order(s, rowSpots, quote)
    }

    private fun order(s: State, rowSpots: List<Id?>, quote: Boolean = false) = SessionOrder(
        sessionId = s.detail.id,
        prices = s.tickets.priceInputs,
        attendee = s.attendee,
        guestName = if (quote && s.attendee == Attendee.Guest && s.guestName.isBlank()) quoteGuestName(1) else s.guestName,
        guestEmail = if (quote && s.attendee == Attendee.Guest) BookingParty.quotedEmail(s.guestEmail, s.detail.guestDetails) else s.guestEmail,
        spotIds = if (s.partyGuests.isEmpty()) s.heldSeats.map { it.id } else listOfNotNull(rowSpots.getOrNull(0)),
        guests = (if (quote) BookingParty.quoted(s.partyGuests, quoteGuestName, if (s.attendee == Attendee.Guest) 2 else 1, s.detail.guestDetails) else s.partyGuests)
            .mapIndexed { index, guest -> PartyGuestOrder(guest, rowSpots.getOrNull(index + 1)) },
        // Every checkout, not only a seated one: general-admission places are held under the same
        // key, and the order takes that hold rather than counting it as somebody else's.
        spotHolderKey = s.holderKey,
        creditId = s.spendingCreditId,
        // Codes ride only a card checkout, as the tip and the donation do. A held gift card is
        // settled by its code, as the web's `#checkoutGiftCardCode` sends it.
        discountCode = if (s.paysByCard) s.discountCode else "",
        giftCardCode = when {
            s.paysWithGiftCard -> s.heldGiftCard?.code.orEmpty()
            s.paysByCard -> s.giftCardCode
            else -> ""
        },
        tipAmount = s.tipAmount,
        donationAmount = s.donationAmount,
        formData = s.form.formData(),
        buyer = if (s.asGuestBuyer) s.guestBuyer?.input else null,
        previewBuyer = if (s.asGuestBuyer) s.guestBuyer?.previewInput else null,
        admissionToken = s.admissionToken,
        // Pay never reaches checkout unticked, so a minimum age always sends `true`; no rule sends nothing.
        ageRuleAccepted = if (s.ageRuleToConfirm != null && s.ageRuleAccepted) true else null,
    )

    /** Ticks or unticks the door age rule's checkbox; ticking clears its error. */
    fun setAgeRuleAccepted(accepted: Boolean) = _state.update {
        it?.copy(ageRuleAccepted = accepted, ageRuleInvalid = it.ageRuleInvalid && !accepted)
    }

    private fun refuseForAgeRule() = _state.update {
        it?.copy(submitting = false, ageRuleAccepted = false, ageRuleInvalid = true, ageRuleNudge = it.ageRuleNudge + 1)
    }

    /** Whether the checkout that's opening is a guest buyer's (signed out, business takes guests). */
    fun setAsGuestBuyer(asGuest: Boolean) = _state.update { it?.copy(asGuestBuyer = asGuest && it.guestBuyer != null) }

    fun updateGuestBuyer(guest: GuestBuyer) {
        val emailChanged = _state.value?.guestBuyer?.email != guest.email
        _state.update { it?.copy(guestBuyer = guest) }
        if (emailChanged) requote()
    }

    /**
     * The challenge token is single use: once a checkout or waitlist join
     * minted with it didn't complete, the next attempt needs a fresh one.
     */
    private fun spendChallenge() = _state.update { st ->
        if (st != null && st.asGuestBuyer) st.copy(guestBuyer = st.guestBuyer?.resetChallenge()) else st
    }

    /** Re-prices the order once the picks settle; a bad code comes back here. */
    fun requote() {
        quoteJob?.cancel()
        val s = _state.value ?: return
        if (!s.ticketsReady || s.joinsWaitlist) {
            _state.update { it?.copy(quote = null) }
            return
        }
        quoteJob = viewModelScope.launch {
            delay(300)
            val current = _state.value ?: return@launch
            when (val result = runCatching { repository.quote(order(current, quote = true)) }.getOrNull()) {
                is QuoteResult.Priced -> _state.update { it?.copy(quote = result.quote, error = null) }
                is QuoteResult.Rejected -> _state.update {
                    it?.copy(quote = null, error = result.message.orUiText(R.string.design_generic_error))
                }
                null -> Unit
            }
        }
    }

    /**
     * Pay. [pay] presents Stripe for an intent minted on [stripeAccountId], confirming with
     * `publishableKey` — the pass's own when buying one, null for the session's.
     */
    fun submit(pay: suspend (clientSecret: String, stripeAccountId: String?, publishableKey: String?) -> CheckoutOutcome) {
        val s = _state.value ?: return
        if (!s.canSubmit || s.holdLost(placeHold.state.value)) return
        _state.update { it?.copy(submitting = true, error = null) }
        if (s.joinsWaitlist) {
            viewModelScope.launch {
                val admissions = maxOf(1, s.tickets.partySize)
                val credit = s.creditOptions.firstOrNull { it.id == s.creditId }
                val result = try {
                    repository.joinWaitlist(order(s), admissions, credit)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    fail(e.userText(R.string.design_generic_error))
                    return@launch
                }
                when (result) {
                    is WaitlistJoin.Joined -> _state.update {
                        it?.copy(
                            submitting = false,
                            waitlisted = true,
                            completedGuest = CompletedGuest.of(s.asGuestBuyer, s.guestBuyer),
                            bookedAdmissions = admissions,
                            waitlistPosition = result.position.takeIf { s.detail.showsWaitlistPosition },
                        )
                    }
                    is WaitlistJoin.Failed -> fail(result.message.orUiText(R.string.design_generic_error))
                }
            }
            return
        }
        paidPurchaseId?.let { purchase ->
            viewModelScope.launch { fulfil(purchase, s) }
            return
        }
        val pass = s.buyingPass
        viewModelScope.launch {
            // Buying a pass: it is bought first, as its own order, and the place is then booked
            // with it. A pass that doesn't land leaves the booking alone. The sheet stays exactly as
            // the buyer saw it from the tap until the booked page — only Pay spins — so the booking
            // is made from [ready], the pass held, without putting it on screen.
            val ready = if (pass != null) buyPass(s, pass, pay) else s
            if (ready == null) return@launch
            checkoutSeat(ready) { secret, account -> pay(secret, account, null) }
            // Bought, but the booking didn't go through: the pass stays the buyer's, now picked as
            // the way to pay, so a retry books with it rather than buying another.
            if (pass != null && _state.value?.booked == false) {
                _state.update {
                    it?.copy(detail = ready.detail, buyPassId = null, creditId = ready.creditId, creditPreselected = true)
                }
            }
        }
    }

    /** Books the place, paying what's owed by card through [pay]. */
    private suspend fun checkoutSeat(s: State, pay: suspend (clientSecret: String, stripeAccountId: String?) -> CheckoutOutcome) {
        run {
            try {
                // Only a quote priced the way this order pays: one for the card is no tax figure for a pass.
                val taxCalculationId = s.quote?.takeIf { it.creditId == s.spendingCreditId }?.taxCalculationId
                when (val result = repository.checkout(order(s), taxCalculationId)) {
                    is AppointmentCheckoutResult.Failed -> {
                        val placesLeft = result.placesLeft
                        if (placesLeft != null) {
                            // The places went before any charge: the hold ends the way a refused
                            // renewal does, and says so where Pay was — not as an error over the form.
                            placeHold.refusedAtPay(placesLeft)
                            _state.update { it?.copy(submitting = false, error = null, soldOutAtPay = it.soldOutAtPay || placesLeft == 0) }
                            spendChallenge()
                        } else if (result.field == AGE_RULE_FIELD) {
                            // The server's refusal lands on the checkbox's own row, in the row's words.
                            refuseForAgeRule()
                            spendChallenge()
                        } else {
                            fail(result.message.orUiText(R.string.design_generic_error))
                        }
                        rejoinIfAdmissionLapsed()
                        loadSeats(seatedSections(s))
                    }
                    is AppointmentCheckoutResult.Completed -> finish(s, result.confirmationCode, result.receiptUrl, result.bookings)
                    // The order holds the places now, for a full payment window; a checkout that
                    // failed before it existed keeps counting down.
                    is AppointmentCheckoutResult.NeedsPayment -> when (val outcome = placeHold.settle().let { pay(result.clientSecret, result.stripeAccountId) }) {
                        is CheckoutOutcome.Completed -> fulfil(result.purchaseId, s, result.confirmationCode)
                        is CheckoutOutcome.Canceled -> {
                            _state.update { it?.copy(submitting = false) }
                            spendChallenge()
                        }
                        is CheckoutOutcome.Failed -> fail(outcome.message.orUiText(R.string.common_payment_failed))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                fail(e.userText(R.string.design_generic_error))
            }
        }
    }

    /**
     * Buys [pass] as its own order — the web's buy-a-pass chain — and puts this booking on the
     * credit it minted, read back from the session's payment options. Null when the pass didn't
     * land; the booking is then left alone. A pass bought whose booking then fails stays the
     * buyer's, picked as the way to pay, so a retry books with it rather than buying again.
     */
    private suspend fun buyPass(
        s: State,
        pass: BuyablePass,
        pay: suspend (clientSecret: String, stripeAccountId: String?, publishableKey: String?) -> CheckoutOutcome,
    ): State? {
        val before = s.detail.creditOptions.map { it.id }.toSet()
        try {
            val paid = paidPassPurchaseId
            if (paid != null) {
                // Charged already: only fulfil it.
                completePass(paid) ?: return null
            } else {
                val quoted = s.passQuote?.takeIf { s.passQuoteId == pass.id }?.taxCalculationId
                when (val result = repository.buyPass(pass.id, quoted)) {
                    is CheckoutResult.Failed -> {
                        fail(result.message.orUiText(R.string.common_payment_failed))
                        return null
                    }
                    is CheckoutResult.NeedsPayment -> when (val outcome = pay(result.clientSecret, result.stripeAccountId, pass.stripePublishableKey)) {
                        is CheckoutOutcome.Completed -> completePass(result.purchaseId) ?: return null
                        is CheckoutOutcome.Canceled -> {
                            _state.update { it?.copy(submitting = false) }
                            return null
                        }
                        is CheckoutOutcome.Failed -> {
                            fail(outcome.message.orUiText(R.string.common_payment_failed))
                            return null
                        }
                    }
                    // Nothing owed: the server fulfilled it outright.
                    is CheckoutResult.Purchased, is CheckoutResult.Booked -> Unit
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            fail(e.userText(R.string.common_payment_failed))
            return null
        }
        // The pass is the buyer's now: read it back as a credit to spend.
        val fresh = try {
            repository.session(s.detail.id, s.holderKey)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            null
        }
        val bought = fresh?.creditOptions?.let { options ->
            options.firstOrNull { it.productId == pass.id && it.id !in before } ?: options.firstOrNull { it.productId == pass.id }
        }
        if (fresh == null || bought == null) {
            _state.update { it?.copy(submitting = false, buyPassId = null, error = UiText.Res(R.string.session_booking_buy_pass_book_with_it)) }
            return null
        }
        // Read back, but not put on screen: the sheet keeps the pass being bought, Pay spinning,
        // while the booking is made with the credit it minted.
        return _state.value?.copy(detail = fresh, buyPassId = null, creditId = bought.id, creditPreselected = true)
    }

    /** Fulfils the pass's order; on failure it is remembered as paid, so a retry never charges again. */
    private suspend fun completePass(purchaseId: Id): Unit? = try {
        repository.completePass(purchaseId)
        paidPassPurchaseId = null
        Unit
    } catch (e: Exception) {
        e.rethrowIfCancellation()
        paidPassPurchaseId = purchaseId
        fail(e.userText(R.string.session_booking_fulfil_failed))
        null
    }

    private suspend fun fulfil(purchaseId: Id, s: State, confirmationCode: String? = null) {
        try {
            val completed = repository.complete(purchaseId)
            paidPurchaseId = null
            finish(s, completed.confirmationCode ?: confirmationCode, completed.receiptUrl, completed.bookings, completed.cards)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            paidPurchaseId = purchaseId
            fail(e.userText(R.string.session_booking_fulfil_failed))
        }
    }

    private fun finish(
        s: State,
        confirmationCode: String? = null,
        receiptUrl: String? = null,
        bookings: List<CheckoutBooking> = emptyList(),
        cards: List<PaidCard> = emptyList(),
    ) = _state.update {
        // What paid, read before the booking spends it: the credit and what is left on it after —
        // or the card, named by the cards the completion read back.
        val payment = BookedPayment.of(s.creditOptions.firstOrNull { c -> c.id == s.spendingCreditId }, s.places, s.amountDue)
            .let { paid -> if (paid is BookedPayment.Card) paid.copy(cards = cards) else paid }
        val code = confirmationCode?.takeIf { code -> code.isNotBlank() }
        // Booked only for others: each booking the order made is a guest's, named in the order the
        // checkout sent them — the "Added" step's rows and the check-in step's codes.
        val guests = if (s.attendee == Attendee.Guest) {
            BookingConfirmation.guestsBooked(bookings, listOf(s.guestName) + s.partyGuests.map { g -> g.name }, payment, code, receiptUrl)
        } else {
            emptyList()
        }
        it?.copy(
            submitting = false,
            booked = true,
            completedGuest = CompletedGuest.of(s.asGuestBuyer, s.guestBuyer),
            bookedAdmissions = s.places,
            bookedSeatLabels = s.heldSeatLabels,
            confirmation = BookingConfirmation(
                payment,
                code,
                spots = s.heldSeatLabels,
                receiptUrl = receiptUrl,
                guests = guests,
                // A ticket order's tickets are read back for their stubs; a plain place has none.
                ticketsBookingId = bookings.firstOrNull()?.id?.takeIf { s.attendee != Attendee.Guest && s.detail.isTicketed },
            ),
        )
    }

    private fun fail(message: UiText) {
        _state.update { it?.copy(submitting = false, error = message) }
        spendChallenge()
    }

    /** Lets the held seat go when the buyer leaves without buying (an addition: only the seats it held). */
    override fun onCleared() {
        val s = _state.value ?: return
        if (s.booked) return
        if (s.multiPick) {
            // An addition lets go only the seats it held itself.
            val spots = picksToRelease(s.picked, heldHere)
            if (spots.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { repository.release(s.detail.id, s.holderKey, spots) }
            }
            return
        }
        // The places Continue held go back on sale now, not when the hold lapses. The view model's
        // own scope is already cancelled; the release still has to reach the server.
        if (s.detail.holdsPlaces) placeHold.release(CoroutineScope(SupervisorJob() + Dispatchers.IO))
        if (s.heldSeatIds.isEmpty()) return
        // The view model's own scope is already cancelled; the release still has to reach the server.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { repository.release(s.detail.id, s.holderKey, null) }
        }
    }
}

// endregion

// region Ticket screen

/** One session: tickets and seats, who's attending, the waitlist, then checkout. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionBookingScreen(sessionId: String, navController: NavController) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val phase by container.session.phase.collectAsState()
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { SessionBookingViewModel(container.sessionBooking, container.spotHolderKeys) }
    val status by vm.status.collectAsState()
    val state by vm.state.collectAsState()
    val hold by vm.placeHold.state.collectAsState()
    var checkingOut by remember { mutableStateOf(false) }
    val formatters = rememberDateFormatters(chrome?.timezone)
    val signedIn = phase is AppPhase.SignedIn

    LaunchedEffect(sessionId) { vm.load(sessionId) }
    QuoteGuestNames(vm)

    ScreenScaffold(
        // Not "Tickets": until it loads, this may well be a class.
        title = state?.detail?.title ?: stringResource(R.string.session_booking_book),
        onBack = { navController.popBackStack() },
    ) { padding ->
        LoadStateContent(
            status,
            onRetry = { vm.load(sessionId) },
            skeleton = { SessionBookingSkeleton() },
            modifier = Modifier.padding(padding),
        ) {
            val s = state ?: return@LoadStateContent
            val detail = s.detail
            // Booked behind the checkout: the sheet leaves over the settled view, not over Continue.
            val landed = s.booked || s.waitlisted
            var summaryOpen by remember { mutableStateOf(false) }
            BookingSummaryTray(
                s,
                formatters,
                open = summaryOpen && !landed,
                onOpenChange = { summaryOpen = it },
                enabled = !landed,
                fillBody = true,
                // While Continue holds the places, the progress line runs.
                busy = hold.holding,
                bar = {
                    if (!landed) {
                        BookingContinueBar(
                            s, vm, hold, sessionId, signedIn,
                            Modifier.background(brand.surfacePrimaryBackground),
                            summaryOpen = summaryOpen,
                            onSummary = { summaryOpen = !summaryOpen },
                        ) { summaryOpen = false; checkingOut = true }
                    }
                },
            ) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xl),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Poster(detail.posterUrl?.let { absoluteAssetUrl(container.origin, it) }, detail.title, 64)
                        Spacer(Modifier.width(Spacing.md))
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(detail.title, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                            Text(detail.whenLine(formatters), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
                            detail.locationName?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                            if (!landed) {
                                AvailabilityLabels.label(detail.availability, detail.waitlistEnabled, detail.hasOwnPlace)?.let { label ->
                                    AvailabilityChip(stringResource(label), AvailabilityLabels.isStrong(detail.availability))
                                }
                                AdmissionAgeFacts(detail.admissionAge)
                            }
                        }
                    }

                    if (landed) {
                        BookingLanded(s, formatters, onDone = { navController.popBackStack() })
                    } else {
                        BookingStatusLines(s, formatters)
                        BookingChoices(s, vm, hold, checkingOut, signedIn)
                        PartyList(s, vm, signedIn)

                        // No description, trailer or lineup, as on the sheet over the session: the session's page is where they are.
                    }
                }
            }
            if (checkingOut) {
                val checkoutSheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                LaunchedEffect(landed) {
                    if (landed) {
                        // Booked, Pay plays its check before the sheet leaves.
                        if (s.booked) delay(BookingLanding.DISC_MS)
                        awaitBookedViewPainted()
                        try {
                            checkoutSheet.hide()
                        } finally {
                            checkingOut = false
                        }
                    }
                }
                SessionCheckoutSheet(
                    vm,
                    formatters,
                    checkoutSheet,
                    landing = landed,
                    onDone = {},
                    onDismiss = {
                        checkingOut = false
                        if (!landed) vm.load(sessionId)
                    },
                )
            }
        }
    }
}

/** How long to wait before asking again for a "Buy a pass" quote that failed, one entry per retry: the web's `QUOTE_RETRY_DELAYS_MS` (SessionSheetModel.ts). */
private val PASS_QUOTE_RETRY_DELAYS_MS = listOf(1_000L, 3_000L, 8_000L)

/** The booked view has been composed: two frames, since the first comes before it is drawn. */
private suspend fun awaitBookedViewPainted() {
    withFrameNanos { }
    withFrameNanos { }
}

/** A view-model store the "Your booking" sheet owns, so closing the sheet clears its booking. */
private class SheetViewModelOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

/** "Friday, November 6 · 5:30 PM – 6:15 PM · Wheels Room": the day, start to end, and the room. */
internal fun bookingSubheading(detail: BookableSession, formatters: DateFormatters): String =
    listOfNotNull(detail.whenLine(formatters), detail.locationName?.takeIf { it.isNotBlank() })
        .joinToString(" · ")

/**
 * What a booking step books, on one line under its heading: "Wheels · Saturday, November 7 ·
 * 9:30–10:15 AM · Wheels Room" — the web's `BookingWhat`. Each step names itself ("Your booking",
 * "Checkout"), so two stacked sheets never both read "Wheels".
 */
internal fun bookingWhat(detail: BookableSession, formatters: DateFormatters): String =
    listOfNotNull(detail.title.takeIf { it.isNotBlank() }, bookingSubheading(detail, formatters).takeIf { it.isNotEmpty() })
        .joinToString(" · ")

/**
 * "Your booking"'s card of what it books, with — under it, with [tags] — the session's "Few left"
 * and its door age ("20+"), as iPhone's "Your booking" has.
 */
@Composable
private fun BookingSummaryCardBlock(
    detail: BookableSession,
    formatters: DateFormatters,
    tags: Boolean,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BookingSummaryCard(detail, formatters, onBack)
        if (tags) {
            val availability = AvailabilityLabels.label(detail.availability, detail.waitlistEnabled, detail.hasOwnPlace)
            AdmissionAgeFacts(
                detail.admissionAge,
                leading = availability?.let { label ->
                    { AvailabilityChip(stringResource(label), AvailabilityLabels.isStrong(detail.availability)) }
                },
            )
        }
    }
}

/**
 * "Full Body TREMBLE · Sat, Dec 19 · 9:30 AM": what is being booked, the day the short way and the
 * start, on one line — the web's `bookingOneLine`. The checkout's subheading, and the booking
 * sheet's under its heading once its summary card has scrolled away. On [zone]'s clock.
 */
internal fun bookingOneLine(
    title: String,
    startAt: Instant?,
    zone: ZoneId,
    locale: Locale = Locale.getDefault(),
    bestPattern: (Locale, String) -> String = android.text.format.DateFormat::getBestDateTimePattern,
): String = keepTimeTogether(
    listOfNotNull(
        title.trim().takeIf { it.isNotEmpty() },
        startAt?.let { formatShortDateTime(it, zone, locale, bestPattern) },
    ).joinToString(" · "),
)

/**
 * A step's heading and the line of what it books — led, with [poster], by the session's image
 * (the activity's poster or cover) as iPhone's "Your booking" is.
 */
@Composable
private fun BookingStepHeading(
    heading: String,
    detail: BookableSession?,
    formatters: DateFormatters,
    modifier: Modifier = Modifier,
    poster: Boolean = false,
    /** In place of the whole "what": the checkout names only the class, its card says when and where. */
    line: String? = null,
    /** Under the line, the session's "Few left" and its door age ("20+"), as iPhone's "Your booking" has. */
    tags: Boolean = false,
    /** The card as the way back to the session beneath: a trailing chevron, and a tap closes the step. */
    onBack: (() -> Unit)? = null,
    /**
     * False: the card scrolls with the sheet's body ([BookingSummaryCardBlock]), and only the
     * heading stands here — with [oneLine] under it once [oneLineShown] (the card scrolled away).
     */
    card: Boolean = true,
    oneLine: String? = null,
    oneLineShown: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    val origin = Deps.current.origin
    if (poster && line == null) {
        // "Your booking" leads with what it books, as one card — who runs it, when start to end,
        // where — so the stacked sheets never read the class twice. Until the session loads, the
        // card's own shape holds its place, so it lands without moving anything. The card has room
        // above and below it, a filled card standing apart from the heading and the choices.
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            // Once the card has scrolled away, the bar keeps a line of it under the heading:
            // "Full Body · Sat, Dec 19 · 9:30 AM".
            Column {
                Text(heading, Modifier.semantics { heading() }, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                AnimatedVisibility(visible = oneLineShown && oneLine != null, enter = sessionsEnter(), exit = sessionsExit()) {
                    Text(
                        oneLine.orEmpty(),
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!card) return@Column
            if (detail == null) {
                SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkeletonView(Modifier.size(52.dp), brand.radii.roundShape)
                        Spacer(Modifier.width(Spacing.md))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SkeletonText(18, SessionsType.rowTitleStrong)
                            SkeletonText(26, SessionsType.rowSubtitle)
                            SkeletonText(20, SessionsType.rowSubtitle)
                        }
                    }
                }
                return@Column
            }
            BookingSummaryCardBlock(detail, formatters, tags, onBack)
        }
        return
    }
    Row(modifier, verticalAlignment = Alignment.Top) {
        val posterUrl = detail?.posterUrl.takeIf { poster }
        if (posterUrl != null && detail != null) {
            Poster(absoluteAssetUrl(origin, posterUrl), detail.title, 64)
            Spacer(Modifier.width(Spacing.md))
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(heading, Modifier.semantics { heading() }, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            (line ?: detail?.let { bookingWhat(it, formatters) })?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            if (tags && detail != null) {
                // "Few left" and "20+" in one row, the photo-ID line under them, as iPhone groups them.
                val availability = AvailabilityLabels.label(detail.availability, detail.waitlistEnabled, detail.hasOwnPlace)
                AdmissionAgeFacts(
                    detail.admissionAge,
                    leading = availability?.let { label ->
                        { AvailabilityChip(stringResource(label), AvailabilityLabels.isStrong(detail.availability)) }
                    },
                )
            }
        }
    }
}

/**
 * Names an unnamed guest "Guest 2" in the price preview, in the screen's language: the order is
 * priced as the party grows, before everyone is named.
 */
@Composable
private fun QuoteGuestNames(vm: SessionBookingViewModel) {
    val format = stringResource(R.string.session_booking_party_guest)
    SideEffect { vm.quoteGuestName = { number -> String.format(format, number) } }
}

/**
 * "Your booking", stacked over the session as the web's booking sheet is: led by the class and one
 * line of what is being booked (the session's own details stay on the screen beneath), then who is
 * coming and where they sit, ticket types and the seat map — and, when there is nothing to choose,
 * how to pay. With choices to make, Continue stacks the checkout sheet over this one.
 *
 * The sheet owns its booking: closing it lets go of any seats and places it held. [onDismiss] says
 * whether the viewer now holds a place (booked, or on the waitlist), so the session can reload.
 *
 * Paying, Pay plays its check, then the booking is confirmed here — "You’re in!", what paid, the
 * code and what happens next — with Done, as on iPhone; the session under the sheets rereads
 * meanwhile ([onBooked]), so Done goes back to it booked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YourBookingSheet(
    sessionId: String,
    /** The viewer now holds a place (booked, or on the waitlist): the session under the sheets rereads. */
    onBooked: () -> Unit = {},
    onDismiss: (booked: Boolean) -> Unit,
) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val phase by container.session.phase.collectAsState()
    val chrome = LocalBusiness.current.chrome
    val formatters = rememberDateFormatters(chrome?.timezone)
    val owner = remember { SheetViewModelOwner() }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    val vm: SessionBookingViewModel = viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory { initializer { SessionBookingViewModel(container.sessionBooking, container.spotHolderKeys, opensOnKeptAnswer = true) } },
    )
    val status by vm.status.collectAsState()
    val state by vm.state.collectAsState()
    val hold by vm.placeHold.state.collectAsState()
    var checkingOut by remember { mutableStateOf(false) }
    val signedIn = phase is AppPhase.SignedIn
    LaunchedEffect(sessionId) { vm.load(sessionId) }
    QuoteGuestNames(vm)

    val current = state
    val done = current != null && (current.booked || current.waitlisted)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val checkoutSheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    // TalkBack hears the title the confirmation shows.
    val bookedLine = stringResource(
        if (current?.detail?.saysTickets == true) R.string.session_booking_going else R.string.booking_confirmation_title,
    )
    // Booked, once Pay has played its check: the confirmation is this sheet's. Worked out here rather
    // than set from an effect, so no frame draws anything else first.
    var saysBookedHere by remember { mutableStateOf(false) }
    val booked = current?.booked == true
    val landing = booked && !saysBookedHere
    suspend fun leave() {
        try {
            coroutineScope {
                launch { sheet.hide() }
                if (checkingOut) launch { checkoutSheet.hide() }
            }
        } finally {
            onDismiss(true)
        }
    }
    val widgetContext = LocalContext.current.applicationContext
    val widgetBrand = LocalBrandTheme.current
    val events = website.sessions.buyer.app.LocalBuyerEvents.current
    // The host hears of a place as it lands, booked or on the waitlist (Sessions Kit's onBooked).
    LaunchedEffect(done) {
        val landed = current?.takeIf { done } ?: return@LaunchedEffect
        events.booked(landed.detail.id.raw, null, landed.detail.title, landed.detail.startAt, isWaitlisted = landed.waitlisted && !landed.booked)
    }
    LaunchedEffect(booked) {
        if (!booked) return@LaunchedEffect
        // On the next-booking widget the moment it lands, with the party's spots.
        current?.let { s ->
            BookingSurfaces.booked(
                widgetContext,
                NextBooking(
                    sessionId = s.detail.id.raw,
                    title = s.detail.title,
                    businessName = s.detail.businessName,
                    placeName = s.detail.locationName,
                    startAt = s.detail.startAt.epochSecond,
                    endAt = s.detail.endAt?.epochSecond,
                    spots = s.bookedSeatLabels.sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it })),
                    places = maxOf(1, s.bookedAdmissions),
                    confirmationCode = s.confirmation?.confirmationCode,
                    accent = widgetBrand.accent.toArgb(),
                    onAccent = widgetBrand.accentOn.toArgb(),
                ),
            )
        }
        onBooked()
        // Pay plays its check (BookingSuccessDisc) before the confirmation takes the sheet.
        delay(BookingLanding.DISC_MS)
        saysBookedHere = true
        view.announceForAccessibility(bookedLine)
    }
    // A waitlist join says what it means here, with Done; the session lays out beneath meanwhile.
    LaunchedEffect(current?.waitlisted == true) {
        if (current?.waitlisted == true) onBooked()
    }
    // Nothing to choose, or nothing to pay: Pay sits on this sheet. With nothing to choose, its places
    // are held as it opens, as Continue would.
    val inline = current != null && !current.hasCheckoutStep
    // Drawn from the kept answer, the places wait for the fresh read before they're held.
    val opensInline = inline && current?.fromKeptAnswer == false
    // A free session's tickets and seats are still to be picked here: the seats hold as they're
    // picked, and the booking holds its places as it's made.
    val holdsInline = opensInline && current?.hasChoices == false
    LaunchedEffect(opensInline) {
        if (opensInline) vm.setAsGuestBuyer(!signedIn)
    }
    LaunchedEffect(holdsInline) {
        if (holdsInline) vm.continueToCheckout {}
    }

    SessionsModalBottomSheet(
        onDismissRequest = { if (current?.submitting != true) onDismiss(done) },
        sheetState = sheet,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
        // Checkout stacked over it: one handle, Checkout's.
        showsDragHandle = !checkingOut,
    ) {
        val standsFullHeight = current?.detail?.sections?.isNotEmpty() ?: true
        // A tap anywhere on the sheet but a name or email field puts the keyboard away and lets go
        // of the field (and its accent border), as on iPhone — watched before the rows and the
        // scroll take the touch, never taking it from them.
        val fields = remember { TextFieldBounds() }
        CompositionLocalProvider(LocalTextFieldBounds provides fields) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (standsFullHeight) Modifier.fillMaxHeight() else Modifier)
                .clearsFocusOnTapOutside(fields),
        ) {
            // With choices to make, the card scrolls with them (the map gets the room), and once it
            // has gone under the heading the heading keeps a line of it. Loading, or with Pay on
            // this sheet, it stands under the heading.
            val cardScrolls = current != null && current.hasChoices
            val bodyScroll = rememberScrollState()
            var cardHeight by remember { mutableIntStateOf(0) }
            val cardGone by remember(cardScrolls, cardHeight) {
                // Half gone is gone: its title has passed under the heading, and a short sheet
                // may never scroll the whole card away.
                derivedStateOf { cardScrolls && cardHeight > 0 && bodyScroll.value >= cardHeight / 2 }
            }
            val locale = stringsLocale()
            val oneLine = current?.detail?.let { remember(it.title, it.startAt, formatters.zone, locale) { bookingOneLine(it.title, it.startAt, formatters.zone, locale) } }
            val backToSession: () -> Unit = {
                if (current?.submitting != true) {
                    scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss(done) }
                }
            }
            // The step names itself; the class, day, time and room are the card under it.
            BookingStepHeading(
                stringResource(R.string.session_booking_your_booking),
                current?.detail,
                formatters,
                Modifier.padding(horizontal = Spacing.lg).padding(bottom = if (cardScrolls) Spacing.sm else Spacing.lg),
                poster = true,
                tags = !done,
                // The card goes back to the session beneath, as dragging the sheet down does.
                onBack = backToSession,
                card = !cardScrolls,
                oneLine = oneLine,
                oneLineShown = cardGone,
            )
            LoadStateContent(
                status,
                onRetry = { vm.load(sessionId) },
                skeleton = { YourBookingSkeleton() },
                // With a map the sheet stands full height, the bar on its floor: the map arriving and
                // guests coming and going never move Continue.
                modifier = Modifier.weight(1f, fill = standsFullHeight),
            ) {
                val s = state ?: return@LoadStateContent
                // With choices, Pay and what it leads to are the sheet over this one; this one stays
                // as it is under them, so nothing changes behind as they go.
                if (inline) {
                    SessionCheckoutContent(
                        vm,
                        formatters,
                        onDismiss = { onDismiss(done) },
                        onDone = { scope.launch { leave() } },
                        scrollPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.lg),
                        summary = false,
                        landing = landing,
                        // The loaded state fills the sheet's height (LoadStateContent), so Pay
                        // keeps to its floor and the bar grows up from there.
                        fillsHeight = true,
                    ) {
                        BookingStatusLines(s, formatters)
                        // A free session's seat map and ticket steppers, over the Book they lead to.
                        if (s.hasChoices) BookingChoices(s, vm, hold, checkingOut = false, signedIn = signedIn)
                        PartyList(s, vm, signedIn)
                    }
                } else {
                    var summaryOpen by remember { mutableStateOf(false) }
                    BookingSummaryTray(
                        s,
                        formatters,
                        open = summaryOpen,
                        onOpenChange = { summaryOpen = it },
                        enabled = !checkingOut,
                        fillBody = standsFullHeight,
                        // While Continue holds the places, the progress line runs.
                        busy = hold.holding && !checkingOut,
                        modifier = if (standsFullHeight) Modifier.fillMaxHeight() else Modifier,
                        bar = {
                            BookingContinueBar(
                                s, vm, hold, sessionId, signedIn,
                                summaryOpen = summaryOpen,
                                onSummary = { summaryOpen = !summaryOpen },
                            ) { summaryOpen = false; checkingOut = true }
                        },
                    ) {
                        Column(if (standsFullHeight) Modifier.fillMaxHeight() else Modifier) {
                            Column(
                                Modifier
                                    .weight(1f, fill = standsFullHeight)
                                    .verticalScroll(bodyScroll)
                                    .padding(horizontal = Spacing.lg)
                                    .padding(top = Spacing.md, bottom = Spacing.lg),
                                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
                            ) {
                                BookingSummaryCardBlock(
                                    s.detail,
                                    formatters,
                                    tags = !done,
                                    onBack = backToSession,
                                    modifier = Modifier.onSizeChanged { cardHeight = it.height },
                                )
                                BookingStatusLines(s, formatters)
                                BookingChoices(s, vm, hold, checkingOut, signedIn)
                                PartyList(s, vm, signedIn)
                                // What the choices come to rises from the bar's total as a tray,
                                // as on the web and Checkout: never a second summary in the body.
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (checkingOut) {
        // Pay, stacked over "Your booking". Done after booking closes both.
        SessionCheckoutSheet(
            vm,
            formatters,
            checkoutSheet,
            landing = landing,
            onDone = { scope.launch { leave() } },
            onDismiss = {
                checkingOut = false
                val after = vm.state.value
                if (after != null && (after.booked || after.waitlisted)) onDismiss(true) else vm.load(sessionId)
            },
        )
    }
}

/** "Your booking" while it loads: a seat-map-sized block, the party's first row, and the button. */
@Composable
private fun YourBookingSkeleton() {
    val brand = LocalBrandTheme.current
    Column(
        Modifier.fillMaxWidth().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        SkeletonText(10, SessionsType.sectionTitle)
        SkeletonView(Modifier.fillMaxWidth().height(56.dp), brand.radii.nested.mdShape)
        Box(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.common_continue),
                style = SessionsType.rowTitleStrong,
                modifier = Modifier.padding(vertical = Spacing.md).alpha(0f),
            )
            SkeletonView(Modifier.matchParentSize(), brand.radii.buttonShape)
        }
    }
}

/** The viewer's own place, and why the session can't be booked as usual, when it can't. */
@Composable
private fun BookingStatusLines(s: SessionBookingViewModel.State, formatters: DateFormatters) {
    val brand = LocalBrandTheme.current
    val detail = s.detail
    // The viewer's own place: appears (and changes) as the
    // session reloads after a checkout.
    val placeLine = when (detail.myBookingStatus) {
        "waitlisted" -> detail.myWaitlistPosition?.takeIf { detail.showsWaitlistPosition }
            ?.let { stringResource(R.string.session_booking_waitlist_position, it) }
            ?: stringResource(R.string.session_booking_on_waitlist)
        "offered" -> stringResource(R.string.session_booking_offered)
        "confirmed" -> if (!detail.isTicketed) stringResource(R.string.session_booking_booked) else null
        else -> null
    }
    Reveal(placeLine) { line ->
        Text(line, style = SessionsType.rowSubtitle, color = brand.accentText)
    }

    val notice: Notice? = when {
        s.booked || s.waitlisted -> null
        detail.soldOut && s.joinsWaitlist -> Notice.Full
        detail.soldOut && !detail.waitlistEnabled -> Notice.SoldOut
        !detail.registrationOpen -> if (detail.saysTicketsForPlaces) Notice.NotOnSale else Notice.Closed
        else -> null
    }
    Reveal(notice) { kind ->
        when (kind) {
            Notice.Full -> SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(stringResource(R.string.session_booking_full), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    Text(waitlistHint(detail.waitlistAutomatic), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                }
            }
            Notice.SoldOut -> NoticeCard(stringResource(R.string.session_booking_sold_out))
            Notice.NotOnSale -> NoticeCard(stringResource(R.string.session_booking_not_on_sale))
            Notice.Closed -> NoticeCard(stringResource(R.string.session_booking_closed))
        }
    }

    if (s.inWaitingRoom) WaitingRoomCard(s.waitingRoom ?: WaitingRoomPlace.Joining)
    // The turn's deadline over the ticket picker, announced as it appears.
    s.admissionDeadline?.let { deadline ->
        Text(
            stringResource(R.string.waiting_room_admitted, formatters.time(deadline)),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = SessionsType.rowTitleStrong,
            color = brand.surfacePrimaryText,
        )
    }
}

/** The seat map and the ticket steppers, in the order the web sheet shows them. */
@Composable
private fun BookingChoices(
    s: SessionBookingViewModel.State,
    vm: SessionBookingViewModel,
    hold: PlaceHoldModel.State,
    checkingOut: Boolean,
    signedIn: Boolean,
) {
    val detail = s.detail
    val seatPicker = @Composable {
        AnimatedVisibility(
            visible = detail.sections.isNotEmpty() && !detail.soldOut && !s.joinsWaitlist && !s.inWaitingRoom,
            // Laid out over the sheet's padding, outside the reveal's clip, so the map's ground runs
            // to the sheet's edges.
            modifier = Modifier.bleed(Spacing.lg),
            enter = sessionsEnter(),
            exit = sessionsExit(),
        ) {
            // The party list under the map says whose each spot is; chips over it would list the
            // same spots a second time.
            SeatPicker(s, vm, readout = !s.showsPartyList(signedIn), sheetInset = Spacing.lg)
        }
    }
    // Where every seat is a ticket the seats come first and the tickets follow them, as on the web.
    if (s.seatDriven) seatPicker()
    if (detail.ticketTypes.isNotEmpty() && !s.inWaitingRoom) TicketPicker(s, vm)
    // Not under the checkout: a renewal that found fewer left is said there, and
    // this waits for the way back.
    // Not a second "sold out" beside the session's own notice, nor beside Join waitlist.
    Reveal(
        hold.refusedPlacesLeft?.takeUnless { left -> checkingOut || (left == 0 && detail.soldOut) || s.joinsWaitlist },
    ) { left -> PlaceHoldRefusal(s, left) }
    if (!s.seatDriven) seatPicker()
}

/** The order's total and Continue (or Join waitlist), which signs a signed-out viewer in first. */
@Composable
private fun BookingContinueBar(
    s: SessionBookingViewModel.State,
    vm: SessionBookingViewModel,
    hold: PlaceHoldModel.State,
    sessionId: String,
    signedIn: Boolean,
    modifier: Modifier = Modifier,
    /** Whether the order summary stands risen out of this bar ([BookingSummaryTray]). */
    summaryOpen: Boolean,
    onSummary: () -> Unit,
    onCheckout: () -> Unit,
) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val detail = s.detail
    AnimatedVisibility(
        visible = detail.registrationOpen && (!detail.soldOut || detail.waitlistEnabled) && detail.attendeeOptions.isNotEmpty(),
        enter = sessionsEnter(),
        exit = sessionsExit(),
    ) {
        BookingBar(
            modifier,
            // The tray's progress line takes the bar's top edge while Continue holds the places.
            hairline = !summaryOpen && !hold.holding,
        ) {
            // How many places and what they come to — in credits when a pass covers them —
            // opening the order summary.
            run {
                val credit = creditTotal(s)
                // Nothing picked: nothing to itemize, so no tray to raise (and no chevron).
                val opens = s.opensOrderSummary
                // The chevron sits beside the label; the amount stands alone at the bar's edge.
                SummaryToggleRow(
                    label = when {
                        // How many places, "1 place" / "2 places", over what they come to — never the
                        // class's name, which the summary card above says (round 2's rule 7). In the
                        // session's own noun, as the payment bar counts the same hold: "2 tickets" at
                        // a seated show sold without ticket types.
                        detail.ticketTypes.isEmpty() -> heldPlacesLabel(detail, maxOf(1, s.places))
                        // A show's basket names its bands: "2× Adult, 1× Senior".
                        detail.saysTickets -> ticketBandSummary(s) ?: ticketsLabel(0)
                        // "2 spots" on a class.
                        else -> pluralStringResource(R.plurals.place_hold_spots, s.tickets.partySize, s.tickets.partySize)
                    },
                    // What is due, as the summary would total it: Free on a covering pass. Nothing picked isn't "Free".
                    // Places a pass pays for are credits, never a dollar figure.
                    value = credit ?: if (detail.ticketTypes.isEmpty()) barMoney(s, s.barAmount) else Money.format(s.barAmount, businessCurrency()),
                    open = summaryOpen,
                    onToggle = onSummary,
                    enabled = opens,
                    onClickLabel = stringResource(R.string.session_booking_order_summary),
                    // Buying a pass to book with, the pass under the count: it is what the amount buys.
                    detail = s.buyingPass?.name?.takeIf { detail.ticketTypes.isEmpty() },
                )
            }
            // Signed out, Continue signs the viewer in first, reloads
            // the session as them (their own place, attendee
            // options, passes) and then opens the checkout — picks
            // and held seats survive the reload.
            SessionsButton(
                stringResource(bookingActionLabel(inWaitingRoom = s.inWaitingRoom, joinsWaitlist = s.joinsWaitlist)),
                onClick = {
                    if (signedIn) {
                        vm.setAsGuestBuyer(false)
                        vm.continueToCheckout(onCheckout)
                    } else if (s.guestBuyer != null) {
                        // A guest at a business that takes them
                        // checks out with their details instead.
                        vm.setAsGuestBuyer(true)
                        vm.continueToCheckout(onCheckout)
                    } else {
                        container.session.requestSignIn(
                            SignInIntent.Purpose(SignInPurpose.book(detail.title, detail.businessName)),
                        ) {
                            vm.load(sessionId) { fresh ->
                                // Judge the *reloaded* session: signed
                                // in, the viewer may already hold their
                                // place (a self-only session then offers
                                // no attendee, and the bar disappears).
                                val d = fresh.detail
                                if (d.registrationOpen && (!d.soldOut || d.waitlistEnabled) &&
                                    d.attendeeOptions.isNotEmpty() &&
                                    fresh.ticketsReady && fresh.seatReady && fresh.partyComplete && !fresh.holding
                                ) {
                                    vm.setAsGuestBuyer(false)
                                    vm.continueToCheckout(onCheckout)
                                }
                            }
                        }
                    }
                },
                // Every guest needs what the business asks for, and a spot of their own on a map. Drawn
                // from the kept answer, it waits for the fresh read rather than taking a tap it drops.
                enabled = !s.fromKeptAnswer && s.ticketsReady && s.seatReady && s.partyComplete && !s.holding && !s.inWaitingRoom,
                // Places on a capped session are held before checkout opens, and the kept answer
                // waits for the fresh read; say so while either is in flight instead of sitting
                // dead and grey.
                loading = hold.holding || s.fromKeptAnswer,
            )
        }
    }
}

/**
 * Who's coming, a row each: the buyer's own place, then every guest with the details the business
 * asks for — and, on a map, the spot each one sits in, in a column of its own so the numbers line up
 * down the list. A tap on the map fills the first row without a spot; a tap on a row's spot lets it
 * go, so the next tap is that row's. It sits straight under the map it reads from, so it has no
 * heading of its own: "Who's coming" names it for TalkBack. The first row is the You / Guest switch;
 * a guest's row is their spot, their card and ×, the card saying who they are. The web's
 * `BookingPartyList` / `PartyList`.
 */
@Composable
private fun PartyList(s: SessionBookingViewModel.State, vm: SessionBookingViewModel, signedIn: Boolean) {
    if (!s.showsPartyList(signedIn)) return
    /** The guest just taken off, for a few seconds' Undo. */
    var removed by remember { mutableStateOf<RemovedPartyGuest?>(null) }
    /** What their row called them ("Guest 1" when unnamed), so the undo names who went. */
    var removedWho by remember { mutableStateOf("") }
    val brand = LocalBrandTheme.current
    val haptics = LocalHapticFeedback.current
    val seated = s.seatsParty && s.detail.requiresSeat
    // Booking only for someone else, the first place is already a guest's; the guests added after
    // it count on from there.
    val firstIsGuest = s.attendee == Attendee.Guest
    val requirement = s.detail.guestDetails
    val optional = stringResource(R.string.session_booking_party_optional)
    val nameError = stringResource(R.string.session_booking_party_name_error)
    val emailError = stringResource(R.string.session_booking_party_email_error)
    // Short labels, so each field stays one line; what's optional says so in the field.
    val namePlaceholder = optional.takeIf { requirement == GuestDetailsRequirement.None }
    val emailPlaceholder = optional.takeIf { requirement != GuestDetailsRequirement.NameAndEmail }
    val listLabel = stringResource(R.string.session_booking_party_heading)
    val busy = s.holding || s.submitting
    // On a phone a guest's name and email card is too cramped between the face and the spot and ×
    // columns: the row leads with a line like the buyer's, and the card hangs under it, full width.
    val stacksGuestCard = LocalConfiguration.current.screenWidthDp < 600
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(
            Modifier
                .animateContentSize()
                .semantics {
                    contentDescription = listLabel
                    isTraversalGroup = true
                },
        ) {
            val you = stringResource(R.string.session_booking_party_you)
            val guestOne = stringResource(R.string.session_booking_party_guest, 1)
            // The menu's choices are just You or Guest, as on the web and iPhone.
            val guest = stringResource(R.string.session_booking_party_guest_generic)
            PartyRow(
                title = {
                    // The first place is yours unless you switch it to a guest — booking only
                    // for someone else — right on its row.
                    PartyModeSwitch(
                        label = if (firstIsGuest) s.guestName.trim().ifEmpty { guestOne } else you,
                        options = listOf(Attendee.Myself to you, Attendee.Guest to guest)
                            .filter { (option, _) -> option in s.detail.attendeeOptions },
                        selected = s.attendee,
                        enabled = !busy,
                        onSelect = { vm.selectAttendee(it, s.detail.id.raw) },
                        // What this place costs — credits off the pass paying for it, else the
                        // price — quietly under the name, so the row keeps its width for the name
                        // rather than a cost column.
                        detail = rowCost(s, 1),
                    )
                },
                s = s,
                vm = vm,
                row = 0,
                seated = seated,
                // The × column, kept once there are guests so this row's spot sits over theirs.
                reservesAction = s.partyGuests.isNotEmpty(),
                face = if (s.attendee == Attendee.Myself) s.detail.viewerName to s.detail.viewerAvatarUrl else s.guestName.trim() to null,
                fields = if (firstIsGuest) {
                    {
                        val problem = BookingParty.primaryGuestProblem(s.guestName, s.guestEmail, requirement)
                        PartyDetailsCard(
                            name = s.guestName,
                            email = s.guestEmail,
                            onName = vm::setGuestName,
                            onEmail = vm::setGuestEmail,
                            // Email is optional here unless the business asks for it: until one
                            // is typed, the guest's confirmation comes to you.
                            namePlaceholder = null,
                            emailPlaceholder = emailPlaceholder,
                            nameError = nameError.takeIf { problem == GuestProblem.Name },
                            emailError = emailError.takeIf { problem == GuestProblem.Email },
                        )
                    }
                } else {
                    null
                },
            )
            s.partyGuests.forEachIndexed { index, guest ->
                key(guest.key) {
                    HorizontalDivider(color = brand.surfacePrimaryBorder)
                    val who = guest.name.trim().ifEmpty {
                        stringResource(R.string.session_booking_party_guest, index + 1 + if (firstIsGuest) 1 else 0)
                    }
                    val cost = rowCost(s, index + 2)
                    PartyRow(
                        // Stacked: who they are, with what their place costs under it, as the
                        // buyer's row leads.
                        title = if (stacksGuestCard) {
                            { PartyRowTitle(who, cost) }
                        } else {
                            null
                        },
                        face = guest.name.trim().ifEmpty { who } to null,
                        s = s,
                        vm = vm,
                        row = index + 1,
                        seated = seated,
                        // Inline, what the guest's place costs sits under their card — the buyer's
                        // sits under their name — never a column that narrows the card.
                        cost = cost.takeUnless { stacksGuestCard },
                        fieldsSpanTrailing = stacksGuestCard,
                        onRemove = {
                            vm.removePartyGuest(guest.key)?.let {
                                // The same tick as Bring a guest, as the iPhone gives on any change to the party.
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                removed = it
                                removedWho = who
                            }
                        },
                        removeLabel = stringResource(R.string.session_booking_party_remove, who),
                        fields = {
                            val problem = BookingParty.problem(guest, requirement)
                            PartyDetailsCard(
                                name = guest.name,
                                email = guest.email,
                                onName = { vm.setPartyGuestName(guest.key, it) },
                                onEmail = { vm.setPartyGuestEmail(guest.key, it) },
                                namePlaceholder = namePlaceholder,
                                emailPlaceholder = emailPlaceholder,
                                nameError = nameError.takeIf { problem == GuestProblem.Name },
                                emailError = emailError.takeIf { problem == GuestProblem.Email },
                            )
                        },
                    )
                }
            }
            // One list: the party, then "Bring a guest" as its last row — never a second, outlined
            // control squeezed into the rows' columns.
            AnimatedVisibility(
                visible = s.offersPartyGuests(signedIn),
                enter = sessionsEnter(),
                exit = sessionsExit(),
            ) {
                Column {
                    HorizontalDivider(color = brand.surfacePrimaryBorder)
                    AddPartyGuestRow(
                        s,
                        // Held as it was while the booking is made (only Pay spins), not greyed out.
                        enabled = !busy && s.canAddPartyGuest(signedIn),
                        dimmed = !(s.submitting || s.booked) && (busy || !s.canAddPartyGuest(signedIn)),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.addPartyGuest(signedIn)
                        },
                    )
                }
            }
        }
        // Undo, for a few seconds after a guest is taken off: quiet, under the list.
        removed?.let { gone ->
            LaunchedEffect(gone.guest.key) {
                kotlinx.coroutines.delay(6000)
                removed = null
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.session_booking_party_removed, removedWho.ifEmpty { stringResource(R.string.session_booking_party_guest_generic) }),
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.weight(1f),
                )
                // The undo arrow alone, quiet beside the message; "Undo" stays its name for TalkBack.
                IconButton(
                    onClick = {
                        removed = null
                        val before = vm.state.value?.partyGuests?.size
                        vm.restorePartyGuest(gone, signedIn)
                        if (vm.state.value?.partyGuests?.size != before) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = stringResource(R.string.session_booking_party_undo),
                        tint = brand.surfacePrimaryText,
                    )
                }
            }
        }
    }
}

/**
 * "Bring a guest", the party list's last row: a quiet plus in a dashed circle in the faces' column,
 * the words on one line, and what one more place costs under them — never the accent: the booking's
 * one strong action is Continue in the bar. iPhone's `addGuestRow`.
 */
@Composable
private fun AddPartyGuestRow(s: SessionBookingViewModel.State, enabled: Boolean, dimmed: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    // What one more place costs: in credits while the pass or membership paying — held, or bought
    // with this booking — covers a guest too; nothing more on an unlimited membership.
    val cost = when (val next = s.nextPlaceCost) {
        is PlaceCost.Credits -> "+" + pluralStringResource(R.plurals.session_booking_credit_count, next.count, next.count)
        is PlaceCost.Price -> "+" + money(next.cents)
        PlaceCost.Included, null -> null
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (dimmed) 0.45f else 1f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).dashedPill(brand.surfacePrimaryText.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(Spacing.sm))
        Column(Modifier.weight(1f)) {
            // Counts the party: "Bring a guest", then "Bring another guest" ("Add another ticket").
            Text(
                stringResource(
                    when {
                        s.partyGuests.isEmpty() -> R.string.session_booking_party_add
                        // Tickets only where the session sells them (a show): a class adds another guest.
                        s.detail.saysTicketsForPlaces -> R.string.session_booking_party_add_ticket
                        else -> R.string.session_booking_party_add_another
                    },
                ),
                // Regular, so the people's names lead the list.
                style = SessionsType.rowTitle.copy(fontWeight = FontWeight.Normal),
                color = brand.surfacePrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AnimatedVisibility(visible = cost != null, enter = fadeIn(), exit = fadeOut()) {
                // Held through the fade out, so the line doesn't empty as it goes.
                val held = remember { arrayOf<String?>(null) }
                if (cost != null) held[0] = cost
                held[0]?.let { PlaceCostText(it) }
            }
        }
    }
}

/** A row's spot pill: the same size filled or still empty, so nothing moves as spots are picked. */
private val PartySpotWidth = 44.dp
private val PartySpotHeight = 28.dp

/** The width of a row's × column: the remove button, or the room it would take — kept on every row. */
private val PartyActionColumn = 40.dp

/**
 * What the party's [place]th place costs, on its row (1 is the first): "1 credit" off the pass paying
 * for it, else the class's price — so "Bring a guest"'s "+1 credit" adds to something. Nothing on an
 * unlimited membership, or where each ticket type has its own price. iPhone's `rowCost`.
 */
@Composable
private fun rowCost(s: SessionBookingViewModel.State, place: Int): String? =
    when (val cost = s.placeCost(place)) {
        is PlaceCost.Credits -> pluralStringResource(R.plurals.session_booking_credit_count, cost.count, cost.count)
        is PlaceCost.Price -> if (s.detail.ticketTypes.isEmpty()) money(cost.cents) else null
        PlaceCost.Included, null -> null
    }

/**
 * What a place costs, quietly under a party row's name or card: "1 credit" or "$28.00" on a
 * person's row, "+1 credit" or "+$28.00" under "Bring a guest" — one face throughout. iPhone's
 * `PlaceCostText`.
 */
@Composable
private fun PlaceCostText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = SessionsType.rowSubtitle.copy(fontFeatureSettings = "tnum"),
        color = LocalBrandTheme.current.surfacePrimaryTextSubdued,
        maxLines = 1,
    )
}

/** A row's first line, and a guest card's: what the spot and × centre on. */
private val PartyLineHeight = 48.dp

/**
 * One person's row, in the web `PartyList`'s columns: their face, who they are, their spot on the
 * map (or an empty dashed pill) on the trailing edge, and × for a guest — the action column kept on
 * every row, so the spots line up down the list. With a [title], the [fields] hang under it, in
 * the name column. Without one, the [fields] are the name column, the spot and × on their first line.
 */
@Composable
private fun PartyRow(
    title: (@Composable () -> Unit)?,
    s: SessionBookingViewModel.State,
    vm: SessionBookingViewModel,
    row: Int,
    seated: Boolean,
    onRemove: (() -> Unit)? = null,
    removeLabel: String? = null,
    fields: (@Composable () -> Unit)? = null,
    /** Who this place is for, as a face: the viewer's photo on their own place, a guest's initials. */
    face: Pair<String?, String?>? = null,
    /** What the place costs ("1 credit", "$28.00"), quietly under a guest's card. */
    cost: String? = null,
    /** Keep the × column empty on a row without one, so its spot sits over the guests'. */
    reservesAction: Boolean = true,
    /** With a [title], the [fields] under it reach the row's trailing edge, past the spot and ×. */
    fieldsSpanTrailing: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    val origin = Deps.current.origin
    val gap = Spacing.sm
    Column(Modifier.fillMaxWidth().padding(vertical = if (title == null) gap else 0.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            face?.let { (name, url) ->
                Box(Modifier.height(PartyLineHeight).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                    Avatar(imageUrl = url?.let { absoluteAssetUrl(origin, it) }, initials = initials(name), diameter = 32.dp)
                }
                Spacer(Modifier.width(gap))
            }
            Box(
                Modifier.weight(1f).then(if (title != null) Modifier.heightIn(min = PartyLineHeight) else Modifier),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (title != null) {
                    title()
                } else {
                    Column {
                        fields?.invoke()
                        cost?.let { PlaceCostText(it, Modifier.padding(top = Spacing.xs)) }
                    }
                }
            }
            if (seated) {
                Spacer(Modifier.width(gap))
                PartySpot(s, vm, row)
            }
            // The × column: kept on the buyer's row only once guests have one, so the spots line up
            // down the list. The empty one opens and closes in step with the guest's row coming and
            // going, so the buyer's spot slides over rather than jumping.
            if (onRemove != null) {
                Spacer(Modifier.width(gap))
                Box(Modifier.width(PartyActionColumn).height(PartyLineHeight), contentAlignment = Alignment.Center) {
                    IconButton(onClick = onRemove, enabled = !s.holding && !s.submitting, modifier = Modifier.size(PartyActionColumn)) {
                        Icon(Icons.Filled.Close, contentDescription = removeLabel, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                val reduceMotion = rememberReduceMotion()
                val reserved by animateDpAsState(
                    if (reservesAction) gap + PartyActionColumn else 0.dp,
                    if (reduceMotion) snap() else tween(SessionsMotion.SWAP_MS, easing = FastOutSlowInEasing),
                    label = "party-action-column",
                )
                Spacer(Modifier.width(reserved))
            }
        }
        if (title != null && fields != null) {
            // Under the switch, in the title's column.
            Box(
                Modifier.fillMaxWidth().padding(
                    start = if (face != null) 32.dp + gap else 0.dp,
                    end = if (fieldsSpanTrailing) 0.dp else (if (seated) PartySpotWidth + gap else 0.dp) + (if (onRemove != null || reservesAction) gap + PartyActionColumn else 0.dp),
                    bottom = gap,
                ),
            ) { fields() }
        }
    }
}

/**
 * A stacked guest row's leading line: who they are ("Guest 1", or the name typed), and what their
 * place costs as a quiet line under it — the buyer's row's shape.
 */
@Composable
private fun PartyRowTitle(title: String, cost: String?) {
    val brand = LocalBrandTheme.current
    Column(Modifier.semantics(mergeDescendants = true) {}.padding(vertical = 4.dp)) {
        Text(
            title,
            style = SessionsType.rowTitleStrong,
            color = brand.surfacePrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AnimatedVisibility(visible = cost != null, enter = fadeIn(), exit = fadeOut()) {
            val held = remember { arrayOf<String?>(null) }
            if (cost != null) held[0] = cost
            held[0]?.let { PlaceCostText(it) }
        }
    }
}

/**
 * A row's place on the map: the number in a filled pill, which a tap lets go of so the next tap on
 * the map is this row's; or, still to pick, an empty dashed pill the same size with no text.
 */
@Composable
private fun PartySpot(s: SessionBookingViewModel.State, vm: SessionBookingViewModel, row: Int) {
    val brand = LocalBrandTheme.current
    val id = s.partySpots.getOrNull(row)
    val label = id?.let { s.seatFor(it)?.label }
    val cell = Modifier.width(PartySpotWidth).height(PartyLineHeight)
    if (id == null || label == null) {
        val pickSpot = stringResource(R.string.session_booking_party_pick_spot)
        Box(cell, contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .width(PartySpotWidth)
                    .height(PartySpotHeight)
                    .dashedPill(brand.surfacePrimaryText.copy(alpha = 0.35f))
                    .semantics { contentDescription = pickSpot },
            )
        }
    } else {
        val letGo = stringResource(R.string.session_booking_remove_seat, label)
        Box(
            cell
                .clip(brand.radii.roundShape)
                .clickable(enabled = !s.holding, onClickLabel = letGo, role = Role.Button) { vm.releasePartySpot(id) }
                .semantics { contentDescription = letGo },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(PartySpotWidth)
                    .height(PartySpotHeight)
                    .clip(brand.radii.roundShape)
                    .background(brand.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    color = brand.accentOn,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

/**
 * The first row's title: "You ▾", which switches the place to a guest's — booking only for
 * someone else — and back. Plain text when the session offers only one of them.
 */
@Composable
private fun PartyModeSwitch(
    label: String,
    options: List<Pair<Attendee, String>>,
    selected: Attendee,
    enabled: Boolean,
    onSelect: (Attendee) -> Unit,
    /** What the place costs, quietly under the name, inside the switch's press. */
    detail: String? = null,
) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val interactive = options.size > 1
    Box {
        Column(
            Modifier
                .clip(brand.radii.nested.smShape)
                .then(if (interactive) Modifier.clickable(enabled = enabled, role = Role.DropdownList) { open = true } else Modifier)
                .padding(vertical = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    Modifier.weight(1f, fill = false),
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (interactive) {
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                }
            }
            AnimatedVisibility(visible = detail != null, enter = fadeIn(), exit = fadeOut()) {
                val held = remember { arrayOf<String?>(null) }
                if (detail != null) held[0] = detail
                held[0]?.let { PlaceCostText(it) }
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (option, text) ->
                DropdownMenuItem(
                    text = { Text(text, style = SessionsType.rowTitle) },
                    trailingIcon = if (option == selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentText) }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        if (option != selected) onSelect(option)
                    },
                )
            }
        }
    }
}

/** Where the sheet's name and email cards are, in the sheet's root coordinates, for [clearsFocusOnTapOutside]. */
internal class TextFieldBounds {
    private val bounds = mutableMapOf<Any, Rect>()
    fun put(key: Any, rect: Rect) { bounds[key] = rect }
    fun remove(key: Any) { bounds.remove(key) }
    val all: Collection<Rect> get() = bounds.values
}

internal val LocalTextFieldBounds = staticCompositionLocalOf<TextFieldBounds?> { null }

/**
 * Whether a tap from [down] to [up] (root coordinates) lets go of the focused field: a tap, not a
 * drag past [slop], that lands on none of the [fields].
 */
internal fun tapClearsFocus(down: Offset, up: Offset, slop: Float, fields: Collection<Rect>): Boolean =
    (up - down).getDistance() <= slop && fields.none { it.contains(up) }

/**
 * Lets go of the focused field on a tap anywhere outside [fields]. Every event is read in the
 * Initial pass, before any row, button, scroll or the sheet itself sees it, and nothing is consumed
 * — so a tap on a control still does that control's job, and clears focus too. Unlike
 * `waitForUpOrCancellation`, a finger's few pixels of travel that a scroll or a row takes up is not
 * a cancel here: only travel past the touch slop makes it a drag rather than a tap. Positions are
 * compared in the sheet's own root, where the cards are measured.
 */
private fun Modifier.clearsFocusOnTapOutside(fields: TextFieldBounds): Modifier = composed {
    val focusManager = LocalFocusManager.current
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    onGloballyPositioned { coordinates = it }.pointerInput(fields) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var up: Offset? = null
            while (up == null) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (!change.pressed) up = change.position
            }
            val at = coordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
            if (tapClearsFocus(at.localToRoot(down.position), at.localToRoot(up), viewConfiguration.touchSlop, fields.all)) {
                focusManager.clearFocus()
            }
        }
    }
}

/**
 * A person's name and email as one outlined card under their row, labels inline, so the pair takes
 * two short lines rather than four. A field the business doesn't ask for says "Optional" in it. A
 * missing or mistyped field says so once the buyer has left it, never while they type — the web's
 * `PartyGuestFields`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartyDetailsCard(
    name: String,
    email: String,
    onName: (String) -> Unit,
    onEmail: (String) -> Unit,
    namePlaceholder: String?,
    emailPlaceholder: String?,
    nameError: String?,
    emailError: String?,
) {
    val brand = LocalBrandTheme.current
    var nameLeft by remember { mutableStateOf(false) }
    var emailLeft by remember { mutableStateOf(false) }
    val shownNameError = nameError.takeIf { nameLeft }
    val shownEmailError = emailError.takeIf { emailLeft }
    // One outer border and one hairline between the lines, the same at rest whichever line was
    // last typed in; a line being typed in turns the whole border the accent, never a second
    // stroke over one line.
    var nameFocused by remember { mutableStateOf(false) }
    var emailFocused by remember { mutableStateOf(false) }
    // The keyboard put away (Back, or its own hide key) ends the typing: the field lets go of focus,
    // and the accent border with it, as on iPhone. Only on the keyboard going — a field just
    // tapped is focused a moment before its keyboard shows.
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.isImeVisible
    var imeWasVisible by remember { mutableStateOf(imeVisible) }
    LaunchedEffect(imeVisible) {
        if (imeWasVisible && !imeVisible && (nameFocused || emailFocused)) focusManager.clearFocus()
        imeWasVisible = imeVisible
    }
    val border by animateColorAsState(
        when {
            shownNameError != null || shownEmailError != null -> brand.critical
            nameFocused || emailFocused -> brand.accent
            else -> brand.surfacePrimaryBorder
        },
        tween(150),
        label = "party-card-border",
    )
    val shape = brandFieldShape()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val nameLabel = stringResource(R.string.session_booking_party_name)
    val emailLabel = stringResource(R.string.session_booking_party_email)
    // One label column for both lines, as wide as the longer label.
    val labelWidth = with(density) {
        maxOf(measurer.measure(nameLabel, SessionsType.rowSubtitle).size.width, measurer.measure(emailLabel, SessionsType.rowSubtitle).size.width).toDp()
    }
    val fields = LocalTextFieldBounds.current
    val fieldKey = remember { Any() }
    DisposableEffect(fields, fieldKey) { onDispose { fields?.remove(fieldKey) } }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Column(
            Modifier
                .fillMaxWidth()
                // Where the card is, so a tap on it is the card's, not a tap outside.
                .onGloballyPositioned { fields?.put(fieldKey, it.boundsInRoot()) }
                .clip(shape)
                .border(BorderStroke(1.dp, border), shape),
        ) {
            PartyDetailLine(
                label = nameLabel,
                labelWidth = labelWidth,
                value = name,
                onValue = onName,
                placeholder = namePlaceholder,
                errorText = shownNameError,
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                onLeave = { nameLeft = true },
                onFocus = { nameFocused = it },
            )
            HorizontalDivider(color = brand.surfacePrimaryBorder)
            PartyDetailLine(
                label = emailLabel,
                labelWidth = labelWidth,
                value = email,
                onValue = onEmail,
                placeholder = emailPlaceholder,
                errorText = shownEmailError,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                onLeave = { emailLeft = true },
                onFocus = { emailFocused = it },
            )
        }
        InlineError(shownNameError ?: shownEmailError)
    }
}

/** One labelled line of [PartyDetailsCard]: the label, then the field filling the rest. */
@Composable
private fun PartyDetailLine(
    label: String,
    labelWidth: Dp,
    value: String,
    onValue: (String) -> Unit,
    placeholder: String?,
    errorText: String?,
    keyboard: KeyboardOptions,
    onLeave: () -> Unit,
    onFocus: (Boolean) -> Unit = {},
) {
    val brand = LocalBrandTheme.current
    var focused by remember { mutableStateOf(false) }
    val style = SessionsType.rowTitle.copy(color = brand.surfacePrimaryText)
    BasicTextField(
        value,
        onValue,
        Modifier
            .fillMaxWidth()
            .onFocusChanged { state ->
                if (focused && !state.isFocused) onLeave()
                if (focused != state.isFocused) onFocus(state.isFocused)
                focused = state.isFocused
            }
            .semantics {
                contentDescription = label
                if (errorText != null) this.error(errorText)
            },
        textStyle = style,
        singleLine = true,
        keyboardOptions = keyboard,
        cursorBrush = SolidColor(brand.accent),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    label,
                    Modifier.width(labelWidth),
                    style = SessionsType.rowSubtitle,
                    color = if (errorText != null) brand.critical else brand.surfacePrimaryTextSubdued,
                    maxLines = 1,
                )
                Spacer(Modifier.width(Spacing.md))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = style, color = brand.surfacePrimaryTextSubdued.copy(alpha = 0.7f), maxLines = 1)
                    }
                    inner()
                }
            }
        },
    )
}

/** A pill outlined in dashes: a place still waiting for something, like a row's spot. */
private fun Modifier.dashedPill(color: Color): Modifier = drawBehind {
    val stroke = 1.5.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(size.height / 2),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}

/**
 * The ticket screen's own layout while it loads: the poster row (title, date,
 * location), the Tickets card with two ticket rows, and the total + Continue
 * bar pinned below — in the loaded paddings.
 */
@Composable
private fun SessionBookingSkeleton() {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                SkeletonView(Modifier.width(64.dp).height(96.dp), RoundedCornerShape(brand.radii.nested.xs))
                Spacer(Modifier.width(Spacing.md))
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    SkeletonText(18, SessionsType.rowTitleStrong)
                    SkeletonText(24, SessionsType.rowSubtitle)
                    SkeletonText(14, SessionsType.caption)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                // "Tickets" or "Prices": which, it can't say until the session loads.
                SkeletonText(10, SessionsType.sectionTitle)
                SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                    Column {
                        repeat(2) { index ->
                            key(index) {
                                Row(Modifier.padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        SkeletonText(12, SessionsType.rowTitleStrong)
                                        SkeletonText(6, SessionsType.rowSubtitle)
                                    }
                                    // The two steppers and the count between them.
                                    SkeletonView(Modifier.size(48.dp).padding(Spacing.md), brand.radii.roundShape)
                                    SkeletonText(1, SessionsType.rowTitleStrong, Modifier.width(24.dp))
                                    SkeletonView(Modifier.size(48.dp).padding(Spacing.md), brand.radii.roundShape)
                                }
                            }
                        }
                    }
                }
            }
            SkeletonText(40, SessionsType.rowSubtitle, lines = 2)
        }
        Column(
            Modifier.fillMaxWidth().background(brand.surfacePrimaryBackground).padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonText(8, SessionsType.rowSubtitle, Modifier.weight(1f))
                SkeletonText(6, SessionsType.rowTitleStrong)
            }
            Box(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.common_continue),
                    style = SessionsType.rowTitleStrong,
                    modifier = Modifier.padding(vertical = Spacing.md).alpha(0f),
                )
                SkeletonView(Modifier.matchParentSize(), brand.radii.buttonShape)
            }
        }
    }
}

/**
 * Shows [value]'s content when it's non-null, animating in and out with the
 * shared motion; keeps the last value on screen while the exit plays.
 */
@Composable
private fun <T : Any> Reveal(value: T?, content: @Composable (T) -> Unit) {
    val last = remember { arrayOfNulls<Any>(1) }
    if (value != null) last[0] = value
    AnimatedVisibility(visible = value != null, enter = sessionsEnter(), exit = sessionsExit()) {
        @Suppress("UNCHECKED_CAST")
        (last[0] as T?)?.let { content(it) }
    }
}

/** Why the session can't be booked as usual. */
private enum class Notice { Full, SoldOut, NotOnSale, Closed }

/**
 * The buyer's place in a sellout on-sale's waiting room, where the ticket picker will be once
 * their turn comes — the web's queue screen.
 */
@Composable
private fun WaitingRoomCard(place: WaitingRoomPlace) {
    val brand = LocalBrandTheme.current
    val waiting = place as? WaitingRoomPlace.Waiting
    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(brand.radii.nested.md)).background(brand.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (waiting != null) {
                    Text("%,d".format(waiting.position), style = SessionsType.rowTitleStrong, color = brand.accentText, maxLines = 1)
                } else {
                    CircularProgressIndicator(Modifier.size(20.dp), color = brand.accentText, strokeWidth = 2.dp)
                }
            }
            Spacer(Modifier.width(Spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(if (waiting != null) R.string.waiting_room_heading else R.string.waiting_room_joining),
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                )
                if (waiting != null) {
                    // One line of facts, as the web row has: who is ahead, how long.
                    val ahead = waiting.position - 1
                    val minutes = (waiting.estimatedWaitSeconds + 59) / 60
                    val aheadText =
                        if (ahead <= 0) stringResource(R.string.waiting_room_next) else pluralStringResource(R.plurals.waiting_room_ahead, ahead, "%,d".format(ahead))
                    val waitText =
                        if (minutes <= 1) stringResource(R.string.waiting_room_wait_under_minute) else pluralStringResource(R.plurals.waiting_room_wait_minutes, minutes, minutes)
                    Text(
                        "$aheadText · $waitText",
                        // Next in line is the one moment worth announcing while waiting; not every poll.
                        if (ahead <= 0) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
                Text(stringResource(R.string.waiting_room_body), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
        }
    }
}

@Composable
private fun NoticeCard(text: String) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
        Text(text, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryTextSubdued)
    }
}

/** Quantity steppers per ticket type, capped the way the web caps them. */
@Composable
private fun TicketPicker(s: SessionBookingViewModel.State, vm: SessionBookingViewModel) {
    // Still while Continue holds: the hold answers the count it asked for.
    val holding = vm.placeHold.state.collectAsState().value.holding
    val brand = LocalBrandTheme.current
    val currency = businessCurrency()
    val feeFormat = stringResource(R.string.session_booking_includes_fee)
    val feeEachFormat = stringResource(R.string.session_booking_includes_fee_each)
    val unnamedFee = stringResource(R.string.session_booking_ticket_fee)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        // No heading, as on the web: the map or the summary above says what the steppers are for,
        // and Update booking's read the same.
        SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
            Column(Modifier.animateContentSize()) {
                s.tickets.listed.forEach { type ->
                    val quantity = s.tickets.quantity(type)
                    val ceiling = s.tickets.ceiling(type)
                    // A closed tier kept on the list: in its place, with its price, and nothing to press.
                    val closed = type.closed != null
                    Row(Modifier.padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val note = s.tickets.note(type)
                            // How many are left, and that none are, is the type's
                            // state: a tag on the name, as the web picker shows it.
                            // A per-order cap is a rule and keeps its line below.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // A closed tier reads as greyed out: name and price muted beside its tag.
                                Text(type.name, style = SessionsType.rowTitleStrong, color = if (closed) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText)
                                when (note) {
                                    TicketSelection.Note.SoldOut -> {
                                        Spacer(Modifier.width(Spacing.sm))
                                        TicketNoteTag(stringResource(R.string.session_booking_sold_out), strong = true)
                                    }
                                    TicketSelection.Note.SalesEnded -> {
                                        Spacer(Modifier.width(Spacing.sm))
                                        TicketNoteTag(stringResource(R.string.session_booking_sales_ended), strong = true)
                                    }
                                    is TicketSelection.Note.Left -> {
                                        Spacer(Modifier.width(Spacing.sm))
                                        TicketNoteTag(pluralStringResource(R.plurals.session_booking_left, note.count, note.count), strong = false)
                                    }
                                    else -> Unit
                                }
                            }
                            Text(
                                // On a group rate, what a set costs and each ticket in it: the stepper adds a set.
                                if (type.soldInSets) {
                                    stringResource(R.string.session_booking_group_price, money(type.setPrice), type.step, money(type.unitPrice))
                                } else {
                                    money(type.unitPrice)
                                },
                                style = SessionsType.rowSubtitle,
                                color = if (closed) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
                            )
                            // A per-ticket fee inside the price, on its own subdued line.
                            ticketFeeLine(type, { Money.format(it, currency) }, feeFormat, feeEachFormat, unnamedFee)?.let {
                                Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                            }
                            type.description?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                            if (note is TicketSelection.Note.Max) {
                                Text(
                                    stringResource(R.string.session_booking_max_per_order, note.count),
                                    style = SessionsType.caption,
                                    color = brand.surfacePrimaryTextSubdued,
                                )
                            }
                        }
                        if (!closed) {
                            IconButton(onClick = { vm.decrement(type) }, enabled = quantity > 0 && !holding) {
                                Icon(
                                    Icons.Filled.Remove,
                                    contentDescription = if (type.step > 1) {
                                        stringResource(R.string.session_booking_remove_set, type.step, type.name)
                                    } else {
                                        stringResource(R.string.session_booking_remove_ticket, type.name)
                                    },
                                    tint = if (quantity > 0 && !holding) brand.accent else brand.surfacePrimaryText.copy(alpha = DISABLED_ALPHA),
                                )
                            }
                            Text("$quantity", style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.width(24.dp))
                            // Where every seat is a ticket, a + picks a seat too: none free, no +.
                            val canAdd = quantity < ceiling && s.canAddSeat
                            IconButton(onClick = { vm.increment(type) }, enabled = canAdd && !holding) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = if (type.step > 1) {
                                        stringResource(R.string.session_booking_add_set, type.step, type.name)
                                    } else {
                                        stringResource(R.string.session_booking_add_ticket, type.name)
                                    },
                                    tint = if (canAdd && !holding) brand.accent else brand.surfacePrimaryText.copy(alpha = DISABLED_ALPHA),
                                )
                            }
                        }
                    }
                }
            }
        }
        // A hand-off's quote, until its seats are picked: the types read 0 until then, and this
        // says what the first seats will be.
        ticketQuoteNote(s)?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
    }
}

/**
 * While a hand-off's quote waits for its seats, what they will be: "Your first 3 seats: 2× Adult, 1×
 * Student & senior", as on the web and iPhone. Null once every quoted seat is picked, or without a quote.
 */
@Composable
private fun ticketQuoteNote(s: SessionBookingViewModel.State): String? {
    val quote = s.ticketQuote ?: return null
    if (!s.seatDriven || s.heldSeatIds.size >= quote.size) return null
    val bands = ticketBandSummary(s.copy(tickets = s.tickets.quotedForSeats(quote.size, quote))) ?: return null
    return pluralStringResource(R.plurals.session_booking_seat_quote, quote.size, quote.size, bands)
}

/** A ticket type's "2 left" / "Sold out", in the session detail's availability-tag pill. */
@Composable
private fun TicketNoteTag(label: String, strong: Boolean) {
    val brand = LocalBrandTheme.current
    Text(
        label,
        style = SessionsType.caption.copy(fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold),
        color = brand.accentText,
        modifier = Modifier
            .clip(brand.radii.roundShape)
            .background(brand.accent.copy(alpha = if (strong) 0.2f else 0.1f))
            .padding(horizontal = Spacing.sm, vertical = 2.dp),
    )
}

/** Section list, then the chosen section's seats. */
@Composable
internal fun SeatPicker(
    s: SessionBookingViewModel.State,
    vm: SessionBookingViewModel,
    header: Boolean = true,
    readout: Boolean = true,
    /** The key under the map, in the map's card. */
    legend: Boolean = true,
    /** False keeps the map still: nothing picked or let go on it. Pair it with `readout = false`. */
    enabled: Boolean = true,
    /**
     * How far the fitted map sits in from its ground's sides, as on iPhone, where the booking card's
     * padding does the same. A zoomed map runs out over it to the ground's edges and keeps it as
     * room at either end of its scroll. Unlike `SpotMapCanvas`'s `bleed`, which reaches over
     * padding its caller already has, this makes the inset.
     */
    bleed: Dp = Spacing.md,
    /**
     * How far past the sheet's content the picker is laid out on each side: the sheet's own padding,
     * the web's `--sheet-content-inline-padding`. The caller lays the picker out over it
     * (`Modifier.bleed`, outside anything that clips), so the map's ground runs to the sheet's edges
     * as a band, as on iPhone and the web; everything else is inset back by it, in line with the
     * sheet's content. 0 keeps the picker, ground and all, inside the content.
     */
    sheetInset: Dp = 0.dp,
) {
    val brand = LocalBrandTheme.current
    val detail = s.detail
    val inset = Modifier.padding(horizontal = sheetInset)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (header) Box(inset) {
            SectionHeader(
                if (detail.requiresSeat || s.seatDriven) {
                    // The same heading over the map on every client, "Choose your spot" — "your
                    // spots" once the party is more than one — and "Choose your seat(s)" where the
                    // places are a performance's seats, as web and iPhone word it. Counted by the
                    // places (a seat-driven pick's tickets), so one ticket reads singular.
                    val count = maxOf(1, s.places)
                    pluralStringResource(
                        if (detail.saysTicketsForPlaces) R.plurals.session_booking_choose_your_seat
                        else R.plurals.session_booking_choose_your_spot,
                        count,
                    )
                } else {
                    stringResource(R.string.session_booking_seating)
                },
            )
        }
        val section = s.selectedSection
        if (!detail.opensSectionFirst) {
            SeatsCard(s, vm, null, readout, legend, enabled, bleed, sheetInset)
            if (detail.sections.size > 1) {
                // Under the whole house, each section's availability and price.
                Box(inset) { SectionList(detail.sections, interactive = false, onSelect = {}) }
            }
        } else if (section == null) {
            Box(inset) { SectionList(detail.sections, interactive = true, onSelect = vm::selectSection) }
        } else {
            if (detail.sections.size > 1) {
                Row(inset.clickable { vm.showAllSections() }, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = brand.accentText)
                    Text(stringResource(R.string.session_booking_all_sections), style = SessionsType.rowSubtitle, color = brand.accentText)
                }
            }
            SeatsCard(s, vm, section, readout, legend, enabled, bleed, sheetInset)
        }
    }
}

@Composable
private fun SectionList(sections: List<SeatSection>, interactive: Boolean, onSelect: (Id) -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
        Column {
            sections.forEach { option ->
                val enabled = interactive && option.assigned && option.available > 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = enabled) { onSelect(option.id) }
                        .padding(vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            option.name,
                            style = SessionsType.rowTitleStrong,
                            color = if (option.available > 0 || !option.assigned) brand.surfacePrimaryText else brand.surfacePrimaryTextSubdued,
                        )
                        // General admission, sold out, or a small count of what is left — never "211 of 300 available".
                        val caption = when {
                            !option.assigned -> stringResource(R.string.session_booking_general_admission)
                            option.available <= 0 -> stringResource(R.string.session_booking_sold_out)
                            RemainingCount.isShown(option.available, option.total) ->
                                stringResource(R.string.session_booking_section_available, option.available, option.total)
                            else -> null
                        }
                        caption?.let {
                            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        }
                    }
                    (option.priceLabel ?: option.priceCents?.let { Money.format(it, businessCurrency()) })?.let {
                        Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
                    }
                    if (interactive && option.assigned) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeatsCard(
    s: SessionBookingViewModel.State,
    vm: SessionBookingViewModel,
    section: SeatSection?,
    readout: Boolean = true,
    legend: Boolean = true,
    enabled: Boolean = true,
    bleed: Dp = 0.dp,
    sheetInset: Dp = 0.dp,
) {
    val brand = LocalBrandTheme.current
    // Everything but the map's ground lines up with the sheet's content ([SeatPicker]'s sheetInset).
    val inset = Modifier.padding(horizontal = sheetInset)
    // The map is its own surface: no card around it (a card inside the sheet framed it twice and
    // inset it again), as on iPhone and the web.
    run {
        Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            // A multi-seat pick says what it picked under the map, in its own sheet; a party says
            // whose each spot is in its list.
            // No "Nothing picked" over a map that failed to load.
            // An addition to a booking leads with them too, so Update booking's map reads as a new booking's.
            if (readout && !s.seatsFailed) Box(inset) { PickedSeats(s, vm) }
            if (s.seats.isNotEmpty() && !s.seatsFailed && (s.seatsFromKeptAnswer || !s.loadingSeats)) {
                // One map for the kept room and the live one, so the seats landing is a fade, never
                // a swap: the room as the session page read it is drawn still and quieted while this
                // sheet's own seats come — the same size, so nothing below moves — then the dim lifts.
                val kept = s.seatsFromKeptAnswer
                val reduceMotion = rememberReduceMotion()
                val dim by animateFloatAsState(
                    if (kept) 0.6f else 1f,
                    if (reduceMotion) snap() else tween(220, easing = FastOutSlowInEasing),
                    label = "kept-map",
                )
                val loading = stringResource(website.sessions.core.R.string.design_loading)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = dim }
                        .then(if (kept) Modifier.clearAndSetSemantics { contentDescription = loading } else Modifier),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    // The map's own ground (SpotMapGround) across the sheet, as the web's picker
                    // bleeds its frame through a sheet's padding and iPhone runs it across its card: a
                    // band of the wash with the map's hairline above and below it, not a rounded box.
                    // The fitted map keeps to the content's width inside it, and the key shares one
                    // bar under the room with − and +, so the buttons never sit over a seat, however
                    // far the map is zoomed.
                    Box(Modifier.fillMaxWidth().spotMapGroundBand(brand)) {
                        SeatMap(
                            s,
                            bleed + sheetInset,
                            onTap = { if (enabled && !kept) vm.toggleSeat(it) },
                            footer = if (legend) ({ SeatLegend(s.seats, stage = s.detail.stage) }) else null,
                        )
                    }
                }
            } else if (s.loadingSeats) {
                // The map's footprint while the section's seats load, in the band the map lands in,
                // as on iPhone, so the ground doesn't change shape when the seats come.
                Box(Modifier.fillMaxWidth().spotMapGroundBand(brand).padding(horizontal = bleed + sheetInset, vertical = Spacing.md)) {
                    SkeletonView(Modifier.fillMaxWidth().aspectRatio(1.6f), brand.radii.nested.mdShape)
                }
                Box(inset) { SkeletonText(30, SessionsType.caption) }
            } else if (s.seatsFailed) {
                // Never an empty room with nothing to pick: the seats didn't come, so say so and
                // offer them again, in the map's footprint.
                // Kept in place while Try again runs, its button spinning, so TalkBack's focus stays on
                // what the buyer pressed; a try that fails again is said aloud once more.
                val retryFailed = stringResource(website.sessions.core.R.string.design_load_error_title)
                val view = LocalView.current
                var wasRetrying by remember { mutableStateOf(false) }
                LaunchedEffect(s.retryingSeats) {
                    if (wasRetrying && !s.retryingSeats) view.announceForAccessibility(retryFailed)
                    wasRetrying = s.retryingSeats
                }
                // In the map's band, as the skeleton it replaces and as on iPhone.
                Box(Modifier.fillMaxWidth().spotMapGroundBand(brand).padding(horizontal = bleed + sheetInset, vertical = Spacing.md)) {
                    ErrorState(
                        onRetry = vm::retrySeats,
                        retrying = s.retryingSeats,
                        // Said aloud as it replaces the skeleton, so a screen-reader user hears the seats didn't come.
                        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            // More tickets than seats: checkout seats every ticket, so say what holds the button back.
            // A class has spots, and no tickets to count them by.
            Reveal(s.seatsStillNeeded.takeIf { it > 0 && s.heldSeatIds.isNotEmpty() }) { count ->
                Text(pluralStringResource(if (s.detail.saysTickets) R.plurals.session_booking_seats_to_pick else R.plurals.session_booking_spots_to_pick, count, count), inset, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
            Box(inset) { InlineError(s.seatMessage?.resolve()) }
        }
    }
}

/**
 * Above the map, as the web's: a chip per picked seat in seat order, whose × lets it go, and
 * "Clear" — or "Nothing picked" before the first seat.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickedSeats(s: SessionBookingViewModel.State, vm: SessionBookingViewModel) {
    val brand = LocalBrandTheme.current
    val picked = s.heldSeatsInOrder
    // As tall before the first pick as Clear makes it after, so the map under it never jumps —
    // a quick second tap would land a row off.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            picked.forEach { seat ->
                val letGo = stringResource(R.string.session_booking_remove_seat, seat.label)
                Row(
                    Modifier
                        .align(Alignment.CenterVertically)
                        .clip(brand.radii.roundShape)
                        .background(lerp(brand.surfacePrimaryBackground, brand.accent, 0.16f))
                        .clickable(enabled = !s.holding || s.seatTapping, onClickLabel = letGo) { vm.toggleSeat(seat) }
                        .padding(start = Spacing.sm, end = Spacing.xs, top = 4.dp, bottom = 4.dp)
                        .semantics(mergeDescendants = true) { contentDescription = letGo },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(seat.label, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    Icon(Icons.Filled.Close, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(16.dp))
                }
            }
            // The chips alone: the section's name beside them only repeated the map's.
            if (picked.isEmpty()) {
                Text(
                    stringResource(R.string.session_booking_nothing_picked),
                    Modifier.align(Alignment.CenterVertically),
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
        }
        if (picked.isNotEmpty()) {
            TextButton(onClick = vm::clearSeats, enabled = !s.holding) {
                Text(stringResource(R.string.session_booking_clear_selection), style = SessionsType.rowSubtitle, color = brand.accentText)
            }
        }
    }
}

/** The seat map's colours, mixed from the brand as the web's `SpotMap` mixes them. */
private class SeatColors(brand: website.sessions.core.design.BrandTheme) {
    /** The map's own ink: the text, a quarter of the way to the accent. */
    val ink = lerp(brand.surfacePrimaryText, brand.accent, 0.25f)
    /** The faint ring a not-for-sale disc keeps, so it reads apart from a taken one. */
    val withheldRing = ink.copy(alpha = 0.3f)
    val rowLetter = ink.copy(alpha = SpotMapFit.ROW_LETTER_INK_ALPHA)
    val stageFill = ink.copy(alpha = 0.14f)
    val stageLine = ink.copy(alpha = 0.45f)
    val stageLabel = ink.copy(alpha = 0.62f)
}

/**
 * The section's seats drawn at their coordinates, with the stage or screen: each seat a filled
 * circle with its number, and the row's letter at its leading end, on the map's own ground and
 * hairline (`SpotMapGround`), as the web's picker frames it.
 * Dense sections scroll sideways rather than shrinking seats past a tap target.
 */
@Composable
private fun SeatMap(s: SessionBookingViewModel.State, bleed: Dp, onTap: (Seat) -> Unit, footer: (@Composable () -> Unit)? = null) {
    val brand = LocalBrandTheme.current
    val density = LocalDensity.current
    val colors = remember(brand) { SeatColors(brand) }
    val measurer = rememberTextMeasurer()
    val seats = s.seats
    if (seats.isEmpty()) return
    val stage = s.detail.stage
    val markings = s.detail.markings
    // Seats drawn a little fuller than the layout's spacing radius, as the web's dots nearly
    // touch: the numbers inside get room without the house outgrowing a phone's width.
    val seatRadius = s.seatRadius * 1.15
    // Each seat counts with the box its drawing covers, not its block's cell: a reformer is a
    // third as wide as its cell, and fitting the cells left empty floor past both ends of every
    // row, so the room drew small in a wide card (`SpotMapFit`).
    val fallbackCell = s.seatRadius * 2 / SPOT_ICON_FILL
    fun drawnHalf(seat: Seat) = SpotMapFit.drawnHalfExtent(
        seat.icon, seat.wheelchair, seat.cellWidth ?: fallbackCell, seat.cellDepth ?: fallbackCell, seat.rotation,
    )
    var minX = seats.minOf { it.x - drawnHalf(it).first }
    var maxX = seats.maxOf { it.x + drawnHalf(it).first }
    var minY = seats.minOf { it.y - drawnHalf(it).second }
    var maxY = seats.maxOf { it.y + drawnHalf(it).second }
    // The spots' own middle, which the card centres on.
    val spotsCenter = (minX + maxX) / 2
    stage?.let {
        minX = minOf(minX, it.x - it.width / 2); maxX = maxOf(maxX, it.x + it.width / 2)
        minY = minOf(minY, it.y - it.depth / 2); maxY = maxOf(maxY, it.y + it.depth / 2)
    }
    // A hair of room round the drawings, a share of the narrowest one.
    val pad = seats.minOf { seat -> drawnHalf(seat).let { minOf(it.first, it.second) * 2 } } * 0.15
    minX -= pad; maxX += pad; minY -= pad; maxY += pad
    // The street outside sits past the seats' own padding, so it is taken in after it, with a
    // hair of room past the label's own band so its capitals don't touch the card's edge.
    markings.forEach {
        val edge = seatRadius * 0.3
        minX = minOf(minX, it.x - it.extentX / 2.0 - edge); maxX = maxOf(maxX, it.x + it.extentX / 2.0 + edge)
        minY = minOf(minY, it.y - it.extentY / 2.0 - edge); maxY = maxOf(maxY, it.y + it.extentY / 2.0 + edge)
    }
    // Only a lettered row says its name at its leading end, as on the web: a studio's blocks all
    // number their row "1", which names nothing.
    val rowEnds = remember(seats) {
        seats.groupBy { it.sectionId to it.rowLabel }.values
            .filter { row -> row.size > 1 && row.first().rowLabel.any(Char::isLetter) }
            .map { row -> Triple(row.first().rowLabel, row.minBy { it.x }, row.maxBy { it.x }) }
    }
    val seatMapName = stringResource(if (s.detail.saysTickets) R.string.session_booking_seat_map else R.string.session_booking_spot_map)
    // The street outside and an edge stage are drawn, not laid out, so they are read with the map.
    val roomNames = website.sessions.core.design.SpotMapMarking.spokenNames(markings, stage?.takeIf { it.labelDisplay == "none" }?.label)
    val seatMapLabel = if (roomNames.isEmpty()) seatMapName else "$seatMapName, $roomNames"
    val stageLabel = stage?.let { it.label ?: stringResource(if (it.isScreen) R.string.session_booking_screen else R.string.session_booking_stage) }
    // How far the map is drawn in: 1 is fitted. Another section opens fitted.
    var zoom by remember(s.selectedSectionId) { mutableFloatStateOf(1f) }

    // Fitted inside the ground's inset, which the zoomed map runs out over to the band's ends. The
    // ground itself is the band [SeatsCard] lays across the sheet.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val available = with(density) { (maxWidth - bleed * 2).toPx() }.toDouble()
        // Big enough for the seat's number to read.
        val minimumSeat = with(density) { 16.dp.toPx() }.toDouble()
        val letterStyle = SessionsType.caption.copy(fontWeight = FontWeight.Medium, color = colors.rowLetter)
        val stageLabelStyle = SessionsType.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = colors.stageLabel)
        // A row letter's size at a scale: in step with the spots, but never shouting over them nor
        // too small to read — `SpotMapFit`'s rule, shared with iPhone and the web.
        fun letterPxAt(scale: Double) = SpotMapFit.rowLetterSize(seatRadius * scale / density.density) * density.density
        // The outline a stage with no mark grows round its name, in pixels.
        val stageNamePx = stage?.takeIf { it.labelDisplay != "none" && stageMark(it.icon, it.labelDisplay) == null }
            ?.let { stageLabel }
            ?.let { measurer.measure(it.uppercase(), stageLabelStyle, maxLines = 1).size.width + 2 * with(density) { Spacing.md.toPx() } }
        // The fit takes in the row letters just past their rows and the stage's name, both sized
        // in pixels, at the scale it lands on: passes until that holds still. The rows sit in
        // the middle of the card. A long room goes on its side when that draws it markedly
        // larger, as the web's picker turns it (`spot-map/orientation.ts`). The picker has no
        // height of its own, so the box it decides in is a phone-shaped 4:3 of its width.
        data class Fit(val minX: Double, val maxX: Double, val minY: Double, val maxY: Double, val turned: Boolean, val fit: Double)
        fun fit(guess: Double?): Fit {
            var lo = minX
            var hi = maxX
            if (rowEnds.isNotEmpty()) {
                val room = SpotMapFit.rowLetterRoom(guess?.let { letterPxAt(it) / it } ?: (seatRadius * 0.95))
                rowEnds.forEach { (_, first, _) ->
                    lo = minOf(lo, first.x - drawnHalf(first).first - room)
                }
            }
            if (stage != null && stageNamePx != null && guess != null) {
                val half = stageNamePx / guess / 2
                lo = minOf(lo, stage.x - half); hi = maxOf(hi, stage.x + half)
            }
            val (cLo, cHi) = SpotMapFit.centred(lo, hi, spotsCenter)
            val turned = SpotMapTurn.decideTurn((cHi - cLo).toFloat(), (maxY - minY).toFloat(), available.toFloat(), (available * 0.75).toFloat())
            val across = if (turned) maxY - minY else cHi - cLo
            return Fit(cLo, cHi, minY, maxY, turned, available / max(across, 1.0))
        }
        var settled = fit(null)
        for (pass in 0 until 16) {
            val next = fit(settled.fit)
            val still = abs(next.fit - settled.fit) <= settled.fit * 0.0005
            settled = next
            if (still) break
        }
        val minX = settled.minX
        val maxX = settled.maxX
        val turned = settled.turned
        val extentX = if (turned) maxY - minY else maxX - minX
        val extentY = if (turned) maxX - minX else maxY - minY
        val fitted = max(available / extentX, minimumSeat / (seatRadius * 2))
        val scale = fitted * zoom
        val widthPx = max(available, extentX * scale)
        val heightPx = extentY * scale
        // Every map point is drawn through here, so the seats, the stage, the street and a tap
        // all turn together: (x, y) draws at (y, −x), the authored front on the left.
        fun point(x: Double, y: Double) =
            if (turned) Offset(((y - minY) * scale).toFloat(), ((maxX - x) * scale).toFloat())
            else Offset(((x - minX) * scale).toFloat(), ((y - minY) * scale).toFloat())
        val radius = (seatRadius * scale).toFloat()
        val hitSlop = with(density) { 14.dp.toPx() }
        val pickable = seats.filter { it.state == Seat.State.Available || it.state == Seat.State.Selected }
        val currentPickAt by rememberUpdatedState { tap: Offset ->
            SpotMapTargets.pick(pickable, tap, center = { point(it.x, it.y) }, half = { radius }, reach = { maxOf(radius * 1.25f, hitSlop) })
        }
        val currentOnTap by rememberUpdatedState(onTap)

        SpotMapZoomScroll(
            fittedHeight = with(density) { (extentY * fitted).toFloat().toDp() },
            zoom = zoom,
            onZoomChange = { zoom = it },
            modifier = Modifier.padding(horizontal = bleed),
            bleed = bleed,
            footer = footer?.let { key -> { key() } },
        ) {
            Canvas(
                Modifier
                    .width(with(density) { widthPx.toFloat().toDp() })
                    .height(with(density) { heightPx.toFloat().toDp() })
                    .semantics { contentDescription = seatMapLabel }
                    .pointerInput(Unit) {
                        // The pick reads the map as it is drawn now, not as it was when the
                        // gesture started listening.
                        detectTapGestures { tap -> currentPickAt(tap)?.let(currentOnTap) }
                    },
            ) {
                markings.forEach {
                    val drawn = if (turned) it.copy(rotation = SpotMapTurn.turnRotation(it.rotation, true), onTurnedMap = true) else it
                    drawSpotMapMarking(drawn, point(it.x.toDouble(), it.y.toDouble()), scale.toFloat(), brand, measurer)
                }
                // A box turned a quarter is the same box with its sides swapped.
                val stageWidth = stage?.let { if (turned) it.depth else it.width } ?: 0.0
                val stageDepth = stage?.let { if (turned) it.width else it.depth } ?: 0.0
                stage?.takeIf { it.labelDisplay == "none" }?.let {
                    // The condensed stage: just its edge, with nothing to key in the legend.
                    drawStageEdge(point(it.x, it.y), (stageWidth * scale).toFloat(), (stageDepth * scale).toFloat(), it.rotation.toFloat(), brand)
                }
                stage?.takeUnless { it.labelDisplay == "none" }?.let {
                    val center = point(it.x, it.y)
                    // The mark stands in for the name, which the legend carries in full.
                    val mark = stageMark(it.icon, it.labelDisplay)
                    val text = stageLabel?.takeIf { mark == null }?.let { label ->
                        measurer.measure(label.uppercase(), stageLabelStyle, maxLines = 1)
                    }
                    var w = (stageWidth * scale).toFloat()
                    var h = maxOf((stageDepth * scale).toFloat(), 10f)
                    // The outline holds its name, on the stage itself: a short stage grows round the
                    // word rather than the word running out past its ends (or off across the map).
                    if (text != null) {
                        val along = text.size.width + 2 * Spacing.md.toPx()
                        val across = text.size.height + 2 * Spacing.xs.toPx()
                        if (turned && h > w) {
                            h = maxOf(h, along)
                            w = maxOf(w, across)
                        } else {
                            w = maxOf(w, along)
                            h = maxOf(h, across)
                        }
                    }
                    val topLeft = Offset(center.x - w / 2, center.y - h / 2)
                    drawRoundRect(colors.stageFill, topLeft, Size(w, h), CornerRadius(4.dp.toPx()))
                    drawRoundRect(colors.stageLine, topLeft, Size(w, h), CornerRadius(4.dp.toPx()), style = Stroke(width = 1.dp.toPx()))
                    if (mark != null && stageLabel != null) {
                        drawStageMark(mark, stageLabel, it.labelDisplay, Rect(topLeft, Size(w, h)), scale.toFloat(), brand, measurer)
                    } else if (text != null) {
                        // Turned, the front runs down the left: its name reads bottom to top along it.
                        rotate(degrees = if (turned && h > w) -90f else 0f, pivot = center) {
                            drawText(text, topLeft = center - Offset(text.size.width / 2f, text.size.height / 2f))
                        }
                    }
                }
                rowEnds.forEach { (label, first, _) ->
                    val letterPx = letterPxAt(scale)
                    val text = measurer.measure(label, letterStyle.copy(fontSize = with(density) { letterPx.toFloat().toSp() }))
                    // Just past each end spot's drawn edge along the row (which runs down the map
                    // when it is turned), so the letter reads as its row's name.
                    val letter = letterPx / scale
                    // On the leading side only: once is enough to name the row.
                    val before = SpotMapFit.rowLetterOffset(drawnHalf(first).first, letter)
                    val at = point(first.x - before, first.y)
                    drawText(text, topLeft = at - Offset(text.size.width / 2f, text.size.height / 2f))
                }
                // Each seat in its block's own drawing, coloured as the web map colours it —
                // the same drawing the staff app's map uses. A seat whose block isn't known
                // keeps the picker's own spacing.
                val fallback = (s.seatRadius * 2 / SPOT_ICON_FILL).toFloat()
                seats.forEach { seat ->
                    val spot = SpotMapSpot(
                        id = seat.id.raw,
                        label = seat.label,
                        number = seat.spotLabel,
                        x = seat.x.toFloat(),
                        y = seat.y.toFloat(),
                        rotation = SpotMapTurn.turnRotation(seat.rotation.toFloat(), turned),
                        icon = seat.icon,
                        cellWidth = seat.cellWidth?.toFloat() ?: fallback,
                        cellDepth = seat.cellDepth?.toFloat() ?: fallback,
                        wheelchair = seat.wheelchair,
                        accessible = seat.accessible,
                        companion = seat.kind == "companion",
                        state = when (seat.state) {
                            Seat.State.Available -> SpotMapSpot.State.Available
                            Seat.State.Selected -> SpotMapSpot.State.Selected
                            Seat.State.Owned -> SpotMapSpot.State.Owned
                            Seat.State.Unavailable -> SpotMapSpot.State.Unavailable
                            Seat.State.Withheld -> SpotMapSpot.State.Withheld
                        },
                    )
                    drawMapSpot(spot, point(seat.x, seat.y), scale.toFloat(), brand, measurer, zoom)
                    // Not for sale: a disc keeps its faint ring so it reads apart from a taken seat;
                    // a drawn seat is told apart by its fainter fill alone, as on the web map.
                    if (seat.state == Seat.State.Withheld && seat.icon == null) {
                        drawCircle(colors.withheldRing, radius, point(seat.x, seat.y), style = Stroke(width = 1f * density.density))
                    }
                }
            }
            // A TalkBack target per seat over the drawing — every seat, so the ones that can't be
            // picked are found too and say why, as the web map reads them. They carry no pointer
            // input: a finger's tap still lands on the canvas above. Each is its seat's own box,
            // not padded out over its neighbours (`SpotMapTargetLayer`).
            SpotMapTargetLayer {
                seats.forEach { seat ->
                    val box = SpotMapTargets.box(point(seat.x, seat.y), radius)
                    val label = seatAccessibilityLabel(seat, s.detail.saysTickets)
                    val canPick = seat.state == Seat.State.Available || seat.state == Seat.State.Selected
                    Box(
                        Modifier
                            .offset { IntOffset(box.left, box.top) }
                            .size(with(density) { box.width.toDp() }, with(density) { box.height.toDp() })
                            .clearAndSetSemantics {
                                contentDescription = label
                                if (canPick) {
                                    role = Role.Button
                                    // "…, selected" is in the label itself, as the web says it; the
                                    // selected flag on top would have TalkBack say it twice.
                                    onClick { onTap(seat); true }
                                }
                            },
                    )
                }
            }
        }
    }
}

/**
 * A seat as TalkBack reads it: what it is, and why it can't be picked when it can't — or, picked,
 * that it is ("Spot 4, selected"), as the web map says it.
 */
@Composable
private fun seatAccessibilityLabel(seat: Seat, saysSeats: Boolean): String {
    val base = seatBaseLabel(seat, saysSeats)
    return if (seat.state == Seat.State.Selected) stringResource(R.string.session_booking_place_selected, base) else base
}

@Composable
private fun seatBaseLabel(seat: Seat, saysSeats: Boolean): String = when {
    seat.state == Seat.State.Owned -> stringResource(if (saysSeats) R.string.session_booking_seat_yours else R.string.session_booking_spot_yours, seat.label)
    seat.state == Seat.State.Withheld && seat.free && seat.isPairedCompanion ->
        stringResource(R.string.session_booking_companion_not_for_sale, seat.label)
    seat.state == Seat.State.Withheld -> stringResource(if (saysSeats) R.string.session_booking_seat_withheld else R.string.session_booking_spot_withheld, seat.label)
    seat.state == Seat.State.Unavailable -> stringResource(if (saysSeats) R.string.session_booking_seat_unavailable else R.string.session_booking_spot_unavailable, seat.label)
    seat.pairedSpaceLabel != null -> stringResource(R.string.session_booking_companion_paired, seat.label, seat.pairedSpaceLabel)
    seat.wheelchair -> stringResource(R.string.session_booking_wheelchair_space, seat.label)
    else -> stringResource(if (saysSeats) R.string.session_booking_seat else R.string.session_booking_spot, seat.label)
}

/**
 * What the seat colours mean, drawn with the map's own fills. "Not for sale", "Accessible" and
 * "Wheelchair space" join only when the map has such a place, as on the web.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeatLegend(seats: List<Seat>, stage: SeatMapStage? = null) {
    val showsWithheld = seats.any { it.state == Seat.State.Withheld }
    val brand = LocalBrandTheme.current
    val colors = remember(brand) { SeatColors(brand) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        // A stage drawn as a mark is keyed first, with its name, as on the web.
        val mark = stage?.let { stageMark(it.icon, it.labelDisplay) }
        if (stage != null && mark != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StageIconSwatch(mark, Modifier.size(14.dp))
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    stage.label ?: stringResource(if (stage.isScreen) R.string.session_booking_screen else R.string.session_booking_stage),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
        }
        // Each swatch is the tone the map resolves for that state's seat body — the detail tone a
        // spot icon is drawn in for available and taken, the fill for selected — so the key
        // matches the seats, ringed with that tone walked 40% toward the text: an outline that
        // holds on the map bar's tint in light and dark, so Taken, barely off the surface, still
        // shows as a dot rather than a faint smudge.
        val outline = { fill: Color -> androidx.compose.ui.graphics.lerp(fill, brand.surfacePrimaryText, 0.4f) }
        listOfNotNull(
            spotMapColors(SpotMapSpot.State.Available, brand).second.let { fill ->
                Triple(stringResource(R.string.session_booking_legend_available), fill, outline(fill))
            },
            spotMapColors(SpotMapSpot.State.Selected, brand).first.let { fill ->
                Triple(stringResource(R.string.session_booking_legend_selected), fill, outline(fill))
            },
            spotMapColors(SpotMapSpot.State.Unavailable, brand).second.let { fill ->
                Triple(stringResource(R.string.session_booking_legend_taken), fill, outline(fill))
            },
            if (showsWithheld) Triple(stringResource(R.string.session_booking_legend_withheld), spotMapColors(SpotMapSpot.State.Withheld, brand).first, colors.withheldRing) else null,
        ).forEach { (label, fill, ring) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(14.dp).background(fill, brand.radii.roundShape)
                        .border(BorderStroke(1.dp, ring), brand.radii.roundShape),
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(label, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
        }
        // The access keys, each the place as the map draws it and a size up from the colour keys
        // so its mark reads: a step-free seat with its solid badge, a wheelchair space with the
        // wheelchair inside, a companion seat with its outlined badge.
        listOfNotNull(
            if (seats.any { it.accessible && !it.wheelchair && it.kind != "companion" }) SpotMapAccessKind.Accessible to R.string.session_booking_legend_accessible else null,
            if (seats.any { it.wheelchair }) SpotMapAccessKind.Wheelchair to R.string.session_booking_legend_wheelchair else null,
            if (seats.any { it.kind == "companion" }) SpotMapAccessKind.Companion to R.string.session_booking_legend_companion else null,
        ).forEach { (kind, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpotMapAccessSwatch(kind, Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.xs))
                Text(stringResource(label), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionCheckoutSheet(
    vm: SessionBookingViewModel,
    formatters: DateFormatters,
    sheetState: SheetState,
    landing: Boolean,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val state by vm.state.collectAsState()
    val s = state ?: return
    val scope = rememberCoroutineScope()
    SessionsModalBottomSheet(
        onDismissRequest = { if (!s.submitting) onDismiss() },
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        SessionCheckoutContent(
            vm,
            formatters,
            onDismiss,
            onDone,
            scrollPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
            landing = landing,
            // iPhone's Cancel: back to the picker, the sheet sliding away as a swipe takes it.
            onCancel = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
        )
    }
}

/**
 * What a booking led to, with Done: on the session's own screen, or on a sheet ([sheet]) when the
 * session under it can't show it. On a sheet a confirmed place leads with the web's booked hero —
 * the session's photo full-bleed with its name, when it is and "Booked" — and ends with the row back
 * to the session; the screen already shows its poster above, so it has neither. [horizontalPadding]
 * insets everything but the hero and that row, which run to the sheet's edges.
 */
@Composable
private fun BookingLanded(
    s: SessionBookingViewModel.State,
    formatters: DateFormatters,
    onDone: () -> Unit,
    sheet: Boolean = false,
    horizontalPadding: Dp = 0.dp,
) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val inset = Modifier.padding(horizontal = horizontalPadding)
    val openUrl: (String) -> Unit = { openCustomTab(context, it) }
    // A confirmed place reads as the web's booked row: "You’re in!", what paid, the code, then what
    // happens next — left-aligned, as on the session page. A seated class too, and a performance's
    // ticket order, which keeps its own words ("You’re going", show your tickets at the door), as
    // on iPhone.
    if (s.booked && !s.waitlisted) {
        val detail = s.detail
        // Drawn only once the booking has landed in front of the buyer: it arrives piece by piece
        // (BookingLanding), the hero settling, then the head and each step.
        val reminder = rememberReminderStep()
        CompositionLocalProvider(LocalBookingAssembly provides BookingAssembly(plays = true)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            if (sheet) {
                val origin = Deps.current.origin
                Box(Modifier.bookingAssemblyStep(0, settles = true)) {
                SheetHero(
                    imageUrl = detail.posterUrl?.let { absoluteAssetUrl(origin, it) },
                    title = detail.title,
                    // When it starts, as the web's hero says it: "Tuesday, December 1 · 4:30 PM".
                    subtitle = EventDateLine.forOneOff(detail.activityType, detail.showtimeCount, detail.startAt, detail.endAt, formatters.zone)
                        ?: formatters.longDateTime(detail.startAt, null),
                    badge = stringResource(R.string.schedule_row_booked),
                )
                }
            }
            // Booked only for others: the guests' bookings the checkout made, as the web's booked
            // page has them — the "Added" step with each guest's row and payment card, then their
            // check-in code(s) on the check-in step, the first guest's booking holding the others'.
            val guests = s.confirmation?.guests.orEmpty()
            val guestCodes = guests.firstOrNull()?.let { first ->
                rememberBookingManagement(first.id, onChanged = {}).also { m ->
                    SideEffect {
                        m.holder = first
                        m.guests = guests.drop(1)
                    }
                }
            }
            BookingManagementSheets(guestCodes, merchantName = LocalBusiness.current.chrome?.name ?: detail.title)
            // The booking just made, when it is a ticket order: its tickets, a stub each, on the door step.
            val ticketsBooking = s.confirmation?.ticketsBookingId?.let { id -> rememberBookingManagement(id, onChanged = {}) }
            BookingManagementSheets(ticketsBooking, merchantName = LocalBusiness.current.chrome?.name ?: detail.title)
            Column(inset.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                // The room with only the party's spots lit, their faces on its corner: drawn from the
                // booking itself, so it is there from the moment the booking lands.
                if (s.seats.isNotEmpty() && s.bookedSeatLabels.isNotEmpty()) BookedMapCard(s, guestCodes)
                val guest = s.guestName.trim().takeIf { s.attendee == Attendee.Guest && it.isNotEmpty() }
                val landedContext = LocalContext.current
                val steps = WhatHappensNext.steps(
                    justBooked = true,
                    freeCancellationUntil = detail.freeCancellationUntil,
                    startAt = detail.startAt,
                    place = detail.locationName,
                    // A show is entered on its tickets, whatever it sells; a class is checked in to.
                    ticketed = detail.saysTickets,
                    reminder = reminder.step,
                    testBooking = detail.testBooking,
                )
                // The guests' codes ride the check-in step, as the session page's own code does: a
                // stub with the spot, else the step's QR button and ⋮.
                val codesBooking = guestCodes?.vm?.booking?.collectAsState()?.value
                val stepCarriesCode = steps.any { it is NextStep.CheckIn || it is NextStep.ShowTickets } && codesBooking?.showsDoorCode == true
                // The viewer's own ticket order: its tickets, a stub each, on the door step.
                val ticketsNow = ticketsBooking?.vm?.booking?.collectAsState()?.value
                val ticketsSettled = ticketsBooking?.vm?.settled?.collectAsState()?.value == true
                // Hold a footprint only for an order that will draw stubs: a show's, or one sold at ticket types.
                val stubsExpected = s.detail.saysTickets || s.detail.ticketTypes.isNotEmpty()
                val doorSteps = steps.any { it is NextStep.CheckIn || it is NextStep.ShowTickets }
                val checkInCode: (@Composable () -> Unit)? = guestCodes
                    ?.takeIf { stepCarriesCode && codesBooking?.showsTickets == false && codesBooking.spotLabel != null }
                    ?.let { m -> { Peekable(preview = { CheckInCodePeek(m) }) { CheckInStub(m) } } }
                    ?: ticketsBooking?.takeIf { doorSteps }?.let { m ->
                        when {
                            // Still being read: the stubs' footprint, so the step doesn't grow when they land.
                            // A read that came back empty-handed lets the step go rather than shimmer for good.
                            ticketsNow == null -> if (stubsExpected && !ticketsSettled) { { TicketStubListSkeleton(s.bookedAdmissions) } } else null
                            ticketsNow.showsDoorCode && ticketsNow.showsTicketStubs -> { { TicketStubList(m) } }
                            else -> null
                        }
                    }
                val checkInActions: (@Composable () -> Unit)? = guestCodes?.takeIf { stepCarriesCode }?.let { m -> { CheckInRowButtons(m) } }
                // The rail runs unbroken from the head into what happens next.
                Column {
                // One timeline, as iPhone's and the web's booked sheet: "You're in!" as the filled
                // first step — who and where under it, what paid and the code on its card, Add to
                // calendar under its ⋮ — then what happens next, joined by the rail.
                Box(Modifier.bookingAssemblyStep(1)) {
                TimelineRow(
                    icon = Icons.Outlined.Check,
                    // A performance keeps its own words; a place booked for a guest is theirs.
                    title = if (detail.saysTickets) {
                        stringResource(R.string.session_booking_going)
                    } else {
                        guest?.let { stringResource(R.string.booking_confirmation_title_guest, it) }
                            ?: stringResource(R.string.booking_confirmation_title)
                    },
                    lead = true,
                    // A place booked for someone else says whose guest it is: "Your guest · Spot 6"
                    // — unless the "Added" step under it names them and their spots.
                    detail = if (guests.isNotEmpty()) {
                        null
                    } else {
                        listOfNotNull(
                            guest?.let { stringResource(R.string.booking_your_guest) },
                            bookedPartyLine(s.bookedAdmissions, s.bookedSeatLabels, tickets = detail.saysTicketsForPlaces),
                        ).joinToString(" · ").ifEmpty { null }
                    },
                    past = true,
                    strong = true,
                    last = steps.isEmpty() && guests.isEmpty(),
                    trailing = if (detail.calendarUrl != null || detail.googleCalendarUrl != null) {
                        {
                            var menuOpen by remember { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.common_more_actions), tint = brand.surfacePrimaryTextSubdued)
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = brand.surfacePrimaryBackground) {
                                    AddToCalendarMenuItem(detail.calendarUrl, detail.googleCalendarUrl, onOpen = openUrl) { menuOpen = false }
                                }
                            }
                        }
                    } else {
                        null
                    },
                    // What paid and the code, on one card with its own ⋮, as the session page's —
                    // or, booked only for others, under the guests' rows on the "Added" step.
                    extra = if (guests.isNotEmpty()) {
                        null
                    } else {
                        {
                            BookedPaymentChip(
                                lines = landedChipLines(s.confirmation?.payment, businessCurrency()),
                                code = s.confirmation?.confirmationCode,
                                receiptUrl = s.confirmation?.receiptUrl,
                            )
                        }
                    },
                )
                }
                Box(Modifier.bookingAssemblyStep(2)) {
                    BookedGuestsStep(guests, continues = steps.isNotEmpty(), saysSeats = detail.saysTickets)
                }
                WhatHappensNextTimeline(
                    steps,
                    formatters.zone,
                    onTurnOnReminders = reminder.turnOn,
                    assemblyOrder = if (guests.isEmpty()) 2 else 3,
                    // This sheet's ⋮ only adds to the calendar: no "Cancel from the ⋮ menu", as on iPhone.
                    cancelsFromMenu = false,
                    // Under the filled check the door rings in the accent, as on iPhone and the web.
                    ringsDoor = true,
                    checkInCode = checkInCode,
                    checkInActions = checkInActions,
                    checkInPlace = detail.locationName?.let { name ->
                        CheckInPlace(
                            // The place's name where it has no address, as iPhone and the web
                            // draw it, rather than a blank line beside the pin.
                            address = detail.locationAddress ?: name,
                            name = name,
                            onOpenMaps = {
                                openMaps(context = landedContext, latitude = detail.locationLatitude, longitude = detail.locationLongitude, query = detail.locationAddress ?: name)
                            },
                            latitude = detail.locationLatitude,
                            longitude = detail.locationLongitude,
                            mapboxToken = detail.mapboxToken,
                            onCopyAddress = detail.locationAddress?.let { address ->
                                {
                                    landedContext.getSystemService(android.content.ClipboardManager::class.java)
                                        ?.setPrimaryClip(android.content.ClipData.newPlainText(name, "$name, $address"))
                                }
                            },
                        )
                    },
                )
                }
            }
            // Closes the sheet onto the session it was booked from.
            if (sheet) {
                AboutSessionRow(
                    activityType = detail.activityType,
                    instructorName = detail.instructor?.name,
                    instructorImageUrl = detail.instructor?.imageUrl,
                    startAt = detail.startAt,
                    endAt = detail.endAt,
                    onClick = onDone,
                )
            }
            Column(inset.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                // Booked as a guest: their Sessions account, a tap away.
                GuestAccountOfferCard(
                    s.completedGuest,
                    GuestAccountOfferKind.Booking,
                    detail.businessName,
                    detail.businessIconUrl ?: LocalBusiness.current.chrome?.iconUrl,
                )
                SessionsButton(stringResource(R.string.common_done), onClick = onDone)
            }
        }
        }
        return
    }
    Column(inset, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            // Only a waitlist place reaches here: a confirmed one returned above, on the timeline.
            Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(56.dp))
            Text(stringResource(R.string.session_booking_on_waitlist), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            s.waitlistPosition?.let {
                Text(stringResource(R.string.session_booking_waitlist_position, it), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            }
            Text(
                stringResource(
                    if (s.detail.waitlistAutomatic) R.string.session_booking_joined_automatic else R.string.session_booking_joined_hint,
                ),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
            )
        }
        // On the waitlist as a guest: their Sessions account, to manage that place.
        GuestAccountOfferCard(
            s.completedGuest,
            GuestAccountOfferKind.Waitlist,
            s.detail.businessName,
            s.detail.businessIconUrl ?: LocalBusiness.current.chrome?.iconUrl,
        )
        SessionsButton(stringResource(R.string.common_done), onClick = onDone)
    }
}

/**
 * How to pay: who the place is for, passes, codes, add-ons, the business's form and the total, over a bar
 * holding the place hold's line and Pay. In its own sheet stacked over "Your booking" when there were
 * choices to make, or on that sheet itself, under [lead] and without its own [summary] heading, when
 * there were none. Once booked it says so, with Done — unless [landing], while the sheets wait on the
 * session under them to show it: then nothing here changes, and Pay stays pressed until they have gone.
 */
@Composable
private fun SessionCheckoutContent(
    vm: SessionBookingViewModel,
    formatters: DateFormatters,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
    scrollPadding: PaddingValues,
    summary: Boolean = true,
    landing: Boolean = false,
    /** Its own sheet's Cancel, above the heading as iPhone's at the toolbar's leading edge. */
    onCancel: (() -> Unit)? = null,
    /**
     * It is given the sheet's full height ("Your booking" with Pay on it): the bar keeps to its
     * floor, so growing into the order summary rises from there rather than pushing Pay down.
     */
    fillsHeight: Boolean = false,
    lead: @Composable () -> Unit = {},
) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val chrome = LocalBusiness.current.chrome
    val checkout = rememberStripeCheckout()
    val state by vm.state.collectAsState()
    val hold by vm.placeHold.state.collectAsState()
    val s = state ?: return
    val phase by container.session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    // Which kind's code sheet is up, from its pill in the card's row.
    var codeSheet by remember { mutableStateOf<CheckoutCodeKind?>(null) }
    // The test card Pay uses at a business in test mode (every demo business).
    var testCard by rememberSaveable { mutableStateOf(TestCard.Success) }
    val paymentsUnavailable = stringResource(R.string.session_booking_payments_unavailable)
    LaunchedEffect(Unit) { vm.requote() }
    // A code's own sheet, over the checkout: Apply tries it through the preview.
    codeSheet?.let { kind ->
        CheckoutCodeSheet(
            kind = kind,
            onDismiss = { codeSheet = null },
            onApply = { candidate -> vm.tryCode(kind, candidate) },
            businessName = s.detail.businessName,
            businessIconUrl = s.detail.businessIconUrl?.let { absoluteAssetUrl(container.origin, it) },
        )
    }
    // A backgrounded app's timers don't keep time: re-read the clock on return.
    LifecycleResumeEffect(Unit) {
        vm.placeHold.tick()
        onPauseOrDispose { }
    }
    PlaceHoldAnnouncer(s, hold)

    if ((s.booked || s.waitlisted) && !landing) {
        // The hero runs to the sheet's edges; the rest keeps the sheet's inset.
        val layoutDirection = LocalLayoutDirection.current
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = scrollPadding.calculateBottomPadding()),
        ) {
            BookingLanded(s, formatters, onDone, sheet = true, horizontalPadding = scrollPadding.calculateStartPadding(layoutDirection))
        }
        return
    }

    // The bar's total raises the itemized order out of it as a tray, as iPhone's checkout does; the
    // itemization lives there, never drawn a second time in the body.
    var summaryOpen by remember { mutableStateOf(false) }
    // A refusal is said in the sheet under the order summary: put it away so the buyer reads it.
    LaunchedEffect(s.error) { if (s.error != null) summaryOpen = false }
    // The progress line runs while the places are held or the booking is made — never while
    // Stripe's own sheet stands over it, where the buyer is choosing, not waiting.
    val progress = (s.submitting && !checkout.isPresentingPayment) || hold.holding
    BookingSummaryTray(
        s,
        formatters,
        open = summaryOpen,
        onOpenChange = { summaryOpen = it },
        // Pay keeps it up: what is being paid for stays in view through Stripe's sheet, the charge
        // and the sheet leaving for the booked page, as iPhone's tray stays; its toggle in the bar
        // waits meanwhile. On its own sheet the order summary stands whole right above Pay
        // instead, so there is nothing to raise.
        enabled = !s.joinsWaitlist && !summary,
        fillBody = fillsHeight,
        busy = progress,
        // No size animation of its own: the bar growing into the summary is already eased, frame
        // by frame, and a second one would trail it and clip Pay.
        modifier = Modifier.fillMaxWidth().then(if (fillsHeight) Modifier.fillMaxHeight() else Modifier),
        bar = {
        val ending = hold.ending
        val lost = s.holdLost(hold)
        val lostAction = s.lostHoldAction(hold)
        val countdown = hold.countdown
        // The booking being made, through the sheets' exit: it stays the button that was pressed.
        val paying = s.submitting || landing
        BookingBar(
            verticalSpacing = Spacing.md,
            // No hairline while the order summary stands on the bar (the two are one surface), or
            // while the progress line takes the bar's top edge.
            hairline = !summaryOpen && !progress,
            // Nothing idle runs along its top edge: a hold's countdown is the ring in the summary's
            // quiet line, and the checkout's progress line is the summary tray's own `busy`.
        ) {
            // What it comes to — tax, the add-ons and the Total — pinned over Pay as iPhone's pay bar
            // pins it, with the hold leading its quiet line; that badge crossfades, not removed, once
            // the hold is lost, so the sheet changes height once — as the banner opens above Pay — not
            // twice.
            val showsHold = countdown != null || lost
            // Free tickets on "Your booking": the bar names what was picked. A paid checkout keeps the class's name.
            val namesTicketBands = s.detail.isFree && s.detail.ticketTypes.isNotEmpty() && s.detail.saysTickets
            // On its own sheet the bar is Pay alone: the order summary sits right above it in the
            // body, and the hold's ring rides the subheading.
            if (!summary) Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (s.joinsWaitlist) {
                    Text(stringResource(R.string.session_booking_no_charge), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                    if (showsHold) PlaceHoldBadge(s, countdown, lost, formatters)
                } else {
                    // What is being booked — the class, or the pass bought with it — growing the
                    // bar into the itemized order. The amount is Pay's alone, never said here.
                    SummaryToggleRow(
                        // Free tickets, booked right here with no checkout to stack: their bands, "2× Regular",
                        // as Continue's bar names them.
                        label = if (namesTicketBands) ticketBandSummary(s) ?: checkoutBarTitle(s) else checkoutBarTitle(s),
                        detail = if (namesTicketBands) null else checkoutBarDetail(s),
                        open = summaryOpen,
                        onToggle = { summaryOpen = !summaryOpen },
                        onClickLabel = stringResource(R.string.session_booking_order_summary),
                        // The hold leads that quiet line, "◔ 6 min · 3 spots", never a row of its own.
                        detailLead = if (showsHold) ({ PlaceHoldBadge(s, countdown, lost, formatters) }) else null,
                    )
                }
            }

            // A lost hold opens here, above the button it turned: what happened, then the way on,
            // where the buyer's thumb already is.
            val endingText = ending?.takeIf { it != PlaceHoldEnding.Renewed }?.let { e ->
                listOfNotNull(endingHeading(s, hold, e), endingDetail(e, s.joinsWaitlist)).joinToString(". ")
            }
            AnimatedVisibility(
                visible = lost && ending != null,
                // One beat: the row opens and the banner fades in with it, while Pay turns and the
                // summary line crossfades.
                enter = expandVertically(tween(320)) + fadeIn(tween(320)),
            ) {
                ending?.let { PlaceHoldBanner(endingHeading(s, hold, it), endingDetail(it, s.joinsWaitlist), critical = true) }
            }

            // The door age rule, in its own row directly above Pay: a minimum age only, and not once
            // the hold is lost and Pay has turned into the way back.
            val ageRule = s.ageRuleToConfirm
            AnimatedVisibility(visible = ageRule != null && lostAction == null, enter = sessionsEnter(), exit = sessionsExit()) {
                ageRule?.let {
                    AgeRuleConfirmRow(
                        age = it,
                        tickets = maxOf(1, s.places),
                        checked = s.ageRuleAccepted,
                        invalid = s.ageRuleInvalid,
                        nudge = s.ageRuleNudge,
                        onCheckedChange = vm::setAgeRuleAccepted,
                    )
                }
            }

            InlineError(s.error?.resolve())

            // Pay, and what it turns into when the hold is lost — the same button, so TalkBack's
            // place stays on it. Close and Change your order step back and settle to a secondary
            // button; Join waitlist (a sold-out session that takes one) stays primary.
            val payFocus = remember { FocusRequester() }
            // Only a lost hold pulls focus here: any other ending leaves the buyer where they are.
            LaunchedEffect(lost) {
                if (lost) runCatching { payFocus.requestFocus() }
            }
            // Booked, while the sheets wait to go: Pay becomes the check disc, its burst and a tap.
            val landedHere = landing && s.booked && !s.waitlisted
            Box(contentAlignment = Alignment.Center) {
            // The amount is the button's: "Pay | $16.95", "Book | 1 credit", or just "Book" on a
            // free order or one a gift card pays in full.
            val buttonAmount = if (lostAction == null && !summary) s.payButtonAmount else PayButtonAmount.None
            SessionsButton(
                stringResource(
                    when {
                        lostAction == LostHoldAction.ChangeOrder -> R.string.place_hold_go_back
                        lostAction == LostHoldAction.Close -> R.string.common_close
                        s.joinsWaitlist -> R.string.session_booking_join_waitlist
                        // Free, booked right here: "Get tickets" for a performance's ticket types, else
                        // "Book", as the web's booking sheet says it.
                        s.detail.isFree -> if (s.detail.freeBookingSaysGetTickets) R.string.showtimes_get_tickets else R.string.session_booking_book
                        buttonAmount is PayButtonAmount.Money -> R.string.product_card_checkout_pay
                        s.detail.saysTicketsForPlaces -> R.string.session_booking_buy_tickets
                        else -> R.string.session_booking_book
                    },
                ),
                trailing = payButtonAmountText(buttonAmount),
                onClick = {
                    when (lostAction) {
                        LostHoldAction.ChangeOrder -> {
                            vm.changeOrder()
                            onDismiss()
                        }
                        LostHoldAction.Close -> onDismiss()
                        null -> vm.submit { clientSecret, stripeAccountId, passKey ->
                            // The production's own key — or, buying a pass, the pass's: a direct
                            // charge in the business's Stripe mode.
                            val key = passKey ?: s.detail.stripePublishableKey
                            if (key.isNullOrBlank()) CheckoutOutcome.Failed(paymentsUnavailable)
                            else checkout.awaitPayment(clientSecret, key, chrome?.name ?: s.detail.businessName, stripeAccountId, testCard)
                        }
                    }
                },
                modifier = Modifier
                    .focusRequester(payFocus)
                    // Why the button now says what it does, read after its label.
                    .semantics { endingText?.let { stateDescription = it } },
                variant = if (lostAction == null) ButtonVariant.Primary else ButtonVariant.Secondary,
                enabled = lostAction != null || s.canSubmit,
                // Booked, the check disc stands in its place. Drawn from the kept answer, it spins
                // until the fresh read lands rather than sitting dead and grey.
                loading = (paying && !landedHere) || (lostAction == null && s.fromKeptAnswer),
            )
            if (landedHere) {
                // Hides the button it was, at its size.
                BookingSuccessDisc(Modifier.matchParentSize())
            }
            }
        }
        },
    ) {
        // The web's Payment section: how Pay pays, and in test mode the test card it pays with —
        // for the session, or for a priced pass bought with it.
        val chargesCard = !s.joinsWaitlist &&
            (s.buyingPass?.let { it.effectivePrice > 0 } ?: (s.paysByCard && s.subtotal > 0)) ||
            // A gift card short of the order leaves the rest to the card.
            (s.paysWithGiftCard && (s.giftCardSplit?.remainder ?: 0) > 0)
        val testMode = TestCard.isTestMode(s.buyingPass?.stripePublishableKey ?: s.detail.stripePublishableKey)
        val testTagPlace = checkoutTestTagPlace(testMode, ownSheet = summary, cardCharged = chargesCard)
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(scrollPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            // Its own sheet names itself, then what it books on one line.
            if (summary) {
                // One header row: the close X leading, as iPhone's toolbar X and a Material top
                // bar's navigation action, then the heading. The X goes back to the picker while
                // the order is still being chosen; it stays put while Pay runs.
                Row(
                    // Comfortable room between the heading and what it heads.
                    Modifier.padding(bottom = Spacing.sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    if (onCancel != null) {
                        SessionsCloseButton(
                            onClick = onCancel,
                            enabled = !s.submitting,
                            // Its glyph on the content's leading edge, the 48dp target kept.
                            modifier = Modifier.offset(x = (-12).dp),
                        )
                        Spacer(Modifier.width(Spacing.xs))
                    }
                    val locale = stringsLocale()
                    val oneLine = remember(s.detail.title, s.detail.startAt, formatters.zone, locale) {
                        bookingOneLine(s.detail.title, s.detail.startAt, formatters.zone, locale)
                    }
                    CheckoutHeading(
                        heading = stringResource(R.string.session_booking_checkout_heading),
                        // A business taking test payments says so once, here, straight after the
                        // heading: the whole checkout is a test, not one way to pay.
                        testMode = testTagPlace == CheckoutTestTagPlace.SheetHeading,
                        subheading = oneLine,
                        // The hold's ring and minutes, right after that line in its own size and
                        // colour: with no summary row on the bar, the heading is where the buyer
                        // looks for how long the places are theirs.
                        hold = if (hold.countdown != null || s.holdLost(hold)) ({ PlaceHoldBadge(s, hold.countdown, s.holdLost(hold), formatters, style = SessionsType.rowSubtitle) }) else null,
                        modifier = Modifier.weight(1f).padding(top = 10.dp),
                    )
                }
            }

            val ending = hold.ending
            val lost = s.holdLost(hold)
            // A hold that ended without being lost (renewals spent, or sold out with a waitlist to
            // join instead) says so here; a lost one says so above Pay.
            if (ending != null && ending != PlaceHoldEnding.Renewed && !lost) PlaceHoldEnded(s, hold, ending, changeOrder = null)

            // Lost under the buyer: the form stays where it was — collapsing it would shrink the
            // sheet under their thumb — faded, and closed to touch and TalkBack.
            val formAlpha by animateFloatAsState(if (lost) 0.4f else 1f, label = "lost-hold-form")
            Column(
                Modifier
                    .fillMaxWidth()
                    .alpha(formAlpha)
                    // While the booking is made the form holds still as the buyer saw it — not
                    // greyed, just closed to touch — so only Pay's spinner moves.
                    .then(if (lost) Modifier.inert() else if (s.submitting || s.booked) Modifier.holdStill() else Modifier),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                lead()

                // With the party list showing, its first row is the You / Guest switch; a family
                // member to pick still needs the picker.
                val partySwitch = s.showsPartyList(signedIn) && s.detail.familyMembers.isEmpty()
                if (!partySwitch && (s.detail.attendeeOptions.size > 1 || s.attendee != Attendee.Myself)) {
                    AttendeePicker(
                        s,
                        onSelect = { vm.selectAttendee(it, s.detail.id.raw) },
                        onGuestName = vm::setGuestName,
                        onGuestEmail = vm::setGuestEmail,
                        // Beside the party list, a guest's details sit on its first row.
                        guestFields = !s.showsPartyList(signedIn),
                    )
                }

                val guestBuyer = s.guestBuyer
                if (s.asGuestBuyer && guestBuyer != null) GuestBuyerForm(guestBuyer, onChange = vm::updateGuestBuyer)

                // The discount and gift-card codes ride only a card checkout for the session itself, as
                // the tip and the donation do — last in the card's row, under its form, so they leave
                // with it when a pass or credit is chosen.
                val showsCodes = s.paysByCard && s.subtotal > 0 && !s.joinsWaitlist
                val codes: @Composable () -> Unit = {
                    // A Discount and a Gift card pill, each opening its own sheet; an applied code
                    // shows what it took off, removable.
                    val quote = s.quote
                    CheckoutCodes(
                        discount = s.discountCode.takeIf { it.isNotBlank() }?.let {
                            AppliedCheckoutCode(CheckoutCodeKind.Discount, it, quote?.discountTotal)
                        },
                        giftCard = s.giftCardCode.takeIf { it.isNotBlank() }?.let {
                            AppliedCheckoutCode(CheckoutCodeKind.GiftCard, it, quote?.giftCardTotal)
                        },
                        offersDiscount = s.detail.offersDiscount,
                        offersGiftCard = s.detail.offersGiftCard,
                        currency = businessCurrency(),
                        enabled = !s.submitting,
                        onAdd = { codeSheet = it },
                        onRemove = vm::removeCode,
                    )
                }

                // The web's Payment section: how Pay pays, and in test mode the test card it pays
                // with — for the session, or for a priced pass bought with it.
                // A membership here on hold on this day, as a row that can't be chosen saying so ("On
                // hold until Dec 19"), leading the list where the member would look for it
                // ([shownHeldMemberships]). It brings the list too, beside the card it leaves the buyer with.
                // The session's own business's zone, as the web tells the days; Go may have no business chrome.
                val heldZone = businessZone(s.detail.businessTimezone ?: LocalBusiness.current.chrome?.timezone)
                val membershipFallback = stringResource(R.string.product_card_card_kind_membership)
                val onHoldMemberships = s.shownHeldMemberships
                val heldLines = onHoldMemberships.map { heldMembershipLine(it.hold, heldZone) }
                if (s.creditOptions.isNotEmpty() || s.buyablePasses.isNotEmpty() || s.heldGiftCard != null || onHoldMemberships.isNotEmpty()) {
                    CheckoutPaymentSection(
                        testMode = testMode,
                        headingTag = testTagPlace == CheckoutTestTagPlace.PaymentHeading,
                        testCard = testCard,
                        onTestCardChange = { testCard = it },
                        cardSelected = chargesCard,
                        cardFormInOptions = true,
                    ) {
                        // The web's payment option list: one radio list, the method as a card, its name
                        // over its balance; the chosen row holds its form. What the buyer already holds
                        // leads, in the server's order, then buying a pass, then the card, as on the web
                        // and iPhone.
                        val origin = Deps.current.origin
                        val iconUrl = s.detail.businessIconUrl?.let { absoluteAssetUrl(origin, it) }
                        val onHold = onHoldMemberships.mapIndexed { index, membership ->
                            PayOption(
                                label = membership.name ?: membershipFallback,
                                selected = false,
                                secondary = heldLines[index],
                                passOf = s.detail.businessName,
                                passIconUrl = iconUrl,
                                passMembership = true,
                                disabled = true,
                            ) {}
                        }
                        val held = onHold + s.creditOptions.map { option ->
                            PayOption(
                                label = option.name,
                                selected = s.creditId == option.id && s.buyingPass == null,
                                secondary = creditBalance(option, s.places),
                                passOf = s.detail.businessName,
                                passIconUrl = iconUrl,
                                passMembership = option.kind == BookingCreditOption.Kind.Membership,
                            ) { vm.selectCredit(option.id) }
                        }
                        // A gift card the buyer holds comes after passes and memberships, as the
                        // server orders it. Short of the order, it pays what it can and the card's
                        // form for the rest sits under it, as on a product's checkout.
                        val giftCard = s.heldGiftCard?.let { card ->
                            val split = s.giftCardSplit ?: card.split(s.subtotal)
                            PayOption(
                                label = stringResource(R.string.checkout_gift_card),
                                selected = s.paysWithGiftCard,
                                secondary = heldGiftCardLine(card, split, businessCurrency()),
                                passOf = s.detail.businessName,
                                passIconUrl = iconUrl,
                                passGiftCard = true,
                                details = { if (chargesCard) CardPaymentDetails(testMode, testCard, { testCard = it }) },
                            ) { vm.selectGiftCard() }
                        }
                        // "Buy a pass" wears the chosen pass as its small card, the way the product
                        // checkout draws a pass being bought; picked, it opens on the passes to choose
                        // from and the card the pass is paid with (the web's `BuyPassDetails`).
                        val shownPass = s.buyingPass ?: s.buyablePasses.firstOrNull()
                        val buyPass = shownPass?.let { pass ->
                            PayOption(
                                label = stringResource(R.string.session_booking_buy_pass),
                                selected = s.buyingPass != null,
                                secondary = stringResource(R.string.session_booking_buy_pass_hint),
                                passOf = s.detail.businessName,
                                passIconUrl = iconUrl,
                                passArtUrl = pass.imageUrl?.let { absoluteAssetUrl(origin, it) },
                                details = {
                                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                        BuyPassChoices(s.buyablePasses, selectedId = s.buyingPass?.id, businessName = s.detail.businessName, businessIconUrl = iconUrl, onSelect = vm::selectBuyPass)
                                        if (chargesCard) CardPaymentDetails(testMode, testCard, { testCard = it })
                                    }
                                },
                            ) { vm.chooseBuyPass() }
                        }
                        PayWithList(
                            held + listOfNotNull(giftCard, buyPass) +
                                PayOption(
                                    stringResource(R.string.checkout_payment_card),
                                    s.paysByCard,
                                    cardBrand = if (testMode) testCard.brand else null,
                                    details = {
                                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                            // A gift card code paying it all leaves the card nothing
                                            // to charge: no card form, as a free order has none.
                                            if (!s.giftCardPaysInFull) CardPaymentDetails(testMode, testCard, { testCard = it })
                                            if (showsCodes) codes()
                                        }
                                    },
                                ) { vm.selectCredit(null) },
                        )
                    }
                } else {
                    AnimatedVisibility(visible = chargesCard, enter = sessionsEnter(), exit = sessionsExit()) {
                        CheckoutPaymentSection(
                            testMode = testMode,
                            headingTag = testTagPlace == CheckoutTestTagPlace.PaymentHeading,
                            testCard = testCard,
                            onTestCardChange = { testCard = it },
                            showsCardForm = !s.giftCardPaysInFull,
                            cardExtra = codes.takeIf { showsCodes },
                        )
                    }
                }

                // Add-ons: the tip and the donation, one section, shown while either part is.
                val showsTip = s.detail.acceptsTips && s.paysByCard && s.subtotal > 0 && !s.joinsWaitlist
                AnimatedVisibility(visible = showsTip || s.showsDonation, enter = sessionsEnter(), exit = sessionsExit()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Text(stringResource(R.string.session_booking_add_ons), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                        AnimatedVisibility(visible = showsTip, enter = sessionsEnter(), exit = sessionsExit()) {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                Text(stringResource(R.string.session_booking_tip), style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                                val tips = listOf(0, 15, 18, 20)
                                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                    tips.forEachIndexed { index, percent ->
                                        SegmentedButton(
                                            selected = s.tipPercent == percent,
                                            onClick = { vm.selectTip(percent) },
                                            shape = SegmentedButtonDefaults.itemShape(index, tips.size),
                                        ) {
                                            Text(
                                                if (percent == 0) {
                                                    stringResource(R.string.session_booking_no_tip)
                                                } else {
                                                    stringResource(R.string.session_booking_tip_percent, percent)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        AnimatedVisibility(visible = s.showsDonation, enter = sessionsEnter(), exit = sessionsExit()) {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text(stringResource(R.string.session_booking_donation), style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                                val message = s.detail.donationMessage
                                if (message != null) {
                                    DonationMessageText(message)
                                } else {
                                    Text(
                                        stringResource(R.string.session_booking_donation_cause, s.detail.businessName),
                                        style = SessionsType.rowSubtitle,
                                        color = brand.surfacePrimaryTextSubdued,
                                    )
                                }
                                OutlinedTextField(
                                    s.donationText,
                                    vm::setDonationText,
                                    Modifier.widthIn(max = 200.dp),
                                    shape = brandFieldShape(),
                                    label = { Text(stringResource(R.string.session_booking_donation_amount)) },
                                    placeholder = { Text(Money.format(0, businessCurrency())) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                )
                            }
                        }
                    }
                }

                if (s.form.visibleBlocks.isNotEmpty()) {
                    RegistrationBlocksForm(s.form, s.detail.businessName, onChange = vm::updateForm)
                }

                // On its own sheet, the order summary line by line down to what is due, right
                // above Pay — the sheet is short enough to show it whole, so the bar no longer
                // names the class over Pay. The subheading names the class, so its line here is
                // quiet; what pays for it reads first.
                // A session that filled while paying joins the waitlist instead: the block then says it charges
                // nothing, as iPhone's pay bar does, since the bar here is Pay alone.
                if (summary) OrderSummaryBlock(s, formatters, quietItems = true, showsTotal = true)
            }

        }

    }
}

/** Where a session checkout says the business is taking test payments, if it does. */
internal enum class CheckoutTestTagPlace { SheetHeading, PaymentHeading, None }

/**
 * The checkout's Test tag goes once: on its own sheet, straight after the sheet's heading, whatever
 * pays — the whole checkout is a test, so the rows under it don't repeat it. Inline on "Your
 * booking" (no sheet heading of its own) it stays on the Payment section's heading, while the card
 * is what Pay charges.
 */
internal fun checkoutTestTagPlace(testMode: Boolean, ownSheet: Boolean, cardCharged: Boolean): CheckoutTestTagPlace = when {
    !testMode -> CheckoutTestTagPlace.None
    ownSheet -> CheckoutTestTagPlace.SheetHeading
    cardCharged -> CheckoutTestTagPlace.PaymentHeading
    else -> CheckoutTestTagPlace.None
}

/**
 * The payment sheet's heading ("Payment", the flask Test tag right after it in test mode) over
 * its subheading — the one-line summary of what it books — with a place hold's ring and minutes
 * right after it, in the subheading's own size and colour (round 2's rule 11). Too long for one
 * line together, the hold goes on under the summary, as the web's subheading wraps: neither the
 * class's time nor the hold's is ever cut off.
 */
@Composable
private fun CheckoutHeading(
    heading: String,
    testMode: Boolean,
    subheading: String,
    hold: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(heading, Modifier.semantics { heading() }, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            if (testMode) website.sessions.buyer.ui.checkout.TestModeTag()
        }
        if (subheading.isNotEmpty() && hold != null) {
            SummaryThenHold(
                summary = {
                    Text(
                        subheading,
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                dot = { Text("·", style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.clearAndSetSemantics { }) },
                hold = hold,
            )
        } else if (subheading.isNotEmpty()) {
            Text(subheading, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else if (hold != null) {
            hold()
        }
    }
}

/**
 * "[summary] · [hold]" on one line when the two fit; otherwise the summary alone on the first line
 * and the hold under it at the line's start, without the "·" that would lead it.
 */
@Composable
private fun SummaryThenHold(summary: @Composable () -> Unit, dot: @Composable () -> Unit, hold: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(contents = listOf(summary, dot, hold)) { (summaryM, dotM, holdM), constraints ->
        val gap = Spacing.xs.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val holdP = holdM.first().measure(loose)
        val dotP = dotM.first().measure(loose)
        val natural = summaryM.first().maxIntrinsicWidth(Int.MAX_VALUE)
        val oneLine = natural + gap + dotP.width + gap + holdP.width <= constraints.maxWidth
        if (oneLine) {
            val summaryP = summaryM.first().measure(loose)
            val height = maxOf(summaryP.height, dotP.height, holdP.height)
            layout(summaryP.width + gap + dotP.width + gap + holdP.width, height) {
                summaryP.place(0, (height - summaryP.height) / 2)
                dotP.place(summaryP.width + gap, (height - dotP.height) / 2)
                holdP.place(summaryP.width + gap + dotP.width + gap, (height - holdP.height) / 2)
            }
        } else {
            val summaryP = summaryM.first().measure(loose)
            val rowGap = 2.dp.roundToPx()
            layout(constraints.maxWidth, summaryP.height + rowGap + holdP.height) {
                summaryP.place(0, 0)
                holdP.place(0, summaryP.height + rowGap)
            }
        }
    }
}

/** Faded content's other half: closed to touch, and to TalkBack, which reads none of it. */
/** Closed to touch while the booking is made, but still read by TalkBack as it was. */
private fun Modifier.holdStill(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

private fun Modifier.inert(): Modifier = clearAndSetSemantics { }
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

// region Place holds

/** The way on from a lost hold, which Pay turns into. */
enum class LostHoldAction {
    /** Back to the choices, the order lowered to what is left. */
    ChangeOrder,

    /** Back to the session. */
    Close,
}

/** A count of places in the session's own noun: tickets for a show, people for a class, priced or not. */
@Composable
private fun placesLabel(detail: BookableSession, count: Int): String =
    if (detail.saysTicketsForPlaces) ticketsLabel(count) else pluralStringResource(R.plurals.manage_people, count, count)

/** What a place hold keeps, counted: "2 tickets" on a show, otherwise "2 spots" — a class with prices too. */
@Composable
private fun heldPlacesLabel(detail: BookableSession, count: Int): String =
    if (detail.saysTicketsForPlaces) ticketsLabel(count) else pluralStringResource(R.plurals.place_hold_spots, count, count)

/** "9 minutes" ("9 min" when [short]), or "0:45" in the last minute — never "0:60". */
@Composable
private fun holdTimeLeft(remainingMillis: Long, short: Boolean = false): String =
    if (remainingMillis > PlaceHoldModel.LAST_MINUTE_MS) {
        // Rounded up, so never under 2: "Quedan 2 min", never "Quedan 1 min".
        val minutes = PlaceHoldModel.minutesLeft(remainingMillis)
        pluralStringResource(if (short) R.plurals.place_hold_minutes_short else R.plurals.place_hold_minutes, minutes, minutes)
    } else {
        PlaceHoldModel.secondsLeft(remainingMillis)
    }

@Composable
private fun endingHeading(s: SessionBookingViewModel.State, hold: PlaceHoldModel.State, ending: PlaceHoldEnding): String = when (ending) {
    PlaceHoldEnding.Renewed -> stringResource(R.string.place_hold_renewed, holdTimeLeft(hold.renewedForMillis))
    PlaceHoldEnding.SoldOut -> stringResource(R.string.place_hold_sold_out_while_checking_out)
    PlaceHoldEnding.FewerLeft -> stringResource(R.string.place_hold_only_left, placesLabel(s.detail, hold.refusedPlacesLeft ?: 0))
    PlaceHoldEnding.Spent, PlaceHoldEnding.SeatsSpent -> stringResource(R.string.place_hold_hold_ended)
}

@Composable
private fun endingDetail(ending: PlaceHoldEnding, waitlistOpen: Boolean = false): String? = when (ending) {
    PlaceHoldEnding.Renewed -> null
    PlaceHoldEnding.SoldOut ->
        stringResource(if (waitlistOpen) R.string.place_hold_not_charged_join_waitlist else R.string.place_hold_not_charged)
    PlaceHoldEnding.FewerLeft -> stringResource(R.string.place_hold_not_charged)
    PlaceHoldEnding.Spent, PlaceHoldEnding.SeatsSpent -> stringResource(R.string.place_hold_hold_ended_body)
}

/**
 * The hold, leading the bar's quiet line under the class: a pie that drains across it and the time
 * left, "◔ 6 min · 3 spots", in caution with seconds for the last minute. One line with an icon, never
 * a row of its own, so a hold makes the bar no taller than "3 spots" does. TalkBack reads the fixed
 * time it is held until, with what for, instead of the ticking text. Once the hold is lost it stays,
 * crossfading to an empty ring and "Hold ended".
 */
@Composable
private fun PlaceHoldBadge(
    s: SessionBookingViewModel.State,
    countdown: PlaceHoldModel.Countdown?,
    lost: Boolean,
    formatters: DateFormatters,
    /** The words' size: the bar's quiet line's caption, or the payment sheet's subheading's own. */
    style: TextStyle = SessionsType.caption,
) {
    // The countdown keeps its last value while it fades out over the ended one.
    var last by remember { mutableStateOf(countdown) }
    if (countdown != null) last = countdown
    val shown = when {
        countdown != null -> PlaceHoldLine.Held
        lost -> PlaceHoldLine.Ended
        else -> null
    }
    Crossfade(targetState = shown, animationSpec = tween(320), label = "place-hold-badge") { line ->
        when (line) {
            PlaceHoldLine.Held -> (countdown ?: last)?.let { PlaceHoldHeldBadge(s, it, formatters, style) }
            PlaceHoldLine.Ended -> PlaceHoldEndedBadge(style)
            null -> Unit
        }
    }
}

private enum class PlaceHoldLine { Held, Ended }

@Composable
private fun PlaceHoldHeldBadge(
    s: SessionBookingViewModel.State,
    countdown: PlaceHoldModel.Countdown,
    formatters: DateFormatters,
    style: TextStyle,
) {
    val brand = LocalBrandTheme.current
    val places = heldPlacesLabel(s.detail, countdown.count)
    val accessible = stringResource(R.string.place_hold_pay_until, formatters.time(countdown.expiresAt), places)
    val tone = if (countdown.urgent) brand.warning else brand.surfacePrimaryTextSubdued
    Row(
        Modifier.clearAndSetSemantics { contentDescription = accessible },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaceHoldRing(countdown, tone)
        Text(
            holdTimeLeft(countdown.remainingMillis, short = true),
            style = style.copy(fontFeatureSettings = "tnum"),
            color = tone,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun PlaceHoldEndedBadge(style: TextStyle) {
    val brand = LocalBrandTheme.current
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(12.dp)) {
            val stroke = 1.5.dp.toPx()
            drawCircle(brand.surfacePrimaryTextSubdued.copy(alpha = 0.55f), radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
        }
        Text(
            stringResource(R.string.place_hold_hold_ended),
            style = style,
            color = brand.surfacePrimaryTextSubdued,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * What is left of the hold: a ring with a pie inside that empties clockwise from the top the way a
 * kitchen timer runs down — a pie, not an arc, so it never reads as a loading spinner beside Pay.
 * Redrawn in about 120 steps across the hold and every second in the last minute, never frame by
 * frame. In the last minute the ring goes to full strength.
 */
@Composable
private fun PlaceHoldRing(countdown: PlaceHoldModel.Countdown, tone: Color) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(countdown.expiresAt, countdown.urgent) {
        val step = if (countdown.urgent) 1_000L else maxOf(1_000L, countdown.windowMillis / 120)
        while (true) {
            now = Instant.now()
            delay(step)
        }
    }
    val left = countdown.left(now)
    Canvas(Modifier.size(12.dp)) {
        val stroke = 1.5.dp.toPx()
        drawCircle(tone.copy(alpha = if (countdown.urgent) 1f else 0.55f), radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
        if (left > 0f) {
            val inset = stroke + 1.5.dp.toPx()
            drawArc(
                tone,
                // What is left runs from where the emptied part ends round to 12.
                startAngle = -90f + (1 - left) * 360f,
                sweepAngle = left * 360f,
                useCenter = true,
                topLeft = Offset(inset, inset),
                size = Size(size.width - 2 * inset, size.height - 2 * inset),
            )
        }
    }
}

/**
 * Says once to TalkBack, never the ticking time: the last minute, then how the hold ended (a renewal
 * until its own last minute). Composed before the checkout's early returns, so a lost hold is said too.
 */
@Composable
private fun PlaceHoldAnnouncer(s: SessionBookingViewModel.State, hold: PlaceHoldModel.State) {
    val ending = hold.ending
    val announcement = when {
        // A lost hold is read from the button focus moves to (its state description); saying it
        // here too would read it twice.
        s.holdLost(hold) -> null
        ending != null && ending != PlaceHoldEnding.Renewed ->
            listOfNotNull(endingHeading(s, hold, ending), endingDetail(ending, s.joinsWaitlist)).joinToString(". ")
        hold.countdown?.urgent == true -> stringResource(R.string.place_hold_one_minute_left)
        ending == PlaceHoldEnding.Renewed -> endingHeading(s, hold, ending)
        else -> null
    }
    val view = LocalView.current
    LaunchedEffect(announcement) { announcement?.let { view.announceForAccessibility(it) } }
}

/** A caution or critical card: what happened, what it means, and the way on. */
@Composable
private fun PlaceHoldBanner(heading: String, detail: String?, critical: Boolean = false, action: Pair<String, () -> Unit>? = null) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Icon(
                if (critical) Icons.Filled.Error else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (critical) brand.critical else brand.warning,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(heading, Modifier.semantics { heading() }, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                detail?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
                action?.let { (label, perform) ->
                    Spacer(Modifier.height(Spacing.xs))
                    SessionsButton(label, onClick = perform, variant = ButtonVariant.Secondary)
                }
            }
        }
    }
}

/**
 * Continue was refused: fewer places are left than the buyer asked for. Said where they choose the
 * quantity, with the way forward — the order lowered to what is left, how many to take off, or that
 * held tickets often come back.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaceHoldRefusal(s: SessionBookingViewModel.State, left: Int) {
    // A class's party counts its rows; a ticket order, its steppers.
    val over = s.places - left
    val (heading, body) = when {
        left > 0 -> stringResource(R.string.place_hold_only_left, placesLabel(s.detail, left)) to
            if (s.placesAdjusted || over <= 0) stringResource(R.string.place_hold_adjusted)
            else stringResource(R.string.place_hold_remove_to_continue, heldPlacesLabel(s.detail, over))
        s.detail.soldOut -> stringResource(R.string.place_hold_sold_out) to stringResource(R.string.place_hold_sold_out_body)
        else -> stringResource(R.string.place_hold_none_left) to stringResource(R.string.place_hold_none_left_body)
    }
    // Continue answered with this, not with the checkout: bring it into view — Continue sits in the
    // bar below, and the banner may be above the fold — and say it, again whenever it changes.
    val view = LocalView.current
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(heading, body) {
        bringIntoView.bringIntoView()
        view.announceForAccessibility("$heading. $body")
    }
    Box(Modifier.bringIntoViewRequester(bringIntoView)) {
        PlaceHoldBanner(heading, body)
    }
}

/**
 * The hold ran out while the buyer was still checking out, and how that was settled: gone to
 * somebody else (with the way back), or left for Pay to re-check.
 */
@Composable
private fun PlaceHoldEnded(
    s: SessionBookingViewModel.State,
    hold: PlaceHoldModel.State,
    ending: PlaceHoldEnding,
    changeOrder: (() -> Unit)?,
) {
    PlaceHoldBanner(
        endingHeading(s, hold, ending),
        endingDetail(ending, s.joinsWaitlist),
        // Critical only when nothing on the checkout can be completed; sold out with a waitlist
        // to join instead is a way on, in the caution tone.
        critical = s.holdLost(hold),
        action = changeOrder?.let { stringResource(R.string.place_hold_go_back) to it },
    )
}

// endregion

/**
 * What "Buy a pass" opens: the passes the session's checkout sells to book it with, each drawn as
 * the product card the shop and its sheet draw ([ProductOfferCard]), its price under it, intro
 * offers and the best value tagged as on the web. Picking one makes Pay buy it, then book with it.
 * The row it opens from already says what this is, so no heading. iOS's `BuyPassChoices`.
 */
@Composable
private fun BuyPassChoices(
    passes: List<BuyablePass>,
    selectedId: Id?,
    businessName: String,
    businessIconUrl: String?,
    onSelect: (Id) -> Unit,
) {
    val bestValue = BuyablePass.bestValueId(passes)
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val zone = LocalBusiness.current.chrome?.timezone?.let { runCatching { java.time.ZoneId.of(it) }.getOrNull() } ?: java.time.ZoneId.systemDefault()
    // The cards fade out at an edge with more past it — the trailing one from the start, the
    // leading one once moved — as a mask on the cards themselves, so it reads the same in light and
    // dark and over the chosen card's ring.
    val leading by androidx.compose.animation.core.animateFloatAsState(if (listState.canScrollBackward) 1f else 0f, label = "leadingFade")
    val trailing by androidx.compose.animation.core.animateFloatAsState(if (listState.canScrollForward) 1f else 0f, label = "trailingFade")
    val fade = with(androidx.compose.ui.platform.LocalDensity.current) { 28.dp.toPx() }
    androidx.compose.foundation.lazy.LazyRow(
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val w = size.width
                if (w <= 0f) return@drawWithContent
                val edge = (fade / w).coerceIn(0f, 0.5f)
                drawRect(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 1f - leading),
                        edge to Color.Black,
                        1f - edge to Color.Black,
                        1f to Color.Black.copy(alpha = 1f - trailing),
                    ),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            },
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        // Room for the chosen card's ring and tick, which draw outside it.
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp, horizontal = 8.dp),
        flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(listState),
    ) {
        items(passes.size, key = { passes[it].id.raw }) { index ->
            val pass = passes[index]
            BuyPassCard(pass, businessName, businessIconUrl, zone, bestValue = pass.id == bestValue, selected = pass.id == selectedId) { onSelect(pass.id) }
        }
    }
}

/** A "Buy a pass" card's width: a pass and a peek of the next. */
private val BuyPassCardWidth = 208.dp

/**
 * One pass to buy: the product card the shop draws for it, ringed and ticked once chosen, with its
 * price under it — the tag that sets it apart ("Intro offer", "Best value") over the price, and what
 * each class comes to beside it. iOS's `BuyPassCard`.
 */
@Composable
private fun BuyPassCard(
    pass: BuyablePass,
    businessName: String,
    businessIconUrl: String?,
    zone: java.time.ZoneId,
    bestValue: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val currency = businessCurrency()
    val words = website.sessions.core.vocabulary.vocabularyText()
    val origin = Deps.current.origin
    val tag = when {
        pass.introOffer -> stringResource(R.string.products_intro_offer)
        bestValue -> stringResource(R.string.session_booking_best_value)
        else -> null
    }
    val ring by androidx.compose.animation.core.animateFloatAsState(if (selected) 1f else 0f, label = "buyPassRing")
    // The card's own corner, so the ring follows it.
    val radius = minOf(brand.radii.lg, BuyPassCardWidth * 0.065f)
    Column(
        Modifier
            .width(BuyPassCardWidth)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Box(
            // The ring stands 4dp off the card, drawn outside its bounds.
            Modifier.drawBehind {
                if (ring <= 0f) return@drawBehind
                val off = 4.dp.toPx()
                val stroke = 2.dp.toPx()
                drawRoundRect(
                    color = brand.accent.copy(alpha = ring),
                    topLeft = androidx.compose.ui.geometry.Offset(-off + stroke / 2, -off + stroke / 2),
                    size = androidx.compose.ui.geometry.Size(size.width + 2 * off - stroke, size.height + 2 * off - stroke),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius((radius + 4.dp).toPx() - stroke / 2),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                )
            },
        ) {
            ProductOfferCard(pass.asProduct(origin), businessName, businessIconUrl, currency, zone)
            // On the foot's corner, clear of the kind on the stub's head.
            Box(Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 8.dp).alpha(ring)) { BuyPassCheckBadge(true) }
        }
        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Every card keeps the tag's line, so the prices line up across the row.
            Row(
                Modifier.alpha(if (tag == null) 0f else 1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(6.dp).clip(brand.radii.roundShape).background(brand.accent))
                Text(
                    (tag ?: " ").uppercase(),
                    style = SessionsType.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, fontSize = 10.sp),
                    color = brand.accentText,
                    maxLines = 1,
                )
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(Money.format(pass.effectivePrice, currency), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                if (pass.onSale) {
                    Text(
                        Money.format(pass.price, currency),
                        style = SessionsType.caption.copy(textDecoration = TextDecoration.LineThrough),
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
                pass.perSessionPrice?.let { each ->
                    Text(words.productPerSessionPrice(Money.format(each, currency)), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
                }
            }
        }
    }
}

/** The pass as the shop's product, for its product card. */
private fun BuyablePass.asProduct(origin: String): website.sessions.buyer.data.Product = website.sessions.buyer.data.Product(
    id = id,
    kind = website.sessions.buyer.data.ProductKind.Pass,
    name = name,
    description = null,
    imageUrl = imageUrl?.let { absoluteAssetUrl(origin, it) },
    stripePublishableKey = stripePublishableKey,
    priceSubunits = price,
    effectivePriceSubunits = effectivePrice,
    sessionCount = sessionCount,
    billingInterval = null,
    billingCount = null,
    sessionsAccumulate = false,
    soldOut = false,
    expiresAfterValue = validity?.afterValue,
    expiresAfterUnit = validity?.afterUnit,
    fulfillmentInstructions = null,
    requiresRecurringConsent = false,
    expiresAt = validity?.at,
    introOffer = introOffer,
)

/** A "Buy a pass" card's selected mark: iOS's `BuyPassCheckBadge`, the web pass card's check. */
@Composable
private fun BuyPassCheckBadge(selected: Boolean) {
    val brand = LocalBrandTheme.current
    val shape = brand.radii.roundShape
    Box(
        Modifier
            .size(28.dp)
            .clip(shape)
            .background(brand.surfacePrimaryBackground)
            .padding(2.dp)
            .clip(shape)
            .then(
                if (selected) Modifier.background(brand.accent)
                else Modifier.border(BorderStroke(1.5.dp, brand.surfacePrimaryBorder), shape),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentOn, modifier = Modifier.size(16.dp))
    }
}

/**
 * Why a membership on hold can't pay, as the web says it: "On hold until Dec 19", "On hold from Dec 10
 * to Dec 19" for a hold still to come, or "On hold" with no end date — its days in the business's
 * [zone], the last day on hold rather than the exclusive end.
 */
@Composable
internal fun heldMembershipLine(hold: MembershipHold?, zone: java.time.ZoneId): String {
    val day = remember(zone) { localizedFormatter("MMMd", zone) }
    return when (val line = hold?.buyerLine() ?: MembershipHold.Line.OnHold) {
        MembershipHold.Line.OnHold -> stringResource(R.string.account_on_hold)
        is MembershipHold.Line.OnHoldUntil -> stringResource(R.string.account_on_hold_until, day.format(line.lastDay))
        is MembershipHold.Line.Scheduled -> stringResource(R.string.account_hold_scheduled, day.format(line.from), day.format(line.lastDay))
    }
}

/**
 * One way to pay, a row of [PayWithList]: its name, what it holds ("uses 2 of 10 left"), and the card
 * it is drawn as — the buyer's card in ink, or a pass in the business's colour with its monogram
 * ([passOf], the business).
 */
internal class PayOption(
    val label: String,
    val selected: Boolean,
    val secondary: String? = null,
    val passOf: String? = null,
    /** The business's brand icon, absolute: the pass card's mark, as the web's `PassMarkTile`. */
    val passIconUrl: String? = null,
    /** A membership pays: its small card wears the satin sheen. */
    val passMembership: Boolean = false,
    /** A gift card the buyer holds pays: [passOf]'s small gift card. */
    val passGiftCard: Boolean = false,
    /**
     * The card's brand (a Stripe `card.brand`), drawn as its art: in test mode the test card picked, so
     * choosing the Amex turns the row's card into an Amex. Null draws the plain card.
     */
    val cardBrand: String? = null,
    /** The pass's own artwork, absolute, on its small card: the pass being bought. */
    val passArtUrl: String? = null,
    /** The caution Test mode tag after the name: the card's row, on a business in test mode. */
    val tagsTestMode: Boolean = false,
    /** The method's form, held inside its row once chosen: the test card chooser, or the card-next line. */
    val details: (@Composable () -> Unit)? = null,
    /**
     * Shown but not choosable: something the buyer holds that can't pay for this, kept in its usual
     * place so they aren't left wondering where it went. [secondary] says why ("On hold until Dec 19").
     * The web's `PaymentOptionListItem.disabled`.
     */
    val disabled: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * "Pay with", as the web checkout's `PaymentOptionList`: one hairline-framed list, each row a radio,
 * the method drawn as a small wallet card, its name over what it holds; the chosen row carries the
 * accent its radio uses, so the choice reads from across the sheet rather than from the dot alone.
 * The radio shows on every row, even with only one way to pay, and the chosen row holds that
 * method's form ([PayOption.details]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PayWithList(options: List<PayOption>) {
    val brand = LocalBrandTheme.current
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brand.surfacePrimaryText.copy(alpha = 0.02f))
            .border(1.dp, brand.surfacePrimaryText.copy(alpha = 0.12f), shape)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 14.dp + 22.dp + 12.dp), color = brand.surfacePrimaryText.copy(alpha = 0.1f))
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(if (option.selected) brand.accent.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent),
            ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .selectable(
                        selected = option.selected,
                        // Disabled, not just untappable: TalkBack names it disabled, and reads its
                        // reason (`secondary`) with it.
                        enabled = !option.disabled,
                        role = Role.RadioButton,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            option.onClick()
                        },
                    )
                    .heightIn(min = 60.dp)
                    .padding(start = 14.dp, end = if (option.tagsTestMode) Spacing.sm else 14.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The radio: a ring that takes the accent, with its dot once chosen.
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                option.selected -> brand.accent.copy(alpha = 0.12f)
                                // A row that can't be chosen: a faint ring on a faint fill, as the web's.
                                option.disabled -> brand.surfacePrimaryText.copy(alpha = 0.05f)
                                else -> androidx.compose.ui.graphics.Color.Transparent
                            },
                        )
                        .border(
                            2.dp,
                            if (option.selected) brand.accent else brand.surfacePrimaryText.copy(alpha = if (option.disabled) 0.1f else 0.3f),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (option.selected) Box(Modifier.size(11.dp).clip(CircleShape).background(brand.accent))
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.alpha(if (option.disabled) 0.5f else 1f)) {
                    PayMethodTile(option.passOf, option.passIconUrl, option.passMembership, option.cardBrand, option.passArtUrl, option.passGiftCard)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(
                            option.label,
                            style = SessionsType.rowTitleStrong,
                            color = brand.surfacePrimaryText,
                            maxLines = 2,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    option.secondary?.let {
                        // A disabled row's reason is the only thing saying why it can't pay: never cut short.
                        Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = if (option.disabled) Int.MAX_VALUE else 2)
                    }
                }
            }
            // A button of its own (it opens what test mode means), so it trails the row rather than
            // sitting in the row's radio — the web's and iPhone's trailing tag.
            if (option.tagsTestMode) {
                TestModeTag()
                Spacer(Modifier.width(14.dp - 4.dp))
            }
            }
            // The chosen method's form, inside its row, lined up under its name.
            option.details?.let { details ->
                // Picked (not merely opened that way), its form is scrolled into view once it has
                // opened, rather than left under the bar.
                val reveal = remember { BringIntoViewRequester() }
                val wasSelected = remember { booleanArrayOf(option.selected) }
                LaunchedEffect(option.selected) {
                    if (option.selected && !wasSelected[0]) {
                        delay(320)
                        runCatching { reveal.bringIntoView() }
                    }
                    wasSelected[0] = option.selected
                }
                AnimatedVisibility(visible = option.selected, enter = sessionsEnter(), exit = sessionsExit()) {
                    Box(
                        Modifier
                            .bringIntoViewRequester(reveal)
                            .padding(start = 14.dp + 22.dp + 12.dp, end = 14.dp, bottom = 14.dp),
                    ) { details() }
                }
            }
            }
        }
    }
}

/**
 * A method as a small wallet card, every method the same size: the card as its brand's art, a pass or
 * membership as the business's small card ([ProductMiniCard]) — the web's `PaymentMethodArt`.
 */
@Composable
internal fun PayMethodTile(
    passOf: String?,
    passIconUrl: String? = null,
    membership: Boolean = false,
    cardBrand: String? = null,
    artUrl: String? = null,
    giftCard: Boolean = false,
    size: ProductMiniCardSize = ProductMiniCardSize.Row,
) {
    if (passOf != null) {
        ProductMiniCard(
            kind = when {
                giftCard -> ProductCardKind.GiftCard
                membership -> ProductCardKind.Membership
                else -> ProductCardKind.Pass
            },
            issuer = ProductCardIssuer(passOf, passIconUrl),
            modifier = Modifier.clearAndSetSemantics {},
            artUrl = artUrl,
            size = size,
        )
        return
    }
    // The brand's own art, as the web's `PaymentCardTile`; the face fades over when the brand changes.
    CardBrandTile(cardBrand, width = 44.dp, height = 28.dp)
}

@Composable
private fun PayChip(label: String, selected: Boolean, onClick: () -> Unit) {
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

/**
 * What the order comes to: a line for what is bought, what codes, tax, tip and donation change, and the amount
 * due — the same on "Your booking" and at checkout, so Continue never leads to a surprise. The web's
 * `CheckoutLineItems`. Over Pay ([lineItems] off) it drops what is bought, as iPhone's pay bar: the
 * discount, tax, add-ons and Total.
 */
@Composable
private fun PaymentSummary(
    s: SessionBookingViewModel.State,
    formatters: DateFormatters,
    lineItems: Boolean = true,
    showsTotal: Boolean = true,
    /** The discount, tax and add-on rows; off over Pay when the summary above already lists them. */
    adjustments: Boolean = true,
    spacing: Dp = Spacing.sm,
) {
    val brand = LocalBrandTheme.current
    val quote = s.shownQuote
    val total = stringResource(R.string.session_booking_total)
    // Places a pass pays for total in credits ("2 credits", "1 credit + $4.52"), never "Free".
    val credits = creditTotal(s)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        if (s.joinsWaitlist) {
            Text(stringResource(R.string.session_booking_no_charge), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            return@Column
        }
        // Buying a pass reads as one order, as on the web: the pass first — it is what the amount
        // pays for — then the class it covers, with the credits it takes, its tax, and what is due.
        s.buyingPass?.let { pass ->
            if (lineItems) {
                PassRow(pass)
                ClassLines(s, formatters, covered = true)
            }
            val passQuote = s.buyingPassQuote
            if (adjustments && passQuote != null) {
                if (passQuote.discount > 0) TotalRow(stringResource(R.string.session_booking_discount), -passQuote.discount)
                checkoutTaxRows(passQuote.taxLines, passQuote.tax, stringResource(R.string.session_booking_tax)).forEach { (label, cents) -> TotalRow(label, cents) }
            }
            if (showsTotal) TotalRow(total, s.amountDue, strong = true)
            return@Column
        }
        // A pass pays for the places; what it leaves to the card is the total alone.
        if (lineItems && s.creditId == null) ClassLines(s, formatters, covered = false)
        when {
            !showsTotal -> if (adjustments && quote != null) {
                if (quote.discountTotal > 0) TotalRow(stringResource(R.string.session_booking_discount), -quote.discountTotal)
                checkoutTaxRows(quote.taxLines, quote.taxTotal, stringResource(R.string.session_booking_tax)).forEach { (label, cents) -> TotalRow(label, cents) }
                if (quote.tipTotal > 0) TotalRow(stringResource(R.string.session_booking_tip), quote.tipTotal)
                if (quote.donationTotal > 0) TotalRow(stringResource(R.string.session_booking_donation_line), quote.donationTotal)
                GiftCardLine(s)
            } else if (adjustments) {
                GiftCardLine(s)
            }
            !adjustments -> TotalRow(total, s.amountDue, strong = true, value = credits)
            quote != null -> {
                if (quote.discountTotal > 0) TotalRow(stringResource(R.string.session_booking_discount), -quote.discountTotal)
                checkoutTaxRows(quote.taxLines, quote.taxTotal, stringResource(R.string.session_booking_tax)).forEach { (label, cents) -> TotalRow(label, cents) }
                if (quote.tipTotal > 0) TotalRow(stringResource(R.string.session_booking_tip), quote.tipTotal)
                if (quote.donationTotal > 0) TotalRow(stringResource(R.string.session_booking_donation_line), quote.donationTotal)
                GiftCardLine(s)
                TotalRow(total, if (s.paysWithGiftCard || s.appliedGiftCardCredit > 0) s.amountDue else quote.total, strong = true, value = credits ?: nothingDueAfterGiftCard(s))
            }
            // Nothing, or the per-ticket fee the pass leaves to the card until its quote (with
            // the fee's tax) lands.
            s.creditId != null -> TotalRow(total, s.creditAmountDue, strong = true, value = credits)
            s.paysWithGiftCard -> {
                GiftCardLine(s)
                TotalRow(total, s.amountDue, strong = true, value = nothingDueAfterGiftCard(s))
            }
            else -> TotalRow(total, s.subtotal + (s.tipAmount ?: 0) + (s.donationAmount ?: 0), strong = true)
        }
    }
}

/**
 * What the gift card takes off the order — the held card while it pays, or the code applied from
 * its sheet: the summary's gift card line.
 */
@Composable
private fun GiftCardLine(s: SessionBookingViewModel.State) {
    if (s.giftCardCovered > 0) TotalRow(stringResource(R.string.checkout_gift_card), -s.giftCardCovered)
}

/**
 * "$0.00" rather than "Free" when a gift card pays the whole order: it is paid for, under the gift card
 * line — the web's and iPhone's amount due. Null otherwise.
 */
@Composable
private fun nothingDueAfterGiftCard(s: SessionBookingViewModel.State): String? =
    if (s.giftCardPaysInFull) Money.format(0, businessCurrency()) else null

/** "•••• 32J4 · $50.00 available", or "•••• 32J4 · Pays $40.00, $59.00 by card" when it falls short. */
@Composable
internal fun heldGiftCardLine(card: HeldGiftCard, split: HeldGiftCardSplit, currency: String): String =
    if (split.remainder > 0) {
        stringResource(R.string.checkout_held_gift_card_split, card.last4, Money.format(split.covered, currency), Money.format(split.remainder, currency))
    } else {
        stringResource(R.string.checkout_held_gift_card_balance, card.last4, Money.format(card.balance, currency))
    }

/**
 * What is being booked. A class is one line that says what and when — the short way; ticket types
 * keep their plain lines. [covered]: the pass being bought pays for it.
 */
@Composable
private fun ClassLines(s: SessionBookingViewModel.State, formatters: DateFormatters, covered: Boolean) {
    val brand = LocalBrandTheme.current
    val coveredLabel = stringResource(R.string.session_booking_covered)
    val lines = summaryLines(s)
    if (s.detail.ticketTypes.isNotEmpty()) {
        lines.forEach { (label, amount) -> if (covered) LabelRow(label, coveredLabel) else TotalRow(label, amount) }
        return
    }
    val (label, amount) = lines.firstOrNull() ?: return
    // The class and when — the short way — and nothing else, as on iPhone and the web: the spots and
    // the party are the party list's, and who runs it is the booking step's summary card's.
    val whenLine = relativeWhen(s.detail, formatters, locale = stringsLocale())
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Top) {
        SummaryLead(s.detail)
        Spacer(Modifier.width(Spacing.sm))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            Text(whenLine, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
        Spacer(Modifier.width(Spacing.sm))
        Text(
            if (covered) s.buyingPass?.let { passCoveredLabel(s, it) } ?: coveredLabel else money(amount),
            style = SessionsType.rowSubtitle,
            color = if (covered) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
        )
    }
}

/**
 * The class's amount when the pass being bought pays for it: "Covered · 1 credit" — the credits the
 * whole party takes off it — or just "Covered" on an unlimited pass. iPhone's summary says the same.
 */
@Composable
private fun passCoveredLabel(s: SessionBookingViewModel.State, pass: BuyablePass): String {
    val covered = stringResource(R.string.session_booking_covered)
    if (pass.isUnlimited) return covered
    val count = pass.creditCost * maxOf(1, s.places)
    return covered + " · " + pluralStringResource(R.plurals.session_booking_credit_count, count, count)
}

/**
 * What a class's summary line leads with, as the "Your booking" card does: a production's poster,
 * else who runs it with the business's mark on the corner (or the mark alone) — never the class's
 * photo.
 */
@Composable
private fun SummaryLead(detail: BookableSession, onWidth: ((Dp) -> Unit)? = null, quiet: Boolean = false) {
    val origin = Deps.current.origin
    val density = LocalDensity.current
    val poster = detail.posterUrl?.takeIf { Vocabulary.activityIsPerformance(detail.activityType) }
    if (poster != null) {
        SummaryThumbnail(absoluteAssetUrl(origin, poster))
    } else {
        Box(
            Modifier
                // Quiet, the smaller faces keep the column's width, so the paying pass under them
                // still starts its name where the class's does.
                .sizeIn(minWidth = SummaryLeadColumn, minHeight = if (quiet) 28.dp else SummaryLeadColumn)
                .onSizeChanged { size -> onWidth?.invoke(with(density) { size.width.toDp() }) },
            contentAlignment = Alignment.CenterStart,
        ) {
            website.sessions.core.design.BookingPeopleLead(
                staff = detail.staff.map { BookingSummaryPerson(it.name, it.imageUrl?.let { url -> absoluteAssetUrl(origin, url) }) },
                businessName = detail.businessName,
                businessIconUrl = detail.businessIconUrl?.let { absoluteAssetUrl(origin, it) },
                compact = true,
                quiet = quiet,
            )
        }
    }
}

/** The order summary's lead column: the class line's avatar stands in it, and the paying pass under it. */
internal val SummaryLeadColumn = 40.dp

/** A production's line picture: its poster, as the web's summary leads a show's line with it. */
@Composable
private fun SummaryThumbnail(url: String?) {
    val brand = LocalBrandTheme.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
    Box(Modifier.size(40.dp).clip(shape).background(brand.surfacePrimaryBorder)) {
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
    }
}

/** The pass being bought as its small card: its artwork, else the brand's accent, with the business's mark. */
@Composable
private fun PassTile(pass: BuyablePass) {
    val origin = Deps.current.origin
    val detail = LocalBusiness.current.chrome
    ProductMiniCard(
        kind = ProductCardKind.Pass,
        issuer = ProductCardIssuer(detail?.name.orEmpty(), detail?.iconUrl),
        artUrl = pass.imageUrl?.let { absoluteAssetUrl(origin, it) },
        modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics {},
    )
}

/**
 * What a pass to buy holds, in the business's words: "10 classes", or "Unlimited classes · Use
 * within 30 days" for an unlimited pass, its time limit on the business's calendar.
 */
@Composable
private fun buyPassHolds(pass: BuyablePass): String {
    val copy = rememberShopBoardCopy()
    val zone = businessZone(LocalBusiness.current.chrome?.timezone)
    val now = remember { Instant.now() }
    return buyablePassHolds(pass, copy, zone, now)
}

/** The pass being bought, with what it holds and its price. */
@Composable
private fun PassRow(pass: BuyablePass) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Top) {
        PassTile(pass)
        Spacer(Modifier.width(Spacing.sm))
        // The order's lead line, drawn as the product checkout's summary draws a pass: its small
        // card, its name over what it holds, the price beside it.
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(pass.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            Text(buyPassHolds(pass), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
        Spacer(Modifier.width(Spacing.sm))
        Text(money(pass.effectivePrice), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
    }
}

@Composable
private fun LabelRow(label: String, value: String) {
    val brand = LocalBrandTheme.current
    Row {
        Text(label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
        Text(value, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
    }
}

/**
 * When it is, the short way, as the checkout summary says it: "Today, 6:30–7:20 PM", "Tomorrow,
 * 12:00–12:50 PM", "Friday, 9:00 AM" within the week, "Thu, Dec 3, 9:00 AM" beyond — read on the
 * business's clock. The web's `formatSessionRelativeWhen`.
 */
internal fun relativeWhen(
    detail: BookableSession,
    formatters: DateFormatters,
    now: Instant = Instant.now(),
    locale: java.util.Locale = java.util.Locale.getDefault(),
): String {
    val zone = formatters.zone
    val days = java.time.temporal.ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), detail.startAt.atZone(zone).toLocalDate())
    val day = when {
        days == 0L || days == 1L -> {
            val relative = android.icu.text.RelativeDateTimeFormatter.getInstance(locale).format(
                if (days == 0L) android.icu.text.RelativeDateTimeFormatter.Direction.THIS else android.icu.text.RelativeDateTimeFormatter.Direction.NEXT,
                android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit.DAY,
            )
            relative.replaceFirstChar { it.titlecase(locale) }
        }
        days in 2..6 -> DateTimeFormatter.ofPattern("EEEE", locale).format(detail.startAt.atZone(zone))
        else -> localizedFormatter("EEEMMMd", zone, locale).format(detail.startAt)
    }
    return "$day, ${formatters.timeRange(detail.startAt, detail.endAt)}"
}

/**
 * The order's lines, adding up to the subtotal: "2× Member" per ticket type, without its fee, then
 * "Facility fee ($6.00 × 2)" per distinct per-ticket fee; or "Wheels × 3" for a class and its guests.
 */
@Composable
private fun summaryLines(s: SessionBookingViewModel.State): List<Pair<String, Int>> =
    if (s.detail.ticketTypes.isNotEmpty()) {
        val currency = businessCurrency()
        val unnamedFee = stringResource(R.string.session_booking_ticket_fee)
        s.tickets.pickedLines.map { line ->
            (if (line.soldInSets) ticketSetLine(line.quantity, line.name) else ticketLine(line.quantity, line.name)) to line.amount
        } +
            s.tickets.feeLines.map { fee ->
                stringResource(
                    R.string.session_booking_ticket_fee_line,
                    fee.name ?: unnamedFee,
                    Money.format(fee.unitAmount, currency),
                    fee.count,
                ) to fee.amount
            }
    } else {
        listOf((if (s.partySize > 1) "${s.detail.title} × ${s.partySize}" else s.detail.title) to s.subtotal)
    }.filter { (_, amount) -> amount > 0 }

/**
 * A booking step's bottom bar: its content, under a hairline along the top edge, end to end. What runs
 * along that edge is drawn over it in [edge], taking no room from the bar, so the button never moves
 * when it appears. The checkout's progress line is the summary tray's ([SummaryTrayScaffold]'s
 * `busy`), which rides the tray when it is up.
 */
@Composable
private fun BookingBar(
    modifier: Modifier = Modifier,
    verticalSpacing: Dp = Spacing.sm,
    /** Off while the order summary stands on the bar: the two are one surface. */
    hairline: Boolean = true,
    edge: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val brand = LocalBrandTheme.current
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.md, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            content = content,
        )
        if (hairline) HorizontalDivider(Modifier.align(Alignment.TopStart), color = brand.surfacePrimaryBorder)
        edge()
    }
}

@Composable
private fun TotalRow(label: String, amount: Int, strong: Boolean = false, value: String? = null) {
    val brand = LocalBrandTheme.current
    Row {
        Text(label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
        Text(
            value ?: if (amount < 0) "−" + Money.format(-amount, businessCurrency()) else money(amount),
            style = if (strong) SessionsType.rowTitleStrong else SessionsType.rowSubtitle,
            color = brand.surfacePrimaryText,
        )
    }
}

// endregion

@Composable
private fun waitlistHint(automatic: Boolean) =
    stringResource(if (automatic) R.string.session_booking_waitlist_hint_automatic else R.string.session_booking_waitlist_hint)

/** "Few left" / "1 left" / "Sold out" / "Waitlist". */
@Composable
internal fun AvailabilityChip(label: String, strong: Boolean) {
    val brand = LocalBrandTheme.current
    Text(
        label,
        style = SessionsType.caption.copy(fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold),
        color = brand.accentText,
        modifier = Modifier
            .clip(brand.radii.roundShape)
            .background(brand.accent.copy(alpha = if (strong) 0.2f else 0.1f))
            .padding(horizontal = Spacing.sm, vertical = 2.dp),
    )
}

/** Who the booking is for: the viewer, a child they manage, or a guest. */
@Composable
private fun AttendeePicker(
    s: SessionBookingViewModel.State,
    onSelect: (Attendee) -> Unit,
    onGuestName: (String) -> Unit,
    onGuestEmail: (String) -> Unit,
    guestFields: Boolean = true,
) {
    val brand = LocalBrandTheme.current
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(stringResource(R.string.session_booking_who_attending), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        s.detail.attendeeOptions.forEach { option ->
            val label = when (option) {
                Attendee.Myself -> stringResource(R.string.session_booking_myself)
                Attendee.Guest -> stringResource(R.string.session_booking_a_guest)
                is Attendee.Family -> s.detail.familyMembers.firstOrNull { it.id == option.id }?.let { member ->
                    val named = member.age?.let { stringResource(R.string.session_booking_child_age, member.name, it) } ?: member.name
                    if (member.eligible) named else stringResource(R.string.session_booking_not_eligible, named)
                }.orEmpty()
            }
            PayChip(label, s.attendee == option) { onSelect(option) }
        }
        InlineError(
            if (s.selectedFamilyMember?.eligible == false) stringResource(R.string.session_booking_ineligible) else null,
        )
        AnimatedVisibility(visible = guestFields && s.attendee == Attendee.Guest, enter = sessionsEnter(), exit = sessionsExit()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    s.guestName,
                    onGuestName,
                    Modifier.fillMaxWidth(),
                    shape = brandFieldShape(),
                    label = { Text(stringResource(R.string.session_booking_guest_name)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    s.guestEmail,
                    onGuestEmail,
                    Modifier.fillMaxWidth(),
                    shape = brandFieldShape(),
                    label = { Text(stringResource(R.string.session_booking_guest_email)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
                )
            }
        }
    }
}

/** "Add to calendar" (the .ics) and "Google Calendar", from `Session.calendar`. */
/**
 * When it is: a one-off's event line, else the long date — or, [short], the short day ("ven. 18
 * déc. · 18 h 30 – 19 h 20") for a summary card's one line, which the long one overruns.
 */
internal fun BookableSession.whenLine(formatters: DateFormatters, short: Boolean = false): String =
    EventDateLine.forOneOff(activityType, showtimeCount, startAt, endAt, formatters.zone)
        ?: if (short) formatters.shortDateTime(startAt, endAt) else formatters.longDateTime(startAt, endAt)

/** "4 tickets · Group of 4". */
@Composable
private fun ticketSetLine(count: Int, name: String): String = stringResource(R.string.session_booking_ticket_set, count, name)

/** One ticket type, as the web's `ticketLine`: "1× Last Call". */
@Composable
private fun ticketLine(count: Int, name: String): String = stringResource(R.string.session_booking_ticket_line, count, name)

/** The most bands the bar names before the rest become "+N more", as on the web and iPhone. */
internal const val TICKET_BAND_SUMMARY_LIMIT = 2

/**
 * A ticket basket in one short line for the bar over its total: each band picked, in the picker's
 * order — "2× Adult, 1× Student & senior" — the rest counted past two bands ("+1 more"), as the web's
 * `ticketBandSummary`. Null with nothing picked.
 */
@Composable
private fun ticketBandSummary(s: SessionBookingViewModel.State): String? {
    val picked = s.tickets.types.filter { s.tickets.quantity(it) > 0 }
    if (picked.isEmpty()) return null
    val named = picked.take(TICKET_BAND_SUMMARY_LIMIT).map { type ->
        if (type.soldInSets) ticketSetLine(s.tickets.quantity(type), type.name) else ticketLine(s.tickets.quantity(type), type.name)
    }.joinToString(", ")
    val rest = picked.size - TICKET_BAND_SUMMARY_LIMIT
    return if (rest > 0) pluralStringResource(R.plurals.session_booking_ticket_bands_more, rest, named, rest) else named
}


/**
 * What the places come to, as the bar says it: in credits when a pass or membership covers them —
 * "2 credits", "Included" on an unlimited membership or pass, "1 credit + $4.52" when a fee or tax is still
 * charged — never a dollar figure for places a pass paid for. Null when no pass is spent.
 */
@Composable
private fun creditTotal(s: SessionBookingViewModel.State): String? {
    val id = s.spendingCreditId ?: return null
    val option = s.creditOptions.firstOrNull { it.id == id } ?: return null
    val covered = if (option.isUnlimited) {
        stringResource(R.string.session_booking_credit_included)
    } else {
        val count = option.credits(s.places)
        pluralStringResource(R.plurals.session_booking_credit_count, count, count)
    }
    return if (s.amountDue > 0) stringResource(R.string.session_booking_credit_plus_money, covered, money(s.amountDue)) else covered
}

/** [PayButtonAmount] as the button draws it after its verb, or null for the verb alone. */
@Composable
private fun payButtonAmountText(amount: PayButtonAmount): String? = when (amount) {
    PayButtonAmount.None -> null
    is PayButtonAmount.Money -> Money.format(amount.subunits, businessCurrency())
    is PayButtonAmount.Credits -> {
        val covered = amount.credits?.let { pluralStringResource(R.plurals.session_booking_credit_count, it, it) }
            ?: stringResource(R.string.session_booking_credit_included)
        if (amount.plus > 0) stringResource(R.string.session_booking_credit_plus_money, covered, Money.format(amount.plus, businessCurrency())) else covered
    }
}

/** What Checkout's bar names: the pass bought with the booking, else the class. The web's `checkoutBarTitle`. */
private fun checkoutBarTitle(s: SessionBookingViewModel.State): String = s.buyingPass?.name ?: s.detail.title

/**
 * The one quiet line under Checkout's bar title, only when it says something the title doesn't: a
 * show's ticket bands, how many places when there is more than one ("3 spots") — after the class
 * when a pass bought with it leads the bar ("Barre · 3 spots"). A held place's countdown leads the
 * same line. The web's `checkoutBarDetail`.
 */
@Composable
private fun checkoutBarDetail(s: SessionBookingViewModel.State): String? {
    val detail = s.detail
    if (detail.saysTickets && detail.ticketTypes.isNotEmpty()) return ticketBandSummary(s)
    val places = s.places.takeIf { it > 1 }?.let { heldPlacesLabel(detail, it) }
    if (s.buyingPass == null) return places
    return listOfNotNull(detail.title, places).joinToString(" · ")
}

/**
 * A booking step's body over its Continue bar, the bar's total growing into the order summary —
 * what the places come to, line by line — as one surface, as iPhone's pay bar and add-places do.
 */
@Composable
private fun BookingSummaryTray(
    s: SessionBookingViewModel.State,
    formatters: DateFormatters,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    enabled: Boolean,
    fillBody: Boolean,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    bar: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    SummaryTrayScaffold(
        open = open,
        onOpenChange = onOpenChange,
        trayLabel = stringResource(R.string.session_booking_order_summary),
        enabled = enabled && s.opensOrderSummary,
        // What pays leads: the class line is quiet and undated, the summary card above says when
        // (round 2's rule 9), as the payment sheet's summary draws it.
        tray = { OrderSummaryBlock(s, formatters, quietItems = true) },
        bar = bar,
        modifier = modifier,
        fillBody = fillBody,
        surface = brand.surfacePrimaryBackground,
        busy = busy,
        content = content,
    )
}

/**
 * The order as the web's `PaymentSummary` reads it, one tinted block: what is bought (the class
 * as one line with its poster, or a line per ticket band), what changes its price, the pass or
 * membership that pays for it, and the total — "2 credits", "1 credit + $4.52", or money.
 */
/**
 * The summary's pass row's second line, in the web's words: "Uses 2 credits · 8 left after", or
 * "Uses your last 2 credits" when it spends what is left — a membership's counted allowance in
 * guest passes ("Uses 2 guest passes · 3 left after"). Nothing on an unlimited membership or pass,
 * which has no balance to count down. iPhone's `creditSummaryDetail`.
 */
@Composable
private fun summaryCreditUse(option: BookingCreditOption, places: Int): String? {
    val remaining = option.creditsRemaining?.takeIf { it > 0 } ?: return null
    val spent = option.credits(places).takeIf { it > 0 } ?: return null
    val guestPasses = option.kind == BookingCreditOption.Kind.Membership
    return if (remaining <= spent) {
        pluralStringResource(
            if (guestPasses) R.plurals.session_booking_summary_uses_guest_pass_last else R.plurals.session_booking_summary_uses_credit_last,
            spent,
            spent,
        )
    } else {
        pluralStringResource(
            if (guestPasses) R.plurals.session_booking_summary_uses_guest_pass else R.plurals.session_booking_summary_uses_credit,
            spent,
            spent,
            remaining - spent,
        )
    }
}

@Composable
private fun OrderSummaryBlock(
    s: SessionBookingViewModel.State,
    formatters: DateFormatters,
    /**
     * The class drawn quietly — a smaller avatar, regular weight, subdued — where the sheet already
     * names it above (the payment sheet's subheading), so the pass or card that pays reads first.
     */
    quietItems: Boolean = false,
    /** What is due, closing the block: on the payment sheet, where it stands over Pay. */
    showsTotal: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    if (s.joinsWaitlist) {
        Text(stringResource(R.string.session_booking_no_charge), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        return
    }
    val origin = Deps.current.origin
    val quote = s.shownQuote
    val option = s.creditOptions.firstOrNull { it.id == s.spendingCreditId }
    val pass = s.buyingPass
    val coveredLabel = stringResource(R.string.session_booking_covered)
    // What the pass covers, in what it counts: "2 credits", or "Included" on an unlimited membership or pass.
    val covered = option?.let {
        if (it.isUnlimited) {
            stringResource(R.string.session_booking_credit_included)
        } else {
            val count = it.credits(s.places)
            pluralStringResource(R.plurals.session_booking_credit_count, count, count)
        }
    }
    val lines = summaryLines(s)
    val classTitle = if (s.partySize > 1) "${s.detail.title} × ${s.partySize}" else s.detail.title
    // Just the day and time: the spots are the party list's, the people the party's.
    val classDetail = relativeWhen(s.detail, formatters, locale = stringsLocale())
    val heldSeats = seatsLabel(s.detail, s.heldSeatLabels)
    // Once the server has quoted, the class reads at its subtotal, as the web prints it: before tax,
    // so at a business whose prices include tax the class, then the tax inside it, add up to what
    // is charged.
    // A pass or membership held pays: its own line under the class says what it takes ("Included",
    // "2 credits"), once — the class line gives its whole width to what and when.
    val paidByHeldCredit = pass == null && option != null && covered != null
    val classAmount = when {
        // Covered by the pass being bought, with the credits it takes off it.
        pass != null -> passCoveredLabel(s, pass)
        paidByHeldCredit -> null
        covered != null -> covered
        else -> money(quote?.subtotal ?: s.subtotal)
    }
    // The price changes: what came off, each tax, the tip and the donation, under the subtotal
    // they change. The web's rule: a subtotal only above something that changes the price.
    val subtotalLabel = stringResource(R.string.checkout_subtotal)
    val changes = buildList<Pair<String, Int>> {
        val discountLabel = stringResource(R.string.session_booking_discount)
        val taxLabel = stringResource(R.string.session_booking_tax)
        val passQuote = s.buyingPassQuote
        if (pass != null) {
            if (passQuote != null) {
                if (passQuote.discount > 0) add(discountLabel to -passQuote.discount)
                addAll(checkoutTaxRows(passQuote.taxLines, passQuote.tax, taxLabel))
            }
        } else if (quote != null) {
            if (quote.discountTotal > 0) add(discountLabel to -quote.discountTotal)
            addAll(checkoutTaxRows(quote.taxLines, quote.taxTotal, taxLabel))
            if (quote.tipTotal > 0) add(stringResource(R.string.session_booking_tip) to quote.tipTotal)
            if (quote.donationTotal > 0) add(stringResource(R.string.session_booking_donation_line) to quote.donationTotal)
        }
        // What the gift card takes off — the held card while it pays, or the code applied from its
        // sheet — after tip and donation, as iPhone's tray lists it.
        if (pass == null && s.giftCardCovered > 0) add(stringResource(R.string.checkout_gift_card) to -s.giftCardCovered)
    }
    val subtotal = if (pass != null) s.buyingPassQuote?.subtotal else quote?.subtotal
    val adjustments = if (changes.isEmpty() || subtotal == null) changes else listOf(subtotalLabel to subtotal) + changes
    val adjustmentSection: (@Composable ColumnScope.() -> Unit)? = if (adjustments.isEmpty()) null else {
        { adjustments.forEach { (label, cents) -> SummaryAdjustmentLine(label, money(cents), credit = cents < 0) } }
    }
    // How wide the class line's lead stands, so the paying pass takes the same column and the two
    // rows' text starts on one edge.
    var leadWidth by remember { mutableStateOf(SummaryLeadColumn) }
    // The pass or membership that pays, on its lighter strip.
    val appliedSection: (@Composable ColumnScope.() -> Unit)? = if (option == null || covered == null || pass != null) null else {
        {
            SummaryAppliedLine(
                passOf = s.detail.businessName,
                passIconUrl = s.detail.businessIconUrl?.let { absoluteAssetUrl(Deps.current.origin, it) },
                name = option.name,
                detail = summaryCreditUse(option, s.places),
                amount = covered,
                membership = option.kind == BookingCreditOption.Kind.Membership,
                leadWidth = leadWidth,
            )
        }
    }
    SummaryBlock(
        {
            // Buying a pass, the pass leads, at its price: it is what the amount pays for. The
            // booking it covers follows.
            pass?.let { PassRow(it) }
            if (s.detail.ticketTypes.isNotEmpty()) {
                // Ticket bands keep a line each.
                // Once quoted at a business whose prices include tax, each band's share of the
                // server's subtotal, so the bands add up to the Subtotal under them.
                val listed = lines.map { it.second }
                val amounts = if (quote != null && quote.taxTotal > 0 && listed.sum() == quote.subtotal + quote.taxTotal) apportionCents(listed, quote.subtotal) else listed
                lines.forEachIndexed { index, (label, _) ->
                    val amount = when {
                        paidByHeldCredit -> null
                        pass != null || covered != null -> coveredLabel
                        else -> money(amounts[index])
                    }
                    SummaryItemLine(label, amount, amountSubdued = pass != null || covered != null)
                }
            } else {
                // A production leads with its poster; a class with who runs it and the business's
                // mark (or the mark alone), as iPhone and the web do — never an empty poster frame.
                val showsPoster = s.detail.posterUrl != null && Vocabulary.activityIsPerformance(s.detail.activityType)
                SummaryItemLine(
                    title = classTitle,
                    amount = classAmount,
                    // Quiet, the subheading above already says when; over Pay it carries the seat
                    // held ("Place A3"), the one fact the payment sheet would otherwise not say.
                    detail = if (quietItems) heldSeats.takeIf { showsTotal } else classDetail,
                    imageUrl = s.detail.posterUrl?.let { absoluteAssetUrl(origin, it) },
                    poster = showsPoster,
                    amountSubdued = pass != null,
                    leading = if (showsPoster) null else ({ SummaryLead(s.detail, onWidth = { leadWidth = it }, quiet = quietItems) }),
                    quiet = quietItems,
                )
            }
        },
        adjustmentSection,
        appliedSection,
        // The total is the bar's, right under the tray: never said twice — unless the summary
        // stands on its own over Pay ([showsTotal]), and then only when money is due: a bill a
        // pass settles alone ends on the pass's "1 crédit", as on web and iPhone.
        if (showsTotal && s.amountDue > 0) {
            {
                SummaryTotalLine(stringResource(R.string.session_booking_total), creditTotal(s) ?: money(s.amountDue))
            }
        } else {
            null
        },
    )
}


/**
 * What a booking is for, as one card: who runs it (their photos, the business's mark on the
 * corner) or the show's poster, the class's name, when it runs start to end, and where and with
 * whom — every value in hand when the step opens, so it never changes size. The web's
 * `BookingSummaryCard`.
 */
@Composable
private fun BookingSummaryCard(detail: BookableSession, formatters: DateFormatters, onBack: (() -> Unit)? = null) {
    val origin = Deps.current.origin
    val brand = LocalBrandTheme.current
    val backLabel = stringResource(R.string.session_booking_summary_back)
    val staffNames = listedNames(detail.staff.map { it.name })
    val with = staffNames.takeIf { detail.staff.isNotEmpty() }?.let { bookingSummaryWith(it) }
    // android-core's card, from plain values: the staff Booking screen draws the same one.
    website.sessions.core.design.BookingSummaryCard(
        title = detail.title,
        whenLine = detail.whenLine(formatters, short = true),
        detail = listOfNotNull(detail.locationName?.takeIf { it.isNotBlank() }, with).joinToString(" · ").takeIf { it.isNotEmpty() },
        businessName = detail.businessName,
        // A show is the business's own: its poster leads, else the business's mark — never the host's
        // face. A class leads with who runs it, never its photo (the web's `resolveSessionPoster`).
        staff = if (Vocabulary.activityIsPerformance(detail.activityType)) emptyList()
        else detail.staff.map { BookingSummaryPerson(it.name, it.imageUrl?.let { url -> absoluteAssetUrl(origin, url) }) },
        posterUrl = detail.posterUrl?.takeIf { Vocabulary.activityIsPerformance(detail.activityType) }?.let { absoluteAssetUrl(origin, it) },
        posterThumbHash = detail.posterThumbHash,
        businessIconUrl = detail.businessIconUrl?.let { absoluteAssetUrl(origin, it) },
        // Stacked over the session, the card goes back to it — the session's own page, never a
        // second copy of it — as iPhone's and the web's do.
        modifier = if (onBack == null) Modifier else Modifier
            .clip(brand.radii.cardShape)
            .clickable(onClickLabel = backLabel, role = Role.Button, onClick = onBack),
        trailing = onBack?.let {
            {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = brand.surfacePrimaryTextSubdued,
                )
            }
        },
    )
}

/**
 * The summary card from plain values, for any booking surface (appointments, showtimes, leagues):
 * a thin wrapper over android-core's [website.sessions.core.design.BookingSummaryCard], kept
 * under its old name so the buyer's other surfaces keep calling it. Host-relative URLs are made
 * absolute here.
 */
@Composable
internal fun BookingSummaryCard(
    title: String,
    whenLine: String,
    place: String?,
    staff: List<BookingInstructor> = emptyList(),
    posterUrl: String? = null,
    businessName: String,
    businessIconUrl: String? = null,
) {
    val origin = Deps.current.origin
    website.sessions.core.design.BookingSummaryCard(
        title = title,
        whenLine = whenLine,
        detail = place,
        businessName = businessName,
        staff = staff.map { BookingSummaryPerson(it.name, it.imageUrl?.let { url -> absoluteAssetUrl(origin, url) }) },
        posterUrl = posterUrl?.let { absoluteAssetUrl(origin, it) },
        businessIconUrl = businessIconUrl?.let { absoluteAssetUrl(origin, it) },
    )
}

/**
 * The just-booked view's map card: android-core's [website.sessions.core.design.BookedMapCard]
 * from the sheet's own state. The party's spots lit with each person's face on their spot (the
 * buyer first, then each guest on the spot their row holds), the rest muted, and the
 * "Spots 3 and 4" capsule in the corner away from them.
 */
@Composable
private fun BookedMapCard(
    s: SessionBookingViewModel.State,
    /** The guests' codes on the check-in step, whose Spot map opens the whole room here. */
    codes: website.sessions.buyer.ui.booking.BookingManagement? = null,
) {
    val origin = Deps.current.origin
    val fallback = (s.seatRadius * 2 / SPOT_ICON_FILL).toFloat()
    val mine = s.bookedSeatLabels.toSet()
    val theirs = s.seats.filter { it.label in mine }
    val viewer = if (s.attendee == Attendee.Myself) {
        SpotOccupant("viewer", s.detail.viewerName.orEmpty(), s.detail.viewerAvatarUrl?.let { absoluteAssetUrl(origin, it) })
    } else {
        SpotOccupant("viewer", s.guestName.trim())
    }
    val people = listOf(viewer) + s.partyGuests.map { SpotOccupant(it.key, it.name.trim()) }
    // Who sits where: with guests each row's spot is its person's; alone, the first seat is theirs.
    val occupants = if (s.partyGuests.isEmpty()) {
        theirs.firstOrNull()?.let { mapOf(it.bareId to viewer) }.orEmpty()
    } else {
        s.partySpots.mapIndexedNotNull { index, id ->
            val seat = id?.let { s.seatFor(it) } ?: return@mapIndexedNotNull null
            people.getOrNull(index)?.takeIf { it.name.isNotBlank() }?.let { seat.bareId to it }
        }.toMap()
    }
    // Booked for a guest beside a place of the viewer's own: the viewer's spot is lit with their
    // face too, so the map reads as the party it is — the session page's booked map, which lights
    // every spot the viewer's account holds.
    // By the spot's id: two sections can each have a spot "4".
    val ownSeat = s.detail.bookedSeatId
        ?.takeIf { s.attendee == Attendee.Guest }
        ?.let { id -> s.seatFor(SpotIds.bare(id.raw)) }
        ?.takeIf { seat -> theirs.none { it.bareId == seat.bareId } }
    val youWord = stringResource(R.string.session_booking_party_you)
    val me = ownSeat?.let {
        SpotOccupant("me", s.detail.viewerName?.takeIf { name -> name.isNotBlank() } ?: youWord, s.detail.viewerAvatarUrl?.let { url -> absoluteAssetUrl(origin, url) })
    }
    val places = PartyPlaces.label(listOfNotNull(ownSeat?.label) + s.bookedSeatLabels, seat = s.detail.saysTickets, rememberPartyPlacesWords())
    var showsWholeMap by remember { mutableStateOf(false) }
    val stage = s.detail.stage?.let {
            SpotMapStageShape(
                x = it.x.toFloat(),
                y = it.y.toFloat(),
                width = it.width.toFloat(),
                depth = it.depth.toFloat(),
                label = it.label.orEmpty(),
                icon = it.icon,
                labelDisplay = it.labelDisplay,
                rotation = it.rotation.toFloat(),
            )
        }
    val spots = s.seats.map { it.toMapSpot(fallback) }
    val highlight = (listOfNotNull(ownSeat) + theirs).map { it.bareId }.toSet()
    // The room this booking was made on, for the session page the sheet closes onto: it draws at
    // once, its read confirming it.
    LaunchedEffect(s.detail.id, highlight) {
        website.sessions.buyer.data.BookedPartyMapCache[s.detail.id.raw] =
            website.sessions.buyer.data.BookedPartyMap(spots, stage, s.detail.markings, highlight)
    }
    val seated = occupants + listOfNotNull(ownSeat?.let { seat -> me?.let { seat.bareId to it } })
    val seatWords = website.sessions.buyer.ui.session.rememberBookedSeatWords()
    // The places, then who sits where with each seat's kind, as the session page's card says it,
    // on the card and on the whole map it opens.
    val description = listOfNotNull(places, website.sessions.buyer.ui.session.whoSitsWhere(spots, seated, seatWords).ifEmpty { null }).joinToString(". ")
    val faces = listOfNotNull(me) + listOf(viewer) + people.drop(1).filter { it.name.isNotBlank() }
    // A close-up of the party's corner of the room, as the session page's booked map draws it; a
    // tap opens the whole room.
    website.sessions.core.design.BookedMapCard(
        spots = spots,
        stage = stage,
        markings = s.detail.markings,
        highlight = highlight,
        occupants = seated,
        people = faces,
        places = places,
        contentDescription = description,
        closeUp = true,
        onOpen = { showsWholeMap = true },
        openLabel = places?.let { stringResource(R.string.session_booked_map_open_places, it) }
            ?: stringResource(R.string.session_booked_map_open),
    )
    if (showsWholeMap || codes?.showsSpotMap == true) {
        website.sessions.buyer.ui.session.WholeMapSheet(
            onDismiss = {
                showsWholeMap = false
                codes?.showsSpotMap = false
            },
            title = places ?: stringResource(R.string.session_booked_map_heading),
        ) {
            website.sessions.core.design.BookedMapCard(
                spots = spots,
                stage = stage,
                markings = s.detail.markings,
                highlight = highlight,
                occupants = seated,
                people = faces,
                places = places,
                contentDescription = description,
                height = website.sessions.buyer.ui.session.WHOLE_MAP_HEIGHT,
            )
        }
    }
}

/**
 * [amounts] scaled to sum to exactly [total], each rounded down and the cents left over handed to the
 * largest fractions. The web's `apportionCents`, so every client shows the same lines.
 */
internal fun apportionCents(amounts: List<Int>, total: Int): List<Int> {
    val sum = amounts.sum()
    if (sum <= 0 || sum == total) return amounts
    val exact = amounts.map { it.toDouble() * total / sum }
    val shares = exact.map { kotlin.math.floor(it).toInt() }.toMutableList()
    var left = total - shares.sum()
    for (index in exact.indices.sortedWith(compareByDescending<Int> { exact[it] - kotlin.math.floor(exact[it]) }.thenBy { it })) {
        if (left <= 0) break
        shares[index] += 1
        left -= 1
    }
    return shares
}

/** What one place costs, as the way it is paid counts it: iPhone's `SessionBookingModel.PlaceCost`. */
sealed interface PlaceCost {
    /** Credits off the pass or membership paying: held, or bought with this booking. */
    data class Credits(val count: Int) : PlaceCost

    /** An unlimited membership: nothing more to count. */
    data object Included : PlaceCost

    /** The class's price, by card. */
    data class Price(val cents: Int) : PlaceCost
}
