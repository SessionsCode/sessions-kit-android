package website.sessions.buyer.ui.booking

import website.sessions.buyer.data.BookedGuest
import website.sessions.buyer.data.AddedGuests
import website.sessions.buyer.ui.session.addedGuestsWords
import website.sessions.buyer.ui.session.bleed
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material.icons.outlined.Map
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.MoreVert
import website.sessions.buyer.ui.sessions.BookingSummaryCard
import website.sessions.buyer.data.SeatReleaseQuote
import website.sessions.buyer.ui.sessions.TICKET_BAND_SUMMARY_LIMIT
import website.sessions.buyer.ui.sessions.SummaryAdjustmentLine
import website.sessions.buyer.ui.sessions.SummaryBlock
import website.sessions.buyer.ui.sessions.SummaryRule
import website.sessions.buyer.ui.sessions.DISABLED_ALPHA
import website.sessions.buyer.ui.sessions.summaryFrame
import website.sessions.buyer.ui.sessions.whenLine
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.resourceCard
import website.sessions.core.util.rememberDateFormatters
import website.sessions.core.util.stringsLocale
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.PersonAdd
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.initials
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import website.sessions.core.util.localizedFormatter
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.BackHandler
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import website.sessions.buyer.R
import website.sessions.buyer.ui.session.AgeRuleConfirmRow
import website.sessions.buyer.app.Deps
import website.sessions.core.design.Avatar
import website.sessions.core.design.cardBrandLabel
import website.sessions.core.R as CoreR
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.spotMapGroundBand
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.Toast
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationSheet
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.UserFacingException
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.Spacing
import website.sessions.core.design.SessionsCloseButton
import website.sessions.core.design.shareActionLabel
import website.sessions.core.design.LinkPreviewBubble
import website.sessions.core.design.ShareGlyph
import website.sessions.core.design.ShareWay
import website.sessions.core.design.SessionsShareSheet
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.model.AdmissionAge
import website.sessions.core.model.Id
import website.sessions.core.util.Money
import website.sessions.buyer.data.ManagedBooking
import website.sessions.buyer.data.ManagedTicket
import website.sessions.buyer.data.PickedSeat
import website.sessions.buyer.data.RefundShare
import website.sessions.buyer.data.refundDestinationKey
import website.sessions.buyer.data.RemainingCount
import website.sessions.buyer.data.of
import website.sessions.core.model.SeatAdditionBill
import website.sessions.core.design.SummaryArt
import website.sessions.core.design.SummaryArtTile
import website.sessions.core.design.SummaryLine
import website.sessions.core.design.SummaryPerson
import website.sessions.core.design.SummaryTray
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.core.design.CardBrandTile
import website.sessions.core.design.SummaryTrayScaffold
import website.sessions.core.vocabulary.Vocabulary
import website.sessions.core.design.SummaryToggleRow
import website.sessions.buyer.data.SeatAdditionQuote
import website.sessions.buyer.data.TicketType
import website.sessions.buyer.ui.reviews.ReviewSheet
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.checkout.CheckoutPaymentSection
import website.sessions.buyer.data.TestCard
import website.sessions.buyer.ui.sessions.SeatPicker
import website.sessions.buyer.ui.sessions.SessionBookingViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.format.TextStyle

/**
 * The viewer's own booking actions, held for the session screen's booking
 * card: [BookingDoorButton] beside its ⋮, [BookingManagementMenuItems] after
 * View, [BookingAttendance] under the calendar links, and
 * [BookingManagementSheets] once per screen for every sheet they open.
 */
@Stable
class BookingManagement internal constructor(internal val vm: BookingManagementViewModel) {
    internal var sheet: BookingSheet? by mutableStateOf(null)

    /**
     * The whole room with the booking's spots lit, opened from the check-in step (its stub's Spot
     * map, its ⋮): the session page's booked map presents it.
     */
    internal var showsSpotMap: Boolean by mutableStateOf(false)

    /** The ticket the tickets sheet opens on, when a ticket's stub opened it; read once as it opens. */
    internal var openingTicketId: Id? by mutableStateOf(null)

    /** The review sheet for the booking's business and staff is open. */
    internal var reviewing: Boolean by mutableStateOf(false)

    /**
     * The places the viewer booked for others on the same session, each with a check-in code of its
     * own: the check-in stub says "Check-in codes" and its sheet switches between them.
     */
    var guests: List<BookedGuest> by mutableStateOf(emptyList())

    /**
     * Whose booking this is when it isn't the viewer's — a guest's, on the just-booked view of a
     * place booked only for others, holding the other guests' codes in [guests]: the code switcher
     * and the stub name them where they'd say "You". Null for the viewer's own.
     */
    var holder: BookedGuest? by mutableStateOf(null)

    /** Opens Update booking; [addingGuest] stages one new place as it opens — the web's `addOnOpen`. */
    fun openUpdate(addingGuest: Boolean = false) {
        vm.prepareUpdate(addingGuest)
        sheet = BookingSheet.Update
    }

    /**
     * Invite a guest: joins this booking — Update booking, opened holding one new place — when the
     * session takes another guest; otherwise [otherwise] starts a booking of the guest's own.
     */
    fun inviteGuest(sessionAvailability: String?, otherwise: () -> Unit) {
        vm.inviteGuest(sessionAvailability, join = { sheet = BookingSheet.Update }, otherwise = otherwise)
    }
}

@Composable
fun rememberBookingManagement(bookingId: Id, onChanged: () -> Unit): BookingManagement {
    val container = Deps.current
    val vm: BookingManagementViewModel = viewModel(
        key = "booking-management-${bookingId.raw}",
        factory = viewModelFactory {
            initializer { BookingManagementViewModel(container.bookingManagement, container.sessionBooking, container.spotHolderKeys) }
        },
    )
    LaunchedEffect(bookingId) { vm.bind(bookingId, onChanged) }
    return remember(vm) { BookingManagement(vm) }
}

/** Whether the booking's actions have loaded, so its card won't grow when they do. */
@Composable
fun BookingManagement.isLoaded(): Boolean = vm.booking.collectAsState().value != null

/** What the viewer shows at the door: the check-in code, or a ticket order's tickets. */
@Composable
fun BookingDoorButton(management: BookingManagement) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    if (!b.showsDoorCode) return
    val brand = LocalBrandTheme.current
    IconButton(onClick = { management.sheet = if (b.showsTickets) BookingSheet.Tickets else BookingSheet.CheckIn }) {
        Icon(
            // A ticket is a performance's; anything else is shown as a code.
            if (b.showsTickets && b.isPerformance) Icons.Filled.ConfirmationNumber else Icons.Filled.QrCode2,
            contentDescription = stringResource(
                when {
                    b.showsTickets -> R.string.tickets_show_tickets
                    management.guests.isNotEmpty() -> R.string.check_in_menu_many
                    else -> R.string.check_in_menu
                },
            ),
            tint = brand.accentText,
        )
    }
}

/**
 * The check-in step's heading buttons: the code as a QR button when the booking has no spot for a
 * stub to show (or the tickets, for a party), and a ⋮ with what can be done at the door. The web's
 * `CheckInRowActions`, iPhone's `CheckInRowButtons`.
 */
@Composable
fun CheckInRowButtons(management: BookingManagement) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    if (!b.showsDoorCode) return
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (b.showsTickets || b.spotLabel == null) BookingDoorButton(management)
        Box {
            IconButton(onClick = { open = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.check_in_actions), tint = brand.surfacePrimaryTextSubdued)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = brand.surfacePrimaryBackground) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                when {
                                    b.showsTickets -> R.string.tickets_show_tickets
                                    management.guests.isNotEmpty() -> R.string.check_in_menu_many
                                    else -> R.string.check_in_menu
                                },
                            ),
                            color = brand.surfacePrimaryText,
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.QrCode2, contentDescription = null, tint = brand.surfacePrimaryText) },
                    onClick = {
                        open = false
                        management.sheet = if (b.showsTickets) BookingSheet.Tickets else BookingSheet.CheckIn
                    },
                )
                if (b.onSpotMap) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.session_booked_map_heading), color = brand.surfacePrimaryText) },
                        leadingIcon = { Icon(Icons.Outlined.Map, contentDescription = null, tint = brand.surfacePrimaryText) },
                        onClick = {
                            open = false
                            management.showsSpotMap = true
                        },
                    )
                }
                if (b.canChangeSpot) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (b.spotIsSeat) R.string.manage_change_seat else R.string.manage_change_spot), color = brand.surfacePrimaryText) },
                        leadingIcon = { Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = brand.surfacePrimaryText) },
                        onClick = {
                            open = false
                            management.sheet = BookingSheet.ChangeSpot
                        },
                    )
                }
            }
        }
    }
}

/**
 * The check-in code on the check-in step, as a small ticket stub: the code on its own white card,
 * its heading and, with guests' codes too, how many ("3 codes"), opening the full code. Whose codes
 * they are is the "Added" step's to say, so the stub never repeats the names. Every code's spot
 * follows ("PLACES 4, 6, 9"), never cut short: when it and the spot map's button don't share a
 * line, the button wraps under it. The web's `CheckInTimelineAction`. Nothing for a ticket order,
 * whose tickets each carry their own code.
 *
 * It hugs its content — at least [CheckInStubMinWidth], never wider than the column, leading
 * aligned — with the chevron at its own trailing edge.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckInStub(management: BookingManagement) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    if (!b.showsDoorCode || b.showsTickets) return
    val container = Deps.current
    val url = b.checkInUrl(container.environment.host) ?: return
    val brand = LocalBrandTheme.current
    val bitmap = remember(url) { runCatching { qrBitmap(url) }.getOrNull() }
    val guests = management.guests
    val words = addedGuestsWords()
    val heading = stringResource(if (guests.isEmpty()) R.string.check_in_heading else R.string.check_in_heading_many)
    // This booking's code and each guest's; with one, nothing to count.
    val caption = if (guests.isEmpty()) null else words.codes(guests.size + 1)
    val spots = AddedGuests.sortedSpots(listOf(b.spotLabel) + guests.map { it.spotLabel })
    Row(
        Modifier
            .widthIn(min = CheckInStubMinWidth)
            .width(IntrinsicSize.Max)
            // The booked page's resource-card surface, the payment and place cards' own.
            .resourceCard()
            .clickable(onClickLabel = stringResource(if (guests.isEmpty()) R.string.check_in_menu else R.string.check_in_menu_many)) {
                management.sheet = BookingSheet.CheckIn
            }
            .padding(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            bitmap?.let { Image(it, contentDescription = null, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxWidth()) }
        }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(heading, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            caption?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
            // Where the codes check in to, and the way to see it in the room: on one line while both
            // fit, else the button under the spots — the spots are never cut short.
            if (spots.isNotEmpty()) {
                val noun = when {
                    spots.size == 1 -> stringResource(if (b.spotIsSeat) R.string.tickets_seat else R.string.manage_spot)
                    else -> stringResource(if (b.spotIsSeat) CoreR.string.vocab_term_seat_other else CoreR.string.vocab_term_spot_other)
                }
                FlowRow(
                    Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(
                            noun.uppercase(),
                            style = SessionsType.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, letterSpacing = 0.6.sp),
                            color = brand.surfacePrimaryTextSubdued,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(spots.joinToString(", "), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    }
                    Row(
                        Modifier
                            .align(Alignment.CenterVertically)
                            .clip(brand.radii.roundShape)
                            .background(brand.surfacePrimaryText.copy(alpha = 0.08f))
                            .clickable { management.showsSpotMap = true }
                            .padding(horizontal = Spacing.sm, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Outlined.Map, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(14.dp))
                        Text(stringResource(R.string.session_booked_map_heading), style = SessionsType.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = brand.surfacePrimaryText, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = brand.surfacePrimaryTextSubdued,
        )
    }
}

/** A short stub never reads as a chip: it is at least this wide, and otherwise as wide as it needs. */
private val CheckInStubMinWidth = 280.dp

/** Update, Reschedule and Change spot, for the card's ⋮ menu right after View. */
@Composable
fun BookingManagementMenuItems(management: BookingManagement, close: () -> Unit) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    val brand = LocalBrandTheme.current
    val open = { sheet: BookingSheet -> close(); management.sheet = sheet }
    if (b.canUpdate) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.manage_update), color = brand.surfacePrimaryText) },
            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = brand.surfacePrimaryText) },
            onClick = { open(BookingSheet.Update) },
        )
    }
    if (b.canReschedule) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.manage_reschedule), color = brand.surfacePrimaryText) },
            leadingIcon = { Icon(Icons.Filled.EventRepeat, contentDescription = null, tint = brand.surfacePrimaryText) },
            onClick = { open(BookingSheet.Reschedule) },
        )
    }
    if (b.canChangeSpot) {
        DropdownMenuItem(
            text = { Text(stringResource(if (b.spotIsSeat) R.string.manage_change_seat else R.string.manage_change_spot), color = brand.surfacePrimaryText) },
            leadingIcon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = brand.surfacePrimaryText) },
            onClick = { open(BookingSheet.ChangeSpot) },
        )
    }
}

/**
 * The booking card's Write a review (or Update review): a thing to do with the
 * booking rather than a change to it, so it sits in the menu's Do group after
 * Invite a guest, apart from [BookingManagementMenuItems].
 */
@Composable
fun BookingReviewMenuItem(management: BookingManagement, close: () -> Unit) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    val brand = LocalBrandTheme.current
    // The web's account booking page: once there is someone to review and the session is over.
    if (b.canReview) {
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(if (b.reviewIsUpdate) R.string.booking_parity_review_update else R.string.booking_parity_review_write),
                    color = brand.surfacePrimaryText,
                )
            },
            leadingIcon = { Icon(Icons.Outlined.RateReview, contentDescription = null, tint = brand.surfacePrimaryText) },
            onClick = { close(); management.reviewing = true },
        )
    }
}

/**
 * "Rate {session}" on the booking card once the session is over — a star in
 * the accent tint, who to tell, and Write a review — until nothing is left
 * unreviewed. A design call: the web offers only the menu item.
 */
@Composable
fun BookingReviewPrompt(management: BookingManagement) {
    val booking by management.vm.booking.collectAsState()
    val b = booking
    // The last booking that offered it, so the card can animate out.
    var shown by remember { mutableStateOf<ManagedBooking?>(null) }
    if (b != null && b.promptsReview) shown = b
    val brand = LocalBrandTheme.current
    AnimatedVisibility(visible = b?.promptsReview == true, enter = sessionsEnter(), exit = sessionsExit()) {
        val p = shown ?: return@AnimatedVisibility
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(brand.radii.cardShape).background(brand.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = brand.accentText)
                }
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(stringResource(R.string.booking_parity_review_prompt_title, p.sessionName), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    // Whoever is first still to review: the business, or a staff member.
                    p.firstUnreviewed?.let {
                        Text(stringResource(R.string.booking_parity_review_prompt_body, it.name), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                    }
                }
            }
            SessionsButton(
                text = stringResource(R.string.booking_parity_review_write),
                variant = ButtonVariant.Secondary,
                onClick = { management.reviewing = true },
            )
        }
    }
}

/** "Attending", when the activity's reminders ask whether the viewer is coming. */
@Composable
fun BookingAttendance(management: BookingManagement) {
    val booking by management.vm.booking.collectAsState()
    val working by management.vm.working.collectAsState()
    val b = booking ?: return
    if (!b.showsAttendance) return
    AttendanceRow(b, enabled = !working) { coming -> management.vm.respondToAttendance(coming, b.businessName.orEmpty()) }
}

/** Every sheet the booking's actions open, and the toast that reports each change. */
@Composable
fun BookingManagementSheets(management: BookingManagement?, merchantName: String) {
    management ?: return
    val vm = management.vm
    val booking by vm.booking.collectAsState()
    val notice by vm.notice.collectAsState()
    val toasts = LocalToastCenter.current
    val noticeText = notice?.let { noticeText(it) }
    val critical = notice is BookingNotice.Raw
    LaunchedEffect(noticeText) {
        if (noticeText != null) {
            toasts.show(noticeText, tone = if (critical) Toast.Tone.Critical else Toast.Tone.Positive)
            vm.clearNotice()
        }
    }
    val b = booking ?: return
    // Update opens on what this reads ahead, at its size, rather than on a skeleton.
    LaunchedEffect(b.id, b.canUpdate) { vm.prefetchUpdate() }
    val close = {
        management.sheet = null
        management.openingTicketId = null
    }
    if (management.reviewing) {
        ReviewSheet(
            targets = b.reviewTargets,
            sessionId = b.sessionId,
            onDismiss = { management.reviewing = false },
            onFinished = { outcome ->
                management.reviewing = false
                vm.reviewed(outcome.message)
            },
        )
    }
    when (management.sheet) {
        BookingSheet.Update -> UpdateBookingSheet(vm, b, merchantName, close) { management.sheet = it }
        BookingSheet.Reschedule -> RescheduleSheet(vm, b, close)
        BookingSheet.ChangeSpot -> ChangeSpotSheet(vm, b, close)
        BookingSheet.CheckIn -> CheckInCodeSheet(b, management.guests, close, holder = management.holder)
        BookingSheet.Tickets -> TicketsSheet(vm, b, close, openingTicketId = management.openingTicketId)
        null -> Unit
    }
}

@Composable
private fun noticeText(notice: BookingNotice): String = when (notice) {
    is BookingNotice.Res -> stringResource(notice.res, *notice.args.toTypedArray())
    is BookingNotice.People -> stringResource(notice.res, pluralStringResource(R.plurals.manage_people, notice.count, notice.count))
    is BookingNotice.Raw -> notice.text?.takeIf { it.isNotBlank() } ?: stringResource(R.string.manage_error_generic)
    is BookingNotice.Joined -> notice.parts.map { noticeText(it) }.joinToString(" ")
}

/** "Attending": Coming / Not coming. */
@Composable
private fun AttendanceRow(booking: ManagedBooking, enabled: Boolean, onAnswer: (Boolean) -> Unit) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(R.string.attendance_row_label), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            listOf(true to R.string.attendance_coming, false to R.string.attendance_not_coming).forEach { (coming, label) ->
                val selected = booking.attendanceResponse == if (coming) "confirmed" else "declined"
                Row(
                    Modifier
                        .clip(brand.radii.roundShape)
                        .background(if (selected) brand.accent else brand.surfacePrimaryBackground)
                        .border(1.dp, if (selected) Color.Transparent else brand.surfacePrimaryBorder, brand.radii.roundShape)
                        .clickable(enabled = enabled && !selected) { onAnswer(coming) }
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (coming) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        tint = if (selected) brand.accentOn else brand.surfacePrimaryText,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(label), style = SessionsType.rowSubtitle, color = if (selected) brand.accentOn else brand.surfacePrimaryText)
                }
            }
        }
    }
}

// region Sheet chrome

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrandSheet(
    title: String,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    /** A checkout bar with its itemization in a tray it raises, in place of [footer]. */
    summary: SummaryTray? = null,
    summaryOpen: Boolean = false,
    onSummaryOpenChange: (Boolean) -> Unit = {},
    /**
     * A checkout bar drawn by the caller — its summary over a full-width action, as the booking
     * step's — raising [tray] the same way; in place of [summary].
     */
    bar: (@Composable () -> Unit)? = null,
    trayLabel: String? = null,
    trayEnabled: Boolean = false,
    /** Something is in flight: the tray's progress line runs along the bar (or the risen tray). */
    trayBusy: Boolean = false,
    tray: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfaceSecondaryBackground,
        shape = brandSheetShape(),
        // A sheet with a tray takes Back itself, so the tray's own handler, registered after this
        // one, puts the tray away first.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = summary == null && bar == null),
    ) {
        if (summary != null || bar != null) {
            BackHandler { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
        }
        Column(Modifier.fillMaxWidth().padding(bottom = if (summary == null && bar == null) Spacing.lg else 0.dp)) {
            // A visible way out beside the heading, never only a swipe.
            Row(Modifier.padding(start = Spacing.xs, end = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                SessionsCloseButton(onClick = onDismiss)
                Text(
                    title,
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.weight(1f),
                )
            }
            if (bar != null) {
                SummaryTrayScaffold(
                    open = summaryOpen,
                    onOpenChange = onSummaryOpenChange,
                    trayLabel = trayLabel,
                    tray = tray,
                    bar = bar,
                    modifier = Modifier.weight(1f, fill = false),
                    enabled = trayEnabled,
                    surface = brand.surfaceSecondaryBackground,
                    busy = trayBusy,
                ) {
                    Column(
                        Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        content = content,
                    )
                }
            } else if (summary != null) {
                SummaryTrayScaffold(
                    open = summaryOpen,
                    onOpenChange = onSummaryOpenChange,
                    summary = summary,
                    modifier = Modifier.weight(1f, fill = false),
                    surface = brand.surfaceSecondaryBackground,
                ) {
                    Column(
                        Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        content = content,
                    )
                }
            } else {
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    content = content,
                )
                footer?.let { Box(Modifier.padding(horizontal = Spacing.lg)) { it() } }
            }
        }
    }
}

@Composable
private fun Note(text: String, critical: Boolean = false) {
    val brand = LocalBrandTheme.current
    Text(text, style = SessionsType.caption, color = if (critical) brand.critical else brand.surfacePrimaryTextSubdued)
}

/** The quote as the booking's bill draws it, or null to keep a row per type. */
@Composable
private fun seatAdditionBill(quote: SeatAdditionQuote): SeatAdditionBill? {
    val quantityFormat = stringResource(R.string.manage_update_money_quantity)
    val taxWithRateFormat = stringResource(R.string.manage_update_money_tax_with_rate)
    val labels = SeatAdditionBill.Labels(
        subtotal = stringResource(R.string.manage_update_money_subtotal),
        dueNow = stringResource(R.string.manage_update_money_due_now),
        discount = stringResource(R.string.manage_update_money_discount),
        fee = stringResource(R.string.manage_update_money_fee),
        tax = stringResource(R.string.manage_update_money_tax),
        otherTax = stringResource(R.string.manage_update_money_other_tax),
        quantity = { quantity, amount -> String.format(quantityFormat, quantity, amount) },
        taxWithRate = { name, rate -> String.format(taxWithRateFormat, name, rate) },
    )
    val locale = LocalConfiguration.current.locales[0]
    return remember(quote, labels.subtotal, locale) {
        SeatAdditionBill.of(quote, labels, money = { money(it, quote.currency) }, rate = { SeatAdditionBill.formatRate(it, locale) })
    }
}

// endregion

// region Update booking

@Composable
private fun UpdateBookingSheet(
    vm: BookingManagementViewModel,
    booking: ManagedBooking,
    merchantName: String,
    onDismiss: () -> Unit,
    /** Change spot and Reschedule, quiet under the list: the booking's other changes. */
    switchTo: (BookingSheet) -> Unit,
) {
    LaunchedEffect(booking.id) { vm.startUpdate() }
    val s by vm.update.collectAsState()
    val brand = LocalBrandTheme.current
    val checkout = rememberStripeCheckout()
    val container = Deps.current
    // The seat map new tickets are picked on, under the session's own hold key.
    val picker: SessionBookingViewModel? = booking.sessionId?.let { sessionId ->
        viewModel(
            key = "add-seats-${sessionId.raw}",
            factory = viewModelFactory {
                initializer {
                    // Opens on the room as last kept (the booked map's own read at the least),
                    // so the map draws at its size on the first frame.
                    SessionBookingViewModel(container.sessionBooking, container.spotHolderKeys, opensOnKeptAnswer = true).also { it.useMultiPick() }
                }
            },
        )
    }
    val pickState = picker?.state?.collectAsState()?.value
    // The test card Update pays with at a business in test mode (every demo business).
    var testCard by rememberSaveable { mutableStateOf(TestCard.Success) }
    /** The itemized charge or refund, risen from the bar. */
    var showsSummary by remember { mutableStateOf(false) }
    val previewLoadingLabel = stringResource(R.string.manage_update_preview_loading)
    // Each place being added, in the list's order, with its name and the ticket type it is sold
    // at, numbered on from the booking's own places ("Guest 4", "Guest 5" after three), so no two
    // rows in the list or the tray share a name.
    val guestLabel = stringResource(R.string.manage_update_guest)
    val numberedGuest = stringResource(R.string.session_booking_party_guest)
    val guestName = { index: Int -> String.format(numberedGuest, newGuestNumber(index, booking.tickets.size)) }
    val addedPlaces: List<Pair<String, String?>> = when {
        s.addsSeats -> s.seatPicks.mapIndexed { index, seat -> guestName(index) to s.ticketTypes.firstOrNull { it.id == s.typeOf(seat) }?.name }
        s.ticketTypes.isEmpty() -> List(s.plainAdd) { guestName(it) to null }
        else -> s.ticketTypes.flatMap { type -> List(s.adding[type.id] ?: 0) { type.name } }.mapIndexed { index, type -> guestName(index) to type }
    }
    /** The guests on a line of the bill: those sold at its ticket type, or all when it is the only line. */
    fun guestsOn(line: String?, lines: Int): List<SummaryPerson> =
        addedPlaces.filter { lines <= 1 || line == null || it.second == line }.map { SummaryPerson(it.first) }
    val origin = container.origin
    // What leads the session's line, as the summary card leads: a show's poster, else the
    // business's mark; a class's instructor; else a calendar tile.
    val performance = s.session?.let { Vocabulary.activityIsPerformance(it.activityType) } == true
    val sessionArt: SummaryArt = s.session?.let { session ->
        session.posterUrl?.let { SummaryArt.Photo(absoluteAssetUrl(origin, it)) }
            ?: if (performance) {
                SummaryArt.Person(session.businessName, session.businessIconUrl?.let { url -> absoluteAssetUrl(origin, url) })
            } else {
                session.staff.firstOrNull()?.let { SummaryArt.Person(it.name, it.imageUrl?.let { url -> absoluteAssetUrl(origin, url) }) }
            }
    } ?: SummaryArt.Photo(null)
    val testMode = TestCard.isTestMode(s.session?.stripePublishableKey)
    val moneyLines: @Composable () -> Unit = {
        val previewLoading = previewLoadingLabel
        // A quote's own lines, as skeletons, while it is priced.
        val quoteSkeleton = @Composable {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.semantics { contentDescription = previewLoading },
            ) {
                Row {
                    SkeletonView(Modifier.size(40.dp))
                    Spacer(Modifier.width(Spacing.sm))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonView(Modifier.fillMaxWidth(0.6f).height(18.dp))
                        SkeletonView(Modifier.fillMaxWidth(0.35f).height(14.dp))
                    }
                }
                SkeletonView(Modifier.fillMaxWidth(0.9f).height(14.dp))
            }
        }
        val removes = s.removing.isNotEmpty()
        val adds = s.addedCount > 0
        // What giving places back returns, then what the new places cost — either, or both
        // one after the other — each quoted on its own — in one tinted card with its notes, as
        // iPhone's tray draws it.
        Column(Modifier.summaryFrame(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (removes) {
                val release = s.release
                if (release != null) {
                    // The rest of the party keeps its booking, said unless the new places' own
                    // note says what follows.
                    val additionNotes = adds && (booking.status == "waitlisted" || s.addition?.let { it.charged && it.amount > 0 } != true)
                    ReleaseLines(release, booking, s.removing, sessionArt, alone = !additionNotes, creditsBack = s.releaseCredits.back)
                } else if (s.quotingRelease) {
                    quoteSkeleton()
                } else if (s.releaseFailed) {
                    QuoteFailed { vm.requoteRelease() }
                }
            }
            if (removes && adds) SummaryRule()
            if (adds) {
                val addition = s.addition
                if (addition != null) {
            val addition = s.addition!!
            val bill = if (addition.charged) seatAdditionBill(addition) else null
            val adding = stringResource(R.string.booking_parity_adding)
            // What the added places come to, as the order's own bill: each type at its
            // price, then the fee, what came off and each tax, then what is due now.
            val adjustmentSection: (@Composable ColumnScope.() -> Unit)? = when {
                bill != null && bill.adjustments.isNotEmpty() -> {
                    {
                        SummaryAdjustmentLine(bill.subtotal.label, money(bill.subtotal.cents, addition.currency))
                        bill.adjustments.forEach { SummaryAdjustmentLine(it.label, money(it.cents, addition.currency), detail = it.detail, credit = it.cents < 0) }
                    }
                }
                bill == null && addition.charged && addition.tax > 0 -> {
                    { SummaryAdjustmentLine(stringResource(R.string.manage_update_money_tax), money(addition.tax, addition.currency)) }
                }
                else -> null
            }
            val plusGuests = pluralStringResource(R.plurals.manage_update_plus_guests, s.addedCount, s.addedCount)
            val covering = s.releaseCredits.covering
            // Each line of places led by the session's photo, with the guests it adds; what is
            // due led by the card that pays it.
            SummaryBlock(
                {
                    when {
                        bill != null -> bill.items.forEachIndexed { index, row ->
                            SummaryLine(
                                row.label,
                                money(row.cents, addition.currency),
                                sessionArt,
                                detail = row.detail,
                                people = guestsOn(addition.lines.getOrNull(index)?.name, addition.lines.size),
                            )
                        }
                        addition.charged -> addition.lines.forEach {
                            SummaryLine(
                                stringResource(R.string.manage_update_line, it.quantity, it.name),
                                money(it.amount, addition.currency),
                                sessionArt,
                                people = guestsOn(it.name, addition.lines.size),
                            )
                        }
                        // Nothing to pay: the session, with the guests it adds — and, when the
                        // places going back pay for them, that they do.
                        else -> SummaryLine(
                            s.session?.title ?: stringResource(R.string.manage_update_title),
                            stringResource(R.string.manage_update_no_charge),
                            sessionArt,
                            detail = when {
                                covering == 1 -> stringResource(R.string.manage_update_covered_by_releasing_one)
                                covering > 1 -> stringResource(R.string.manage_update_covered_by_releasing_other)
                                else -> listOf(plusGuests, adding).joinToString(" · ")
                            },
                            people = guestsOn(null, 1),
                        )
                    }
                },
                adjustmentSection,
                if (addition.charged) {
                    {
                        val dueLabel = bill?.due?.label ?: stringResource(R.string.manage_update_money_due_now)
                        // The brand is art on screen, so it is said aloud.
                        val dueSpoken = if (testMode) "$dueLabel, ${stringResource(CoreR.string.orders_card, cardBrandLabel(testCard.brand), testCard.last4)}" else dueLabel
                        Row(Modifier.clearAndSetSemantics { contentDescription = dueSpoken }, verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) { CardBrandTile(if (testMode) testCard.brand else null) }
                            Spacer(Modifier.width(Spacing.sm))
                            Column(Modifier.weight(1f)) {
                                // The card that pays; what it comes to is the bar's.
                                Text(
                                    dueLabel,
                                    style = SessionsType.rowTitleStrong,
                                    color = brand.surfacePrimaryText,
                                )
                                // The card's brand is its art beside it: under it, only its last four, as
                                // the refund line says where money goes back.
                                if (testMode) Text("•••• ${testCard.last4}", style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                            }
                        }
                    }
                } else {
                    null
                },
                framed = false,
            )
            // A charge's bill stands alone: that the confirmation is emailed is said once it
            // is paid, in the toast, as the booked screen says it of a new booking.
            when {
                booking.status == "waitlisted" -> Note(stringResource(R.string.manage_update_add_queued))
                !(addition.charged && addition.amount > 0) -> Note(stringResource(R.string.manage_update_add_free))
            }
                } else if (s.quotingAddition) {
                    quoteSkeleton()
                } else if (s.additionFailed) {
                    QuoteFailed { vm.requoteAddition() }
                }
            }
        }
    }
    LaunchedEffect(s.addsSeats) { if (s.addsSeats) booking.sessionId?.let { picker?.load(it.raw) } }
    LaunchedEffect(s.addsSeats, pickState?.picked, pickState?.holding) {
        if (s.addsSeats) {
            vm.setSeatPicks(pickState?.picked.orEmpty().map { PickedSeat(it.id, it.label, it.sectionName) }, settled = pickState?.holding != true)
        }
    }
    // Leaving without adding lets every seat picked here go; after an addition
    // the seats are the booking's, and nothing is released.
    // A paid addition still completing keeps its seats: its retry needs them.
    val paidPending = s.paidPurchase != null
    val dismiss = { if (!paidPending) picker?.releasePicks(); onDismiss() }
    val previewLoading = stringResource(R.string.manage_update_preview_loading)
    val people = @Composable { count: Int -> pluralStringResource(R.plurals.manage_people, count, count) }

    // Pay with the amount whenever the change charges the card, as every checkout's; else what
    // saving does — Remove, Add, or, doing both for nothing, Update booking.
    // Charging for the places added: the button says the amount, "Pay | $34.00", and the bar
    // never repeats it.
    val payAmount = s.addition?.takeIf { s.addedCount > 0 && !paidPending && it.charged && it.amount > 0 }
        ?.let { money(it.amount, it.currency) }
    val confirm = when {
        payAmount != null -> stringResource(R.string.product_card_checkout_pay)
        s.removing.isNotEmpty() && s.addedCount == 0 -> stringResource(R.string.manage_update_confirm, people(s.removing.size))
        s.addedCount > 0 && s.removing.isEmpty() -> stringResource(R.string.manage_update_confirm_add, people(s.addedCount))
        else -> stringResource(R.string.manage_update_title)
    }

    val changing = s.addedCount > 0 || s.removing.isNotEmpty()
    // The bar's line over its figure, as a new booking's bar names its basket: the tickets being
    // added ("1× Adult, 1× Student & senior"), "+1 guest", "−2 people", or the party as it stands.
    val addedBands = s.ticketTypes.mapNotNull { type ->
        val count = if (s.addsSeats) s.seatCount(type) else s.adding[type.id] ?: 0
        if (count > 0) type to count else null
    }
    val bandLine = addedBands.take(TICKET_BAND_SUMMARY_LIMIT)
        .map { (type, count) -> stringResource(R.string.session_booking_ticket_line, count, type.name) }
        .joinToString(", ")
    // Credits the new places spend at once never reach the pass: only what is left is "back",
    // and when they spend it all the pass covers them.
    val credits = s.releaseCredits
    val refundValue: String? = s.release?.let { release ->
        when {
            release.refundAmount > 0 -> stringResource(R.string.manage_update_back, money(release.refundAmount, booking.currency))
            credits.back > 0 -> stringResource(
                R.string.manage_update_back,
                pluralStringResource(R.plurals.session_booking_credit_count, credits.back, credits.back),
            )
            credits.covering > 0 -> stringResource(R.string.manage_update_covered)
            else -> stringResource(R.string.manage_update_no_charge)
        }
    }
    val plusGuests = pluralStringResource(R.plurals.manage_update_plus_guests, maxOf(1, s.addedCount), s.addedCount)
    val minusPeople = stringResource(R.string.manage_update_minus_people, people(maxOf(1, s.removing.size)))
    val charging = s.addedCount > 0 && !paidPending && s.addition?.let { it.charged && it.amount > 0 } == true
    val noCharge = stringResource(R.string.manage_update_no_charge)
    val barLabel = when {
        // Both at once, paying: the figure is the charge, so the line over it says what comes back.
        charging && s.removing.isNotEmpty() && refundValue != null && refundValue != noCharge -> refundValue
        // Both at once: "+1 guest, −2 people".
        s.addedCount > 0 && s.removing.isNotEmpty() -> stringResource(R.string.manage_update_change_both, plusGuests, minusPeople)
        s.addedCount > 0 && addedBands.isNotEmpty() -> {
            val rest = addedBands.size - TICKET_BAND_SUMMARY_LIMIT
            if (rest > 0) pluralStringResource(R.plurals.session_booking_ticket_bands_more, rest, bandLine, rest) else bandLine
        }
        s.addedCount > 0 -> pluralStringResource(R.plurals.manage_update_plus_guests, s.addedCount, s.addedCount)
        s.removing.isNotEmpty() -> minusPeople
        else -> people(booking.tickets.size)
    }
    // The bar's figure, never truncated: what adding comes to (the list price while the quote is
    // on its way), what comes back, or nothing before anything is staged.
    val barValue = when {
        // Both at once: what the card pays now leads, what comes back is the tray's; with nothing
        // to pay, what comes back is the figure.
        s.addedCount > 0 && s.removing.isNotEmpty() && refundValue != null &&
            s.addition?.let { !(it.charged && it.amount > 0) } == true -> refundValue
        s.addedCount > 0 -> s.addition?.let {
            if (it.charged && it.amount > 0) money(it.amount, it.currency) else stringResource(R.string.manage_update_no_charge)
        } ?: if (s.ticketTypes.isEmpty()) "" else money(addedBands.sumOf { (type, count) -> type.unitPrice * count }, booking.currency)
        s.removing.isNotEmpty() && refundValue != null -> refundValue
        else -> ""
    }
    // Pay (or Add, or Remove) keeps the tray up while it is made, its progress line running along
    // its top; a refusal puts it away, so the reason under it shows.
    LaunchedEffect(s.error) { if (s.error != null) showsSummary = false }
    val submit = {
        vm.submitUpdate(
            pay = { secret, key, account ->
                when (val outcome = checkout.awaitPayment(secret, key, merchantName, account, testCard)) {
                    CheckoutOutcome.Completed -> true
                    CheckoutOutcome.Canceled -> false
                    is CheckoutOutcome.Failed -> null.also { outcome.message }
                }
            },
            done = onDismiss,
            onAdded = { picker?.keepPicks() },
        )
    }
    BrandSheet(
        title = stringResource(R.string.manage_update_title),
        onDismiss = dismiss,
        // The booking step's bar, one layout for both: what the change comes to over the
        // full-width action. A tap on the summary raises the itemized charge or refund from the bar.
        bar = {
            UpdateBar(
                label = barLabel,
                // Beside a button that says no amount (Add, Remove), the bar's figure; beside Pay,
                // which says it, none.
                value = barValue.takeUnless { payAmount != null && it == payAmount },
                open = showsSummary,
                busy = s.submitting,
                enabled = changing,
                onToggle = { showsSummary = !showsSummary },
            ) {
                SessionsButton(
                    text = confirm,
                    trailing = payAmount,
                    // Red only when the change only takes places away.
                    variant = if (s.removing.isNotEmpty() && s.addedCount == 0) ButtonVariant.Destructive else ButtonVariant.Primary,
                    loading = s.submitting,
                    enabled = !s.submitting && !s.quoting && s.isQuoted && (s.removing.isNotEmpty() || s.addedCount > 0),
                    onClick = submit,
                )
            }
        },
        trayLabel = stringResource(R.string.session_booking_order_summary),
        trayEnabled = changing,
        // The change being made, never behind Stripe's own sheet.
        trayBusy = s.submitting && !checkout.isPresentingPayment,
        tray = { moneyLines() },
        summaryOpen = showsSummary,
        onSummaryOpenChange = { showsSummary = it },
    ) {
        // The same step as a new booking: what it is for, the room's map, who's coming, then
        // what it comes to.
        val chrome = LocalBusiness.current.chrome
        val formatters = rememberDateFormatters(chrome?.timezone)
        val session = s.session
        if (session == null) {
            // Nothing of the session kept yet: the booking's own card, and the map's loading
            // footprint where it will draw.
            BookingSummaryCard(
                title = booking.sessionName,
                whenLine = booking.startAt?.let { formatters.longDateTime(it, booking.endAt) }.orEmpty(),
                // Held for the venue and host line the session's own card carries, so the card
                // keeps its size when that lands.
                place = " ",
                businessName = booking.businessName.orEmpty(),
                businessIconUrl = booking.businessIconUrl,
            )
            if (booking.onSpotMap) MapPlaceholder(previewLoading)
        } else {
            // As a new booking's card: a show's poster, else the business's mark — never the
            // host's face; a class's staff.
            BookingSummaryCard(
                title = session.title,
                whenLine = session.whenLine(formatters, short = true),
                place = session.locationName,
                staff = if (performance) emptyList() else session.staff,
                posterUrl = session.posterUrl.takeIf { performance },
                businessName = session.businessName,
                businessIconUrl = session.businessIconUrl,
            )
        }
        val holding = pickState?.holding == true
        if (s.addsSeats && pickState != null && picker != null && (s.canAdd || s.seatPicks.isNotEmpty())) {
            // Picks apply as they're made: each tap holds one more seat for a new place, or lets
            // a picked one go.
            LaunchedEffect(s.pickCap) { picker.setPickCap(s.pickCap) }
            val mapEnabled = !paidPending
            // Laid out over the sheet's padding, so the map's ground runs to the sheet's edges.
            Box(Modifier.bleed(Spacing.lg).alpha(if (mapEnabled) 1f else 0.45f)) {
                // Still while a paid addition completes, its chips put away: its retry needs these
                // seats.
                SeatPicker(pickState, picker, header = false, readout = mapEnabled, enabled = mapEnabled, sheetInset = Spacing.lg)
            }
        } else if (s.addsSeats && pickState == null) {
            // The map's loading footprint until the picker opens on the room.
            MapPlaceholder(previewLoading)
        }
        // The new tickets, under the map as on a new booking: a stepper per type, no heading. At a
        // seated show each + picks a seat beside the party and each − lets one go.
        if (session != null && s.ticketTypes.isNotEmpty() && (s.canAdd || s.addedCount > 0)) {
            // The seat a + would pick, worked out once per map state rather than per row.
            val beside = remember(pickState) { picker?.seatBeside() }
            SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                Column(Modifier.animateContentSize()) {
                    s.ticketTypes.forEachIndexed { index, type ->
                        val value = if (s.addsSeats) s.seatCount(type) else s.adding[type.id] ?: 0
                        val room = (s.roomLeft ?: Int.MAX_VALUE) > s.addedCount
                        val canAdd = if (s.addsSeats) {
                            s.canAdd && !paidPending && !holding && room && beside != null
                        } else {
                            s.canAdd && value < s.ceiling(type)
                        }
                        StepperRow(
                            name = type.name,
                            price = money(type.unitPrice, booking.currency),
                            value = value,
                            canDecrease = value > 0 && !paidPending && !holding,
                            canIncrease = canAdd,
                        ) { next ->
                            when {
                                !s.addsSeats -> vm.setAdding(type, next)
                                next > value -> picker?.seatBeside()?.let { seat ->
                                    vm.stageSeatTicket(seat.id, type)
                                    picker?.toggleSeat(seat)
                                }
                                else -> picker?.seatAtEdge()?.let { seat ->
                                    s.seatPicks.firstOrNull { it.id == seat.id }?.let { vm.releaseSeatTicket(type, it) }
                                    picker?.toggleSeat(seat)
                                }
                            }
                        }
                        if (index < s.ticketTypes.lastIndex) HorizontalDivider(color = brand.surfacePrimaryBorder)
                    }
                }
            }
        }
        // Every row keeps the spot column when any place has a spot, so the pills line up.
        val spotColumn = booking.tickets.any { it.seatLabel != null } || s.addsSeats
        SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
            Column(Modifier.semantics { contentDescription = "" }) {
                booking.tickets.forEachIndexed { index, ticket ->
                    SeatRow(ticket, booking, s.removing, spotColumn = spotColumn) { vm.toggleRemoving(ticket) }
                    if (index < booking.tickets.lastIndex || s.addedCount > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                }
                // Each place being added: "Guest · Seat F12 · Adding", with Undo.
                val guest = { index: Int -> addedPlaces.getOrNull(index)?.first ?: guestLabel }
                if (s.addsSeats) {
                    s.seatPicks.forEachIndexed { index, seat ->
                        if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                        // What the place sells at; its seat is the pill, so it isn't said twice.
                        val typeName = s.ticketTypes.firstOrNull { it.id == s.typeOf(seat) }?.name
                        AddedPlaceRow(
                            name = guest(index),
                            detail = typeName ?: seat.sectionName,
                            spot = seat.label,
                            spotColumn = spotColumn,
                            removeEnabled = !paidPending && !holding,
                            removeLabel = stringResource(R.string.manage_update_remove_added_seat, guest(index), seat.label),
                            onRemove = { pickState?.picked?.firstOrNull { it.id == seat.id }?.let { picker?.toggleSeat(it) } },
                        )
                    }
                } else if (s.ticketTypes.isEmpty()) {
                    repeat(s.plainAdd) { index ->
                        if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                        AddedPlaceRow(
                            name = guest(index),
                            detail = null,
                            spotColumn = spotColumn,
                            removeEnabled = !paidPending,
                            removeLabel = stringResource(R.string.manage_update_remove_named, guest(index)),
                            onRemove = { vm.setAdding(null, s.plainAdd - 1) },
                        )
                    }
                } else {
                    var n = 0
                    s.ticketTypes.forEach { type ->
                        repeat(s.adding[type.id] ?: 0) {
                            if (n > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                            AddedPlaceRow(
                                name = guest(n),
                                detail = type.name,
                                spotColumn = spotColumn,
                                removeEnabled = !paidPending,
                                removeLabel = stringResource(R.string.manage_update_remove_named, guest(n)),
                                onRemove = { vm.setAdding(type, (s.adding[type.id] ?: 1) - 1) },
                            )
                            n++
                        }
                    }
                }
            }
        }
        // A plain place (no seats, no ticket types): Bring a guest, quiet, as on a new booking.
        if (session != null && !s.addsSeats && s.ticketTypes.isEmpty() && s.canAdd) {
            OutlinedButton(
                onClick = { vm.setAdding(null, s.plainAdd + 1) },
                shape = brand.radii.roundShape,
                border = BorderStroke(1.dp, brand.surfacePrimaryBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = brand.surfacePrimaryText),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text(stringResource(R.string.session_booking_party_add), style = SessionsType.rowTitle)
                Spacer(Modifier.weight(1f))
            }
        }
        // The booking's other changes, quiet, under who's coming.
        if (booking.canChangeSpot || booking.canReschedule) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                val quiet = ButtonDefaults.outlinedButtonColors(containerColor = brand.surfacePrimaryText.copy(alpha = 0.05f), contentColor = brand.surfacePrimaryText)
                val idle = s.removing.isEmpty() && s.addedCount == 0
                if (booking.canChangeSpot) {
                    OutlinedButton(onClick = { switchTo(BookingSheet.ChangeSpot) }, enabled = idle, colors = quiet, border = BorderStroke(1.dp, brand.surfacePrimaryBorder)) {
                        Text(stringResource(if (booking.spotIsSeat) R.string.manage_change_seat else R.string.manage_change_spot))
                    }
                }
                if (booking.canReschedule) {
                    OutlinedButton(onClick = { switchTo(BookingSheet.Reschedule) }, enabled = idle, colors = quiet, border = BorderStroke(1.dp, brand.surfacePrimaryBorder)) {
                        Text(stringResource(R.string.manage_reschedule))
                    }
                }
            }
        }
        if (session != null && (s.canAdd || s.addedCount > 0)) {
            s.roomLeft?.let { left ->
                val room = left - s.addedCount
                // "No room for more", or a small count of who else can join: "118 more can join" on a big show is noise.
                when {
                    room <= 0 -> Note(stringResource(R.string.manage_update_add_no_room))
                    RemainingCount.isShown(room) -> Note(pluralStringResource(R.plurals.manage_update_room_left, room, room))
                }
            }
        }

        // The web's Payment section, while the added places cost money the card pays now.
        val chargesCard = s.addedCount > 0 && !paidPending && s.addition?.let { it.charged && it.amount > 0 } == true
        AnimatedVisibility(visible = chargesCard, enter = sessionsEnter(), exit = sessionsExit()) {
            CheckoutPaymentSection(
                testMode = TestCard.isTestMode(s.session?.stripePublishableKey),
                testCard = testCard,
                onTestCardChange = { testCard = it },
                enabled = !s.submitting,
            )
        }
        (s.session?.admissionAge as? AdmissionAge.Minimum)
            ?.takeIf { booking.status == "confirmed" && s.addedCount > 0 && !paidPending }
            ?.let { age ->
                AgeRuleConfirmRow(
                    age = age,
                    tickets = booking.tickets.size + s.addedCount,
                    checked = s.ageRuleAccepted,
                    invalid = s.ageRuleInvalid,
                    nudge = s.ageRuleNudge,
                    onCheckedChange = vm::setAgeRuleAccepted,
                )
            }
        s.error?.let { Note(it.resolve(), critical = true) }
    }

}

/** "F12", "F12 and F13", "F12, F13 and F14". */
@Composable
private fun seatList(labels: List<String>): String = when (labels.size) {
    0 -> ""
    1 -> labels[0]
    else -> stringResource(R.string.alerts_list_and, labels.dropLast(1).joinToString(", "), labels.last())
}

/**
 * A place being added, as the party list reads it: a face, "Guest 3", what it is and "Adding", then
 * a small × before its pill that takes it off — so every row's pill keeps one column at the edge.
 */
@Composable
private fun AddedPlaceRow(
    name: String,
    detail: String?,
    removeEnabled: Boolean,
    removeLabel: String,
    onRemove: () -> Unit,
    /** The spot picked for it, in the spot column. */
    spot: String? = null,
    spotColumn: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Avatar(imageUrl = null, initials = initials(name), diameter = 32.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            Text(
                listOfNotNull(detail, stringResource(R.string.booking_parity_adding)).joinToString(" · "),
                style = SessionsType.caption,
                color = brand.positive,
            )
        }
        PartyRowButton(Icons.Filled.Close, removeLabel, enabled = removeEnabled, onClick = onRemove)
        if (spotColumn) PartySpotPill(spot)
    }
}

/**
 * A party row's small round control before its pill — × to take a place off, ↺ to keep one marked
 * to go — or its room kept empty, so the spot pills after it line up down the list as the web's
 * `PartyList` grid.
 */
@Composable
private fun PartyRowButton(icon: ImageVector?, label: String, enabled: Boolean = true, onClick: () -> Unit = {}) {
    val brand = LocalBrandTheme.current
    Box(Modifier.size(UpdateActionColumn), contentAlignment = Alignment.Center) {
        if (icon != null) {
            IconButton(onClick = onClick, enabled = enabled) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(brand.surfacePrimaryText.copy(alpha = 0.06f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (enabled) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryTextSubdued.copy(alpha = 0.4f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/** The room every party row keeps before its pill for its × or ↺. */
private val UpdateActionColumn = 48.dp

/**
 * Update booking's bar, laid out as the booking step's: what the change comes to ("1× Adult" over
 * "$34.00", "−1 person" over "$12.00 back") — a tap raises the itemization — over the full-width
 * action.
 */
@Composable
private fun UpdateBar(
    label: String,
    value: String?,
    open: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    busy: Boolean = false,
    action: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.md, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SummaryToggleRow(
                label = label,
                value = value?.takeIf { it.isNotEmpty() },
                open = open,
                onToggle = onToggle,
                enabled = enabled,
                onClickLabel = stringResource(R.string.session_booking_order_summary),
            )
            action()
        }
        // Off while the itemization stands on the bar (the two are one surface), or while the
        // progress line takes its place.
        val hairline by androidx.compose.animation.core.animateFloatAsState(
            if (open || busy) 0f else 1f,
            androidx.compose.animation.core.tween(160),
            label = "hairline",
        )
        HorizontalDivider(Modifier.align(Alignment.TopStart).alpha(hairline), color = brand.surfacePrimaryBorder)
    }
}

/** A place's spot as the booking step's pill, 44 × 28 on the trailing side; the same room kept when it has none. */
@Composable
private fun PartySpotPill(spot: String?) {
    val brand = LocalBrandTheme.current
    Box(Modifier.padding(start = Spacing.sm).size(width = 44.dp, height = 28.dp), contentAlignment = Alignment.Center) {
        if (spot != null) {
            Box(
                Modifier.matchParentSize().clip(brand.radii.roundShape).background(brand.accent).padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    spot,
                    style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    color = brand.accentOn,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

@Composable
private fun SeatRow(ticket: ManagedTicket, booking: ManagedBooking, removing: Set<Id>, spotColumn: Boolean = false, onToggle: () -> Unit) {
    val brand = LocalBrandTheme.current
    val marked = ticket.id in removing
    val isBooker = ticket.participantId != null && ticket.participantId == booking.bookerParticipantId
    val lastLeft = booking.tickets.size - removing.size <= 1 && !marked
    // A business can close giving places back (`buyerCancellation`): only the whole booking, or
    // nothing, which its staff then handle.
    val closedByPolicy = booking.status == "confirmed" && booking.buyerCancellation != "anyTickets"
    val locked = when {
        ticket.checkedIn -> stringResource(R.string.tickets_checked_in)
        closedByPolicy && booking.buyerCancellation == "none" ->
            stringResource(R.string.manage_update_locked_contact, booking.businessName.orEmpty())
        closedByPolicy && !isBooker -> stringResource(R.string.manage_update_locked_whole_booking)
        isBooker || lastLeft -> stringResource(R.string.manage_update_locked_booker)
        else -> null
    }
    val name = ticket.participantName ?: stringResource(R.string.manage_update_seat_unnamed, ticket.typeName ?: stringResource(R.string.manage_update_guest), ticket.number)
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        // A face on every place: the person's photo, else their initials or the place's number.
        Avatar(imageUrl = ticket.avatarUrl, initials = ticket.participantName?.let(::initials) ?: "${ticket.number}", diameter = 32.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = SessionsType.rowTitle,
                color = brand.surfacePrimaryText,
                textDecoration = if (marked) TextDecoration.LineThrough else null,
            )
            when {
                marked -> Text(stringResource(R.string.manage_update_removing), style = SessionsType.caption, color = brand.critical)
                locked != null -> Note(locked)
                ticket.participantName != null && ticket.typeName != null -> Note(ticket.typeName)
            }
        }
        // × marks the place to go, ↺ keeps it once marked — before the pill, in a room every row
        // keeps, so the pills line up at the trailing edge down the list.
        when {
            marked -> PartyRowButton(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.manage_update_keep, name), onClick = onToggle)
            locked == null -> PartyRowButton(Icons.Filled.Close, stringResource(R.string.manage_update_remove_named, name), onClick = onToggle)
            else -> PartyRowButton(null, "")
        }
        // The place's spot, as the booking step's pill, in its column whether or not it has one.
        if (spotColumn) PartySpotPill(ticket.seatLabel?.takeIf { !marked })
    }
}

/** A ticket type's stepper, as the booking step's ticket picker draws one: name and price, − count +. */
@Composable
private fun StepperRow(name: String, price: String?, value: Int, canDecrease: Boolean, canIncrease: Boolean, onChange: (Int) -> Unit) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            price?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
        }
        IconButton(onClick = { onChange(value - 1) }, enabled = canDecrease) {
            Icon(
                Icons.Filled.Remove,
                contentDescription = stringResource(R.string.manage_update_one_fewer, name),
                tint = if (canDecrease) brand.accent else brand.surfacePrimaryText.copy(alpha = DISABLED_ALPHA),
            )
        }
        Text("$value", style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
        IconButton(onClick = { onChange(value + 1) }, enabled = canIncrease) {
            Icon(
                Icons.Filled.Add,
                contentDescription = stringResource(R.string.manage_update_one_more, name),
                tint = if (canIncrease) brand.accent else brand.surfacePrimaryText.copy(alpha = DISABLED_ALPHA),
            )
        }
    }
}

/** An amount in [currency]; there is no default, so a currency is always named. */
private fun money(subunits: Int, currency: String): String = Money.format(subunits, currency)

/**
 * "Refund to •••• 4242" beside the card's own little card (its picture names
 * the brand), "Refund to gift card •••• ABCD", "Returned the way you paid"
 * (money the business took outside Sessions and hands back itself), or
 * "Refund".
 */
@Composable
private fun refundLabel(share: RefundShare): String =
    if (share.source == "external" && share.cardLast4 == null) {
        stringResource(R.string.manage_update_money_refund_external)
    } else {
        stringResource(R.string.manage_update_money_refund)
    }

/**
 * Where a refund goes, under "Refund", so the line never runs out of room beside its amount:
 * "•••• 4242" beside the card's own art (never the brand in words), the gift card's, or nothing.
 */
@Composable
private fun refundDetail(share: RefundShare): String? = when {
    share.cardLast4 != null -> "•••• ${share.cardLast4}"
    share.source == "giftCard" -> giftCardLast4(share)?.let { "•••• $it" } ?: stringResource(R.string.manage_update_money_refund_gift_card)
    else -> null
}

/**
 * The refund's shares with money in them, one per place it goes back to: a party paid for in two
 * charges on the same card is refunded in two, but reads as one line.
 */
/** The places going, grouped by the ticket type each was sold at, in the party's order; a place with no type goes under [guest]. */
internal fun goingByType(tickets: List<ManagedTicket>, guest: String): List<Pair<String, List<ManagedTicket>>> =
    tickets.groupBy { it.typeName ?: guest }.toList()

internal fun mergedRefunds(shares: List<RefundShare>): List<RefundShare> =
    shares.filter { it.amount > 0 }
        .withIndex()
        // A share that names no card or gift card keeps a line of its own.
        .groupBy { (index, share) -> refundDestinationKey(share) ?: "unnamed:$index" }
        .values.map { same -> same.first().value.copy(amount = same.sumOf { it.value.amount }) }

/**
 * Giving places back, in as few lines as it takes: one line for the places that go, with their
 * faces; one per place the money goes back to; what the pass gets back; and the policy's notes.
 */
@Composable
private fun ReleaseLines(
    release: SeatReleaseQuote,
    booking: ManagedBooking,
    removing: Set<Id>,
    sessionArt: SummaryArt,
    alone: Boolean,
    // The credits that really go back on the pass: less any the places added in the same
    // change spend ([ReleaseCredits]).
    creditsBack: Int = release.restoredCredits,
) {
    val brand = LocalBrandTheme.current
    val going = booking.tickets.filter { it.id in removing }
    val unnamed = @Composable { ticket: ManagedTicket ->
        stringResource(R.string.manage_update_seat_unnamed, ticket.typeName ?: stringResource(R.string.manage_update_guest), ticket.number)
    }
    val shares = mergedRefunds(release.refunds)
    val creditsLabel = if (creditsBack > 0) {
        pluralStringResource(R.plurals.session_booking_credit_count, creditsBack, creditsBack)
    } else {
        null
    }
    val removingLabel = stringResource(R.string.manage_update_removing)
    // The places that go, a line per ticket type as checkout draws the places bought — the type,
    // led by the session's picture, with the people under it — marked as going. The bar already
    // counts them.
    val guest = stringResource(R.string.manage_update_guest)
    val groups = goingByType(going, guest)
    val people = groups.map { (_, tickets) -> tickets.map { SummaryPerson(it.participantName ?: unnamed(it), it.avatarUrl) } }
    SummaryBlock(
        {
            groups.forEachIndexed { index, (name, _) ->
                SummaryLine(
                    name,
                    null,
                    sessionArt,
                    detail = removingLabel,
                    detailColor = brand.critical,
                    people = people[index],
                )
            }
        },
        if (release.collectedAmount > 0 && (shares.isNotEmpty() || release.refundAmount > 0) || creditsLabel != null || release.balanceReleased > 0) {
            {
                if (release.collectedAmount > 0) {
                    if (shares.isEmpty() && release.refundAmount > 0) {
                        SummaryLine(stringResource(R.string.manage_update_money_refund), money(release.refundAmount, booking.currency), SummaryArt.Card(null), credit = true)
                    }
                    shares.forEach {
                        val amount = money(it.amount, booking.currency)
                        val spoken = "${refundSpoken(it)}, $amount"
                        SummaryLine(
                            refundLabel(it),
                            amount,
                            refundArt(it),
                            Modifier.clearAndSetSemantics { contentDescription = spoken },
                            detail = refundDetail(it),
                            credit = true,
                        )
                    }
                }
                if (release.balanceReleased > 0) {
                    SummaryAdjustmentLine(stringResource(R.string.manage_update_money_released), money(release.balanceReleased, booking.currency))
                }
                creditsLabel?.let { SummaryLine(it, null, SummaryArt.Product(booking.businessName.orEmpty(), booking.businessIconUrl)) }
            }
        } else {
            null
        },
        framed = false,
    )
    if (release.collectedAmount > 0) {
        when {
            release.refundAmount == 0 -> Note(stringResource(R.string.manage_update_money_refund_none))
            release.refundAmount < release.collectedAmount ->
                Note(stringResource(R.string.manage_update_money_refund_policy, money(release.collectedAmount, booking.currency)))
        }
    }
    // With places coming too, the addition's own note says what follows.
    if (alone) Note(stringResource(if (booking.status == "waitlisted") R.string.manage_update_keeps_queued else R.string.manage_update_keeps))
}

/** A refund line read aloud, the card's brand in words since its picture says nothing: "Refund to Visa ending in 4242". */
@Composable
private fun refundSpoken(share: RefundShare): String {
    val last4 = share.cardLast4
    val giftLast4 = giftCardLast4(share)
    return when {
        last4 != null -> stringResource(
            R.string.manage_update_money_refund_to,
            share.cardBrand?.let { stringResource(CoreR.string.orders_card, cardBrandLabel(it), last4) } ?: "•••• $last4",
        )
        share.source == "giftCard" && giftLast4 != null ->
            stringResource(R.string.manage_update_money_refund_to, stringResource(CoreR.string.orders_gift_card, giftLast4))
        else -> refundLabel(share)
    }
}

/** The last four of the gift card's code, as every client shows a gift card. */
private fun giftCardLast4(share: RefundShare): String? = share.giftCardCode?.trim()?.takeIf { it.isNotEmpty() }?.takeLast(4)

/** A refund's picture: the card it goes back to, the gift card, or the money the business hands back itself. */
private fun refundArt(share: RefundShare): SummaryArt = when {
    share.cardLast4 != null -> SummaryArt.Card(share.cardBrand)
    share.source == "giftCard" -> SummaryArt.GiftCard
    share.source == "external" -> SummaryArt.Cash
    else -> SummaryArt.Card(null)
}

private fun initials(name: String) = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

// endregion

// region Reschedule

@Composable
private fun RescheduleSheet(vm: BookingManagementViewModel, booking: ManagedBooking, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    // The device's clock, as every session row reads (#4086): the days and times offered.
    val zone = java.time.ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val booked = booking.startAt?.atZone(zone)?.toLocalDate() ?: today
    var weekStart by remember { mutableStateOf(maxOf(today, booked.minusDays(3))) }
    var day by remember { mutableStateOf(maxOf(today, booked)) }
    var picked by remember { mutableStateOf<Instant?>(null) }
    val state by vm.reschedule.collectAsState()
    val locale = stringsLocale()
    val timeFormat = remember(locale) { localizedFormatter("jmm", zone, locale) }
    val whenFormat = remember(locale) { localizedFormatter("yMMMdjmm", zone, locale) }

    LaunchedEffect(weekStart) {
        vm.loadSlots(weekStart.atStartOfDay(zone).toInstant(), weekStart.plusDays(7).atStartOfDay(zone).toInstant())
    }

    BrandSheet(
        title = stringResource(R.string.reschedule_heading),
        onDismiss = onDismiss,
        footer = {
            SessionsButton(
                text = stringResource(R.string.reschedule_confirm),
                loading = state.moving,
                enabled = picked != null && !state.moving,
                onClick = { picked?.let { vm.moveTo(it, onDismiss) } },
            )
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { weekStart = maxOf(today, weekStart.minusDays(7)); day = weekStart; picked = null }, enabled = weekStart > today) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.reschedule_previous_week))
            }
            (0L until 7L).map { weekStart.plusDays(it) }.forEach { date ->
                val selected = date == day
                Column(
                    Modifier
                        .weight(1f)
                        .clip(brandFieldShape())
                        .background(if (selected) brand.accent else Color.Transparent)
                        .clickable { day = date; picked = null }
                        .padding(vertical = Spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val color = if (selected) brand.accentOn else brand.surfacePrimaryText
                    Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), style = SessionsType.caption, color = color)
                    Text("${date.dayOfMonth}", style = SessionsType.rowTitleStrong, color = color)
                }
            }
            IconButton(onClick = { weekStart = weekStart.plusDays(7); day = weekStart; picked = null }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.reschedule_next_week))
            }
        }

        val slots = state.slots
        when {
            state.failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Note(stringResource(R.string.reschedule_failed), critical = true)
                TextButton(onClick = {
                    vm.loadSlots(weekStart.atStartOfDay(zone).toInstant(), weekStart.plusDays(7).atStartOfDay(zone).toInstant())
                }) { Text(stringResource(R.string.manage_update_preview_retry)) }
            }
            slots == null -> Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                repeat(3) { SkeletonView(Modifier.weight(1f).height(40.dp)) }
            }
            else -> {
                val onDay = slots.filter { it.first.atZone(zone).toLocalDate() == day }
                if (onDay.isEmpty()) {
                    Text(stringResource(R.string.reschedule_no_times), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                } else {
                    onDay.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            row.forEach { (start, _) ->
                                val current = start == booking.startAt
                                val selected = start == picked
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = 40.dp)
                                        .clip(brandFieldShape())
                                        .background(if (selected) brand.accent else brand.surfacePrimaryBackground)
                                        .border(1.dp, if (current) brand.accent else brand.surfacePrimaryBorder, brandFieldShape())
                                        .clickable(enabled = !current) { picked = start },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        timeFormat.format(start),
                                        style = SessionsType.rowSubtitle,
                                        color = if (selected) brand.accentOn else brand.surfacePrimaryText,
                                    )
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        booking.reschedulableUntil?.let { until ->
            if (until <= Instant.now()) {
                Note(stringResource(R.string.reschedule_expired), critical = true)
            } else if (booking.startAt == null || until < booking.startAt) {
                Note(stringResource(R.string.reschedule_until, whenFormat.format(until)))
            }
        }

        val from = booking.startAt
        val to = picked
        if (from != null && to != null) {
            SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Row {
                        Text(stringResource(R.string.reschedule_move_from), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
                        Text(whenFormat.format(from), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, textDecoration = TextDecoration.LineThrough)
                    }
                    Row {
                        Text(stringResource(R.string.reschedule_move_to), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
                        Text(whenFormat.format(to), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    }
                }
            }
        }
        state.error?.let { Note(it.ifBlank { stringResource(R.string.reschedule_failed) }, critical = true) }
    }
}

// endregion

// region Change spot

@Composable
private fun ChangeSpotSheet(vm: BookingManagementViewModel, booking: ManagedBooking, onDismiss: () -> Unit) {
    val container = Deps.current
    val sessionId = booking.sessionId ?: return
    val picker: SessionBookingViewModel = viewModel(
        key = "change-spot-${sessionId.raw}",
        // One booking moves to one seat: a companion seat never brings its space.
        factory = viewModelFactory { initializer { SessionBookingViewModel(container.sessionBooking, container.spotHolderKeys, picksPairs = false) } },
    )
    LaunchedEffect(sessionId) { picker.load(sessionId.raw) }
    val s by picker.state.collectAsState()
    val working by vm.working.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    val seat = booking.spotIsSeat
    val held = s?.heldSeat

    BrandSheet(
        title = stringResource(if (seat) R.string.manage_change_seat else R.string.manage_change_spot),
        onDismiss = onDismiss,
        footer = {
            SessionsButton(
                text = held?.let { stringResource(R.string.change_spot_move_to, it.label) }
                    ?: stringResource(if (seat) R.string.change_spot_pick_seat else R.string.change_spot_pick_spot),
                loading = working,
                enabled = held != null && !working,
                onClick = {
                    val state = s ?: return@SessionsButton
                    val target = state.heldSeat ?: return@SessionsButton
                    vm.changeSpot(target.id, target.label, state.holderKey, onError = { error = it }, done = onDismiss)
                },
            )
        },
    ) {
        booking.spotLabel?.let {
            Text(
                stringResource(if (seat) R.string.change_spot_current_seat else R.string.change_spot_current_spot, it),
                style = SessionsType.rowTitle,
                color = LocalBrandTheme.current.surfacePrimaryText,
            )
        }
        val state = s
        if (state == null) SkeletonView(Modifier.fillMaxWidth().height(220.dp)) else Box(Modifier.bleed(Spacing.lg)) { SeatPicker(state, picker, sheetInset = Spacing.lg) }
        // On the device's clock, as iPhone's change-spot sheet and every session time read (#4086).
        booking.spotChangesUntil?.let { until ->
            Note(
                if (booking.startAt != null && until >= booking.startAt) stringResource(R.string.change_spot_note_until_start)
                else stringResource(
                    R.string.change_spot_note_until,
                    localizedFormatter("yMMMdjmm", java.time.ZoneId.systemDefault(), stringsLocale()).format(until),
                ),
            )
        }
        error?.let { Note(it.ifBlank { stringResource(R.string.manage_error_generic) }, critical = true) }
    }
}

// endregion

// region Check-in code and tickets

/** The check-in URL as a QR bitmap, at the highest error correction. */
fun qrBitmap(text: String, size: Int = 720): ImageBitmap {
    val matrix = QRCodeWriter().encode(
        text,
        BarcodeFormat.QR_CODE,
        size,
        size,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H, EncodeHintType.MARGIN to 1),
    )
    val pixels = IntArray(size * size) { index ->
        if (matrix.get(index % size, index / size)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * The check-in code with the business's brand icon at its centre — the mark
 * its header and app icon show — or its initials on the brand's fill when it
 * has none: iOS's `CheckInQRCode`, the web's centrepiece. The highest error
 * correction leaves room for it.
 */
@Composable
internal fun CheckInQr(url: String, description: String, booking: ManagedBooking, dimmed: Boolean = false, size: Dp = 260.dp) {
    val bitmap = remember(url) { runCatching { qrBitmap(url) }.getOrNull() }
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(Spacing.md)
            .alpha(if (dimmed) 0.4f else 1f)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxWidth())
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).padding(4.dp)) {
                Avatar(
                    imageUrl = booking.businessIconUrl,
                    initials = website.sessions.core.design.initials(booking.businessName.orEmpty()),
                    diameter = 52.dp,
                    brandFill = true,
                    rounded = true,
                )
            }
        } else {
            SkeletonView(Modifier.size(220.dp))
        }
    }
}

/** Turns the screen all the way up while a code is showing, and back after. */
@Composable
internal fun FullBrightness() {
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(activity) {
        val window = activity.window
        val previous = window.attributes.screenBrightness
        window.attributes = window.attributes.apply { screenBrightness = 1f }
        onDispose { window.attributes = window.attributes.apply { screenBrightness = previous } }
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun GoogleWalletButton(url: String?, shown: Boolean = true) {
    url ?: return
    val context = LocalContext.current
    // Hidden, it keeps its room — invisible, out of reach and unread — so what's above it holds still.
    Box(
        Modifier
            .alpha(if (shown) 1f else 0f)
            .then(if (shown) Modifier else Modifier.clearAndSetSemantics {}),
    ) {
        SessionsButton(
            text = stringResource(R.string.tickets_wallet_add_google),
            variant = ButtonVariant.Secondary,
            enabled = shown,
            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } },
        )
    }
}

/**
 * "Check-in code": the booking's one code, the spot under it the way a pass prints its seat, then the
 * wallet. With guests booked on bookings of their own, "Check-in codes" pages sideways through every
 * code the way the tickets sheet pages its passes — the viewer's own first, then each guest's — each
 * page naming whose code it is over the code, its spot under it, and "2 of 3". The wallet's button,
 * the viewer's own code's alone, keeps its room on every page so a swipe never moves the sheet.
 * iPhone's `CheckInCodeSheet`, the web's `CheckInQRSheet`.
 */
@Composable
private fun CheckInCodeSheet(
    booking: ManagedBooking,
    guests: List<BookedGuest>,
    onDismiss: () -> Unit,
    holder: BookedGuest? = null,
) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val words = addedGuestsWords()
    FullBrightness()
    // The viewer's own code first, then each guest's: "You", then their names ("Guest 1"…). A
    // guest's booking is checked in with its own code, as the viewer's is. Held by a guest (a place
    // booked only for others), every code is a guest's, the holder's first.
    val owners = AddedGuests.codeOwners(listOfNotNull(holder).map { it.name } + guests.map { it.name }, words, heldByGuest = holder != null)
    val total = guests.size + 1
    val pager = rememberPagerState { total }
    BrandSheet(
        title = stringResource(if (guests.isEmpty()) R.string.check_in_menu else R.string.check_in_menu_many),
        onDismiss = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            HorizontalPager(state = pager, pageSpacing = Spacing.md) { page ->
                val guest = guests.getOrNull(page - 1)
                // Named once there's more than one code, or for the guest whose own booking this is.
                val title = owners[page].first.takeIf { total > 1 || holder != null }
                SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.lg) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        if (title != null || total > 1) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(title.orEmpty(), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                                if (total > 1) Note(stringResource(R.string.tickets_position, page + 1, total))
                            }
                        }
                        val url = if (guest == null) booking.checkInUrl(container.environment.host) else booking.checkInUrl(container.environment.host, bookingId = guest.id)
                        val label = if (guest == null && holder == null) stringResource(R.string.check_in_qr_label) else stringResource(R.string.check_in_qr_label_guest, owners[page].first)
                        url?.let { CheckInQr(it, label, booking, size = 240.dp) }
                        (if (guest == null) booking.spotLabel else guest.spotLabel)?.let { spot ->
                            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
                                Text(
                                    stringResource(if (booking.spotIsSeat) R.string.tickets_seat else R.string.manage_spot).uppercase(),
                                    style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
                                    color = brand.surfacePrimaryTextSubdued,
                                    modifier = Modifier.alignByBaseline(),
                                )
                                Spacer(Modifier.width(Spacing.sm))
                                Text(spot, style = SessionsType.heroTitle, color = brand.surfacePrimaryText, modifier = Modifier.alignByBaseline())
                            }
                        }
                    }
                }
            }
            // The wallet pass is the viewer's own booking's: on a guest's page its room stays, empty, so
            // the sheet holds still.
            if (holder == null) GoogleWalletButton(booking.googleWalletUrl, shown = pager.currentPage == 0)
        }
    }
}

/**
 * A guest's own booking's actions — a child of the viewer's, booked for someone else — for the long-press
 * menu on its row in the booked timeline's "Added" step. What the door asks of them leads as the row's
 * View — a ticket order's Show tickets, or, when [offersCode] (no check-in step on the page stacks the
 * guests' codes), their check-in code — then Update, Reschedule and Change spot
 * ([BookingManagementMenuItems]), each opening the same sheet the viewer's own booking does. Never
 * Cancel: a guest's place is given back from Update. iPhone's `GuestActionsMenu`.
 */
@Composable
fun GuestBookingMenuItems(management: BookingManagement, offersCode: Boolean, close: () -> Unit) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    val brand = LocalBrandTheme.current
    b.guestDoorSheet(offersCode)?.let { door ->
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(if (door == BookingSheet.Tickets) R.string.tickets_show_tickets else R.string.check_in_menu),
                    color = brand.surfacePrimaryText,
                )
            },
            leadingIcon = {
                Icon(
                    if (door == BookingSheet.Tickets && b.isPerformance) Icons.Filled.ConfirmationNumber else Icons.Filled.QrCode2,
                    contentDescription = null,
                    tint = brand.surfacePrimaryText,
                )
            },
            onClick = { close(); management.sheet = door },
        )
    }
    BookingManagementMenuItems(management, close)
}

/** What the door asks of a guest, when their row's menu offers it: their tickets, or their code. */
internal fun ManagedBooking.guestDoorSheet(offersCode: Boolean): BookingSheet? = when {
    !showsDoorCode -> null
    showsTickets -> BookingSheet.Tickets
    offersCode -> BookingSheet.CheckIn
    else -> null
}

/** Whether a guest booking's long-press menu has anything in it: with nothing, the row has no menu. */
internal fun ManagedBooking.hasGuestMenu(offersCode: Boolean): Boolean =
    guestDoorSheet(offersCode) != null || canUpdate || canReschedule || canChangeSpot

private fun ManagedTicket.title(seatName: (String, String) -> String, ticketName: (Int) -> String): String = when {
    rowLabel != null && seatLabel != null -> seatName(rowLabel, seatLabel)
    !participantName.isNullOrBlank() -> participantName
    else -> ticketName(number)
}

@Composable
private fun TicketsSheet(vm: BookingManagementViewModel, booking: ManagedBooking, onDismiss: () -> Unit, openingTicketId: Id? = null) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    // In the order the stubs list them: row by row, seat by seat.
    val tickets = booking.tickets.sortedWith(TicketSeatOrder)
    // Opened from a ticket's stub: on that ticket.
    val pager = rememberPagerState(initialPage = tickets.indexOfFirst { it.id == openingTicketId }.coerceAtLeast(0)) { tickets.size }
    var emailing by remember { mutableStateOf<ManagedTicket?>(null) }
    var sharing by remember { mutableStateOf<ManagedTicket?>(null) }
    val confirm = rememberConfirmationState()
    val names = tickets.associate { t ->
        t.id to t.title({ r, s -> context.getString(R.string.tickets_seat_name, r, s) }, { context.getString(R.string.tickets_ticket_name, it) })
    }
    val shareText = stringResource(R.string.tickets_share_text, booking.sessionName)
    val stopBody = stringResource(R.string.tickets_share_stop_body)
    val stopLabel = stringResource(R.string.tickets_share_stop)
    FullBrightness()

    BrandSheet(title = stringResource(R.string.tickets_carousel), onDismiss = onDismiss) {
        HorizontalPager(state = pager, pageSpacing = Spacing.md) { page ->
            val ticket = tickets[page]
            val title = names[ticket.id].orEmpty()
            SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.lg) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                            ticket.typeName?.let { Note(it) }
                        }
                        if (ticket.shareUrl != null) StatusBadge(stringResource(R.string.tickets_share_shared), StatusTone.Accent)
                        if (!booking.isSharedWithViewer) {
                            TicketMenu(
                                ticket = ticket,
                                onShare = { sharing = ticket },
                                onStop = {
                                    confirm.request(
                                        ConfirmationRequest(
                                            title = context.getString(R.string.tickets_share_stop_heading, title),
                                            message = stopBody,
                                            confirmLabel = stopLabel,
                                            successMessage = context.getString(R.string.tickets_share_stopped_toast, title),
                                            failureMessage = context.getString(R.string.tickets_share_stop_failed, title),
                                            illustration = ConfirmIllustrationKind.Lock,
                                        ) { vm.stopSharingNow(ticket) },
                                    )
                                },
                            )
                        }
                    }
                    booking.checkInUrl(container.environment.host, ticket)?.let {
                        CheckInQr(it, stringResource(R.string.tickets_qr_label, page + 1, tickets.size), booking, dimmed = ticket.checkedIn)
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(if (ticket.checkedIn) R.string.tickets_checked_in else R.string.tickets_scan_hint),
                            style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.Medium),
                            color = if (ticket.checkedIn) brand.positive else brand.surfacePrimaryTextSubdued,
                            modifier = Modifier.weight(1f),
                        )
                        if (tickets.size > 1) Note(stringResource(R.string.tickets_position, page + 1, tickets.size))
                    }
                }
            }
        }
        // The whole order kept off the screen, in the web's order: the wallet, then the PDF.
        GoogleWalletButton(booking.ticketsGoogleWalletUrl)
        if (booking.ticketsPdfUrl != null) {
            val downloading by vm.downloadingPdf.collectAsState()
            val chooserTitle = stringResource(R.string.tickets_pdf_download)
            val storagePrefix = website.sessions.buyer.app.Deps.current.build.storagePrefix
            SessionsButton(
                text = stringResource(R.string.tickets_pdf_download),
                variant = ButtonVariant.Secondary,
                icon = Icons.Filled.Download,
                loading = downloading,
                enabled = !downloading,
                onClick = {
                    vm.downloadTicketsPdf(TicketPdfFiles.directory(context, storagePrefix)) { file ->
                        TicketPdfFiles.open(context, file, chooserTitle)
                    }
                },
            )
        }
    }

    // One Share for the ways a ticket goes out: its link, or an email.
    sharing?.let { ticket ->
        val title = names[ticket.id].orEmpty()
        SessionsShareSheet(
            ways = listOf(
                ShareWay("link", stringResource(R.string.tickets_share_share_link), ShareGlyph.Symbol(Icons.Filled.Share), shares = true) {
                    sharing = null
                    vm.shareTicket(ticket) { url ->
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "$shareText\n$url")
                        }
                        context.startActivity(Intent.createChooser(send, null))
                    }
                },
                ShareWay("email", stringResource(R.string.tickets_share_email), ShareGlyph.Symbol(Icons.Filled.Email)) {
                    sharing = null
                    emailing = ticket
                },
            ),
            onDismiss = { sharing = null },
            preview = { LinkPreviewBubble(title = "$shareText · $title", url = ticket.shareUrl) },
        )
    }
    emailing?.let { ticket ->
        SendTicketDialog(vm, ticket, names[ticket.id].orEmpty()) { emailing = null }
    }
    ConfirmationHost(confirm)
}

@Composable
private fun TicketMenu(ticket: ManagedTicket, onShare: () -> Unit, onStop: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.tickets_share_menu))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            // Elsewhere: one Share for the link and the email; End: Stop sharing, red.
            DropdownMenuItem(
                text = { Text(shareActionLabel()) },
                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                onClick = { open = false; onShare() },
            )
            if (ticket.shareUrl != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tickets_share_stop), color = LocalBrandTheme.current.critical) },
                    leadingIcon = { Icon(Icons.Filled.LinkOff, contentDescription = null, tint = LocalBrandTheme.current.critical) },
                    onClick = { open = false; onStop() },
                )
            }
        }
    }
}

@Composable
private fun SendTicketDialog(vm: BookingManagementViewModel, ticket: ManagedTicket, title: String, onDismiss: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val working by vm.working.collectAsState()
    val brand = LocalBrandTheme.current
    // The shared confirmation's shape, with the address field as its body;
    // a sheet with a field keeps the plain layout, so no spot illustration.
    ConfirmationSheet(
        illustration = null,
        title = stringResource(R.string.tickets_share_email),
        message = stringResource(R.string.tickets_share_email_note),
        confirmLabel = stringResource(R.string.tickets_share_send),
        busy = working,
        confirmEnabled = email.isNotBlank(),
        onConfirm = { vm.sendTicket(ticket, title, email.trim(), onError = { error = it }, done = onDismiss) },
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.tickets_share_email_label)) },
                singleLine = true,
                shape = brandFieldShape(),
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it.ifBlank { stringResource(R.string.manage_error_generic) }, style = SessionsType.caption, color = brand.critical) }
        }
    }
}

// endregion

/** A half of the change whose quote didn't come, in its own place, with Try again. */
@Composable
private fun QuoteFailed(retry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Note(stringResource(R.string.manage_update_preview_failed), critical = true)
        TextButton(onClick = retry) { Text(stringResource(R.string.manage_update_preview_retry)) }
    }
}

/**
 * The seat map's loading footprint, said aloud as loading: the skeleton itself is silent. In the
 * map's band, laid out over the sheet's padding as the picker that replaces it is, so the ground
 * doesn't change shape when the room comes (iPhone's `seatMapPlaceholder`).
 */
@Composable
private fun MapPlaceholder(loading: String) {
    Box(
        Modifier
            .bleed(Spacing.lg)
            .fillMaxWidth()
            .spotMapGroundBand(LocalBrandTheme.current)
            .padding(horizontal = Spacing.lg + Spacing.md, vertical = Spacing.md)
            .semantics { contentDescription = loading },
    ) {
        SkeletonView(Modifier.fillMaxWidth().height(160.dp))
    }
}
