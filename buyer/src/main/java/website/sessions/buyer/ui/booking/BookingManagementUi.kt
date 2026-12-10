package website.sessions.buyer.ui.booking

import website.sessions.buyer.ui.sessions.BookingSummaryCard
import website.sessions.buyer.ui.sessions.SummaryAdjustmentLine
import website.sessions.buyer.ui.sessions.SummaryBlock
import website.sessions.buyer.ui.sessions.SummaryTotalLine
import website.sessions.buyer.ui.sessions.whenLine
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.util.DateFormatters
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.BackHandler
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextDecoration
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
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/**
 * The viewer's own booking actions, held for the session screen's booking
 * card: [BookingDoorButton] beside its ⋮, [BookingManagementMenuItems] after
 * View, [BookingAttendance] under the calendar links, and
 * [BookingManagementSheets] once per screen for every sheet they open.
 */
@Stable
class BookingManagement internal constructor(internal val vm: BookingManagementViewModel) {
    internal var sheet: BookingSheet? by mutableStateOf(null)

    /** The review sheet for the booking's business and staff is open. */
    internal var reviewing: Boolean by mutableStateOf(false)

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
            if (b.showsTickets) Icons.Filled.ConfirmationNumber else Icons.Filled.QrCode2,
            contentDescription = stringResource(if (b.showsTickets) R.string.tickets_show_tickets else R.string.check_in_menu),
            tint = brand.accentText,
        )
    }
}

/**
 * The check-in code on the check-in step, as a small ticket stub: the code on its own white card,
 * and what it is for, opening the full code. The web's `CheckInTimelineAction`. Nothing for a
 * ticket order, whose tickets each carry their own code.
 */
@Composable
fun CheckInStub(management: BookingManagement) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    if (!b.showsDoorCode || b.showsTickets) return
    val container = Deps.current
    val url = b.checkInUrl(container.environment.host) ?: return
    val brand = LocalBrandTheme.current
    val bitmap = remember(url) { runCatching { qrBitmap(url) }.getOrNull() }
    val heading = stringResource(R.string.check_in_heading)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(brand.surfaceTertiaryBackground)
            .clickable(onClickLabel = stringResource(R.string.check_in_menu)) { management.sheet = BookingSheet.CheckIn }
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
            Text(stringResource(R.string.check_in_subheading), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = brand.surfacePrimaryTextSubdued,
        )
    }
}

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
    val close = { management.sheet = null }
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
        BookingSheet.CheckIn -> CheckInCodeSheet(b, close)
        BookingSheet.Tickets -> TicketsSheet(vm, b, close)
        null -> Unit
    }
}

@Composable
private fun noticeText(notice: BookingNotice): String = when (notice) {
    is BookingNotice.Res -> stringResource(notice.res, *notice.args.toTypedArray())
    is BookingNotice.People -> stringResource(notice.res, pluralStringResource(R.plurals.manage_people, notice.count, notice.count))
    is BookingNotice.Raw -> notice.text?.takeIf { it.isNotBlank() } ?: stringResource(R.string.manage_error_generic)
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
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = summary == null),
    ) {
        if (summary != null) {
            BackHandler { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
        }
        Column(Modifier.fillMaxWidth().padding(bottom = if (summary == null) Spacing.lg else 0.dp)) {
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
            if (summary != null) {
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
                initializer { SessionBookingViewModel(container.sessionBooking, container.spotHolderKeys).also { it.useMultiPick() } }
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
    // What leads the session's line: its poster or cover, else who runs it, else a calendar tile.
    val sessionArt: SummaryArt = s.session?.let { session ->
        session.posterUrl?.let { SummaryArt.Photo(absoluteAssetUrl(origin, it)) }
            ?: session.staff.firstOrNull()?.let { SummaryArt.Person(it.name, it.imageUrl?.let { url -> absoluteAssetUrl(origin, url) }) }
    } ?: SummaryArt.Photo(null)
    val testMode = TestCard.isTestMode(s.session?.stripePublishableKey)
    val moneyLines: @Composable () -> Unit = {
        val previewLoading = previewLoadingLabel
        when {
            // The quote's own lines, as skeletons, while it is priced.
            s.quoting -> Column(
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
            s.quoteFailed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Note(stringResource(R.string.manage_update_preview_failed), critical = true)
                TextButton(onClick = { vm.requote() }) { Text(stringResource(R.string.manage_update_preview_retry)) }
            }
            s.release != null -> {
                val release = s.release!!
                // The change as one block, as the booking's own summary: who is going ("Alex ·
                // Spot 6 — Removing"), where the money goes, and what comes back as the total.
                val removed = booking.tickets.filter { it.id in s.removing }
                val shares = release.refunds.filter { it.amount > 0 }
                val adjustments = buildList {
                    if (release.balanceReleased > 0) add(stringResource(R.string.manage_update_money_released) to money(release.balanceReleased, booking.currency))
                }
                val back = when {
                    release.refundAmount > 0 -> stringResource(R.string.manage_update_back, money(release.refundAmount, booking.currency))
                    release.restoredCredits > 0 -> stringResource(
                        R.string.manage_update_back,
                        pluralStringResource(R.plurals.session_booking_credit_count, release.restoredCredits, release.restoredCredits),
                    )
                    else -> stringResource(R.string.manage_update_no_charge)
                }
                val removingLabel = stringResource(R.string.manage_update_removing)
                val unnamed = @Composable { ticket: ManagedTicket ->
                    stringResource(R.string.manage_update_seat_unnamed, ticket.typeName ?: stringResource(R.string.manage_update_guest), ticket.number)
                }
                val spotName = @Composable { label: String ->
                    stringResource(if (booking.spotIsSeat) R.string.session_booking_seat else R.string.session_booking_spot, label)
                }
                val adjustmentSection: (@Composable ColumnScope.() -> Unit)? = if (adjustments.isEmpty()) null else {
                    { adjustments.forEach { (label, value) -> SummaryAdjustmentLine(label, value) } }
                }
                val creditsLabel = if (release.restoredCredits > 0) {
                    pluralStringResource(R.plurals.session_booking_credit_count, release.restoredCredits, release.restoredCredits)
                } else {
                    null
                }
                SummaryBlock(
                    {
                        // Each place given back, with its person.
                        removed.forEach { ticket ->
                            val name = ticket.participantName ?: unnamed(ticket)
                            SummaryLine(
                                label = listOfNotNull(name, ticket.seatLabel?.let { spotName(it) }).joinToString(" · "),
                                value = null,
                                art = SummaryArt.Person(ticket.participantName ?: "${ticket.number}", ticket.avatarUrl),
                                detail = removingLabel,
                                detailColor = brand.critical,
                            )
                        }
                    },
                    // Where the money goes back: each card by its brand's art and last four, a gift
                    // card; what goes back on the pass as the pass's own mini card.
                    if (release.collectedAmount > 0 && shares.size > 1 || creditsLabel != null) {
                        {
                            if (release.collectedAmount > 0 && shares.size > 1) {
                                shares.forEach {
                                    val amount = money(it.amount, booking.currency)
                                    val spoken = "${refundSpoken(it)}, $amount"
                                    SummaryLine(
                                        refundLabel(it),
                                        amount,
                                        refundArt(it),
                                        Modifier.clearAndSetSemantics { contentDescription = spoken },
                                        credit = true,
                                    )
                                }
                            }
                            creditsLabel?.let { SummaryLine(it, null, SummaryArt.Product(booking.businessName.orEmpty(), booking.businessIconUrl)) }
                        }
                    } else {
                        null
                    },
                    adjustmentSection,
                    {
                        if (shares.size == 1) {
                            // It all goes back one way: the total is that way's line, drawn as
                            // that way is — a card's brand, the gift card, or the cash the
                            // business hands back — as iPhone's sheet draws it.
                            val spoken = "${refundSpoken(shares.first())}, $back"
                            Row(Modifier.clearAndSetSemantics { contentDescription = spoken }, verticalAlignment = Alignment.CenterVertically) {
                                SummaryArtTile(refundArt(shares.first()))
                                Spacer(Modifier.width(Spacing.sm))
                                Box(Modifier.weight(1f)) { SummaryTotalLine(refundLabel(shares.first()), back) }
                            }
                        } else {
                            SummaryTotalLine(stringResource(R.string.session_booking_total), back)
                        }
                    },
                )
                if (release.collectedAmount > 0) {
                    when {
                        release.refundAmount == 0 -> Note(stringResource(R.string.manage_update_money_refund_none))
                        release.refundAmount < release.collectedAmount ->
                            Note(stringResource(R.string.manage_update_money_refund_policy, money(release.collectedAmount, booking.currency)))
                    }
                }
                Note(stringResource(if (booking.status == "waitlisted") R.string.manage_update_keeps_queued else R.string.manage_update_keeps))
            }
            s.addition != null -> {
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
                            else -> SummaryLine(
                                s.session?.title ?: stringResource(R.string.manage_update_title),
                                stringResource(R.string.manage_update_no_charge),
                                sessionArt,
                                detail = listOf(plusGuests, adding).joinToString(" · "),
                                people = guestsOn(null, 1),
                            )
                        }
                    },
                    adjustmentSection,
                    if (addition.charged) {
                        {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) { CardBrandTile(if (testMode) "visa" else null) }
                                Spacer(Modifier.width(Spacing.sm))
                                Column(Modifier.weight(1f)) {
                                    if (bill != null) {
                                        SummaryTotalLine(bill.due.label, money(bill.due.cents, addition.currency))
                                    } else {
                                        SummaryTotalLine(stringResource(R.string.manage_update_money_due_now), money(addition.amount, addition.currency))
                                    }
                                    if (testMode) Text(testCard.cardLine, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                                }
                            }
                        }
                    } else {
                        null
                    },
                )
                // A charge's bill stands alone: that the confirmation is emailed is said once it
                // is paid, in the toast, as the booked screen says it of a new booking.
                when {
                    booking.status == "waitlisted" -> Note(stringResource(R.string.manage_update_add_queued))
                    !(addition.charged && addition.amount > 0) -> Note(stringResource(R.string.manage_update_add_free))
                }
            }
        }
    }
    LaunchedEffect(s.addsSeats) { if (s.addsSeats) booking.sessionId?.let { picker?.load(it.raw) } }
    LaunchedEffect(s.addsSeats, pickState?.picked) {
        if (s.addsSeats) vm.setSeatPicks(pickState?.picked.orEmpty().map { PickedSeat(it.id, it.label, it.sectionName) })
    }
    // Leaving without adding lets every seat picked here go; after an addition
    // the seats are the booking's, and nothing is released.
    // A paid addition still completing keeps its seats: its retry needs them.
    val paidPending = s.paidPurchase != null
    val dismiss = { if (!paidPending) picker?.releasePicks(); onDismiss() }
    val previewLoading = stringResource(R.string.manage_update_preview_loading)
    val people = @Composable { count: Int -> pluralStringResource(R.plurals.manage_people, count, count) }

    val confirm = when {
        s.removing.isNotEmpty() -> stringResource(R.string.manage_update_confirm, people(s.removing.size))
        // The bar already names the places; its button is Pay, with the amount, as every checkout's.
        s.addedCount > 0 && !paidPending && s.addition?.let { it.charged && it.amount > 0 } == true ->
            stringResource(R.string.checkout_pay_amount, money(s.addition!!.amount, s.addition!!.currency))
        s.addedCount > 0 -> stringResource(R.string.manage_update_confirm_add, people(s.addedCount))
        else -> stringResource(R.string.manage_update_title)
    }

    val changing = s.addedCount > 0 || s.removing.isNotEmpty()
    // The bar's quiet line: seats the map holds for the buyer ("2 spots held for you", never a
    // countdown), else what a removal or a free addition comes to, else the change in places
    // ("+1 guest"), else nothing — the session's name says enough on its own.
    val barDetail = when {
        s.addsSeats && s.seatPicks.isNotEmpty() && !paidPending -> stringResource(
            R.string.place_hold_held_for_you,
            pluralStringResource(R.plurals.place_hold_spots, s.seatPicks.size, s.seatPicks.size),
        )
        // A removal, or an addition that costs nothing, keeps what it comes to in view ("$12.00
        // back", "No charge"): the button only names the places. A charge's amount is on Pay.
        s.removing.isNotEmpty() && s.release != null -> {
            val release = s.release!!
            when {
                release.refundAmount > 0 -> stringResource(R.string.manage_update_back, money(release.refundAmount, booking.currency))
                release.restoredCredits > 0 -> stringResource(
                    R.string.manage_update_back,
                    pluralStringResource(R.plurals.session_booking_credit_count, release.restoredCredits, release.restoredCredits),
                )
                else -> stringResource(R.string.manage_update_no_charge)
            }
        }
        s.addedCount > 0 && s.addition?.let { !(it.charged && it.amount > 0) } == true ->
            pluralStringResource(R.plurals.manage_update_plus_guests, s.addedCount, s.addedCount) + " · " +
                stringResource(R.string.manage_update_no_charge)
        s.addedCount > 0 -> pluralStringResource(R.plurals.manage_update_plus_guests, s.addedCount, s.addedCount)
        s.removing.isNotEmpty() -> "−" + people(s.removing.size)
        else -> null
    }
    BrandSheet(
        title = stringResource(R.string.manage_update_title),
        onDismiss = dismiss,
        // The booking step's bar: the session and the change in places beside the one action; a
        // tap on the summary raises the itemized charge or refund from the bar.
        summary = SummaryTray(
            title = s.session?.title ?: stringResource(R.string.manage_update_title),
            detail = barDetail,
            enabled = changing,
            trayLabel = stringResource(R.string.session_booking_order_summary),
            hint = stringResource(R.string.session_booking_order_summary_show),
            tray = { moneyLines() },
            action = {
                SessionsButton(
                    text = confirm,
                    variant = if (s.removing.isEmpty()) ButtonVariant.Primary else ButtonVariant.Destructive,
                    loading = s.submitting,
                    fullWidth = false,
                    enabled = !s.submitting && !s.quoting && (s.removing.isNotEmpty() || s.addedCount > 0),
                    onClick = {
                        showsSummary = false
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
                    },
                )
            },
        ),
        summaryOpen = showsSummary,
        onSummaryOpenChange = { showsSummary = it },
    ) {
        // The same step as a new booking: what it is for, the room's map, who's coming, then
        // what it comes to.
        val chrome = LocalBusiness.current.chrome
        val formatters = remember(chrome?.timezone) { DateFormatters(chrome?.timezone) }
        val session = s.session
        if (session == null) {
            SkeletonView(Modifier.fillMaxWidth().height(84.dp))
        } else {
            BookingSummaryCard(
                title = session.title,
                whenLine = session.whenLine(formatters),
                place = session.locationName,
                staff = session.staff,
                businessName = session.businessName,
                businessIconUrl = session.businessIconUrl,
            )
        }
        val holding = pickState?.holding == true
        if (s.addsSeats && pickState != null && picker != null && (s.canAdd || s.seatPicks.isNotEmpty())) {
            // Picks apply as they're made: each tap holds one more seat for a new place, or lets
            // a picked one go.
            LaunchedEffect(s.pickCap) { picker.setPickCap(s.pickCap) }
            Box(Modifier.alpha(if (s.removing.isEmpty() && !paidPending) 1f else 0.45f)) {
                SeatPicker(pickState, picker, header = false)
            }
        }
        // Every row keeps the spot column when any place has a spot, so the pills line up.
        val spotColumn = booking.tickets.any { it.seatLabel != null } || s.addsSeats
        SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
            Column(Modifier.semantics { contentDescription = "" }) {
                booking.tickets.forEachIndexed { index, ticket ->
                    SeatRow(ticket, booking, s.removing, spotColumn = spotColumn) {
                        // One kind of change at a time: marking a place lets the picked seats go.
                        if (ticket.id !in s.removing) picker?.releasePicks()
                        vm.toggleRemoving(ticket)
                    }
                    if (index < booking.tickets.lastIndex || s.addedCount > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                }
                // Each place being added: "Guest · Seat F12 · Adding", with Undo.
                val guest = { index: Int -> addedPlaces.getOrNull(index)?.first ?: guestLabel }
                if (s.addsSeats) {
                    s.seatPicks.forEachIndexed { index, seat ->
                        if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                        AddedPlaceRow(
                            name = guest(index),
                            detail = seat.sectionName,
                            spot = seat.label,
                            spotColumn = spotColumn,
                            undoEnabled = !paidPending && !holding,
                            onUndo = { pickState?.picked?.firstOrNull { it.id == seat.id }?.let { picker?.toggleSeat(it) } },
                        ) {
                            if (s.ticketTypes.size >= 2) {
                                AddedSeatRow(
                                    seat = seat,
                                    types = s.ticketTypes,
                                    selected = s.typeOf(seat),
                                    currency = booking.currency,
                                    changesEnabled = !paidPending,
                                    undoEnabled = false,
                                    onType = { vm.setSeatType(seat, it) },
                                    onUndo = {},
                                    typeOnly = true,
                                )
                            }
                        }
                    }
                } else if (s.ticketTypes.isEmpty()) {
                    repeat(s.plainAdd) { index ->
                        if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                        AddedPlaceRow(
                            name = guest(index),
                            detail = null,
                            spotColumn = spotColumn,
                            undoEnabled = !paidPending,
                            onUndo = { vm.setAdding(null, s.plainAdd - 1) },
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
                                undoEnabled = !paidPending,
                                onUndo = { vm.setAdding(type, (s.adding[type.id] ?: 1) - 1) },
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
                enabled = s.removing.isEmpty(),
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
        // Typed tickets with no map: a stepper per type, as the booking step's ticket picker.
        if (session != null && !s.addsSeats && s.ticketTypes.isNotEmpty() && (s.canAdd || s.addedCount > 0)) {
            SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                Column {
                    s.ticketTypes.forEachIndexed { index, type ->
                        StepperRow(type.name, money(type.unitPrice, booking.currency), s.adding[type.id] ?: 0, s.removing.isEmpty()) { vm.setAdding(type, it) }
                        if (index < s.ticketTypes.lastIndex) HorizontalDivider(color = brand.surfacePrimaryBorder)
                    }
                }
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
 * A seat picked for a new ticket: "Seat F12" with Undo, then its ticket type —
 * a menu ("Adult · $25 ▾") when there are two or more, else the price — and
 * "Adding" (with its section when the house has several) in the positive colour.
 */
@Composable
private fun AddedSeatRow(
    seat: PickedSeat,
    types: List<TicketType>,
    selected: Id?,
    currency: String,
    changesEnabled: Boolean,
    undoEnabled: Boolean,
    onType: (TicketType) -> Unit,
    onUndo: () -> Unit,
    /** Only the ticket type menu, under an added place's own row. */
    typeOnly: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    val type = types.firstOrNull { it.id == selected } ?: types.firstOrNull()
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = if (typeOnly) 0.dp else Spacing.sm)) {
        if (!typeOnly) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.session_booking_seat, seat.label),
                style = SessionsType.rowTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onUndo, enabled = undoEnabled) {
                Text(stringResource(R.string.manage_update_undo), color = if (undoEnabled) brand.accent else brand.surfacePrimaryTextSubdued)
            }
        }
        if (types.size >= 2 && type != null) {
            val typeLabel = stringResource(R.string.booking_parity_seat_ticket_type, seat.label)
            Box {
                Row(
                    Modifier
                        .clip(brandFieldShape())
                        .clickable(enabled = changesEnabled) { menuOpen = true }
                        .semantics { contentDescription = typeLabel }
                        .padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.booking_parity_type_option, type.name, money(type.unitPrice, currency)),
                        style = SessionsType.rowSubtitle,
                        color = if (changesEnabled) brand.surfacePrimaryText else brand.surfacePrimaryTextSubdued,
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = brand.surfacePrimaryBackground) {
                    types.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.booking_parity_type_option, option.name, money(option.unitPrice, currency)), color = brand.surfacePrimaryText) },
                            leadingIcon = if (option.id == type.id) {
                                { Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentText) }
                            } else null,
                            onClick = { menuOpen = false; onType(option) },
                        )
                    }
                }
            }
        } else if (type != null) {
            Text(money(type.unitPrice, currency), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
        }
        if (!typeOnly) Text(
            listOfNotNull(stringResource(R.string.booking_parity_adding), seat.sectionName).joinToString(" · "),
            style = SessionsType.caption,
            color = brand.positive,
        )
    }
}

/** A place being added, as the party list reads it: a face, "Guest 3", what it is and "Adding", Undo. */
@Composable
private fun AddedPlaceRow(
    name: String,
    detail: String?,
    undoEnabled: Boolean,
    onUndo: () -> Unit,
    /** The spot picked for it, in the spot column. */
    spot: String? = null,
    spotColumn: Boolean = false,
    below: @Composable () -> Unit = {},
) {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
            if (spotColumn) PartySpotPill(spot)
            Box(Modifier.width(UpdateActionColumn), contentAlignment = Alignment.CenterEnd) {
                TextButton(onClick = onUndo, enabled = undoEnabled, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(stringResource(R.string.manage_update_undo), color = if (undoEnabled) brand.surfacePrimaryText else brand.surfacePrimaryTextSubdued, maxLines = 1)
                }
            }
        }
        Box(Modifier.padding(start = 32.dp + Spacing.md)) { below() }
    }
}

/**
 * The Update list's action column — ×, or Undo once marked — one width on every row, wide enough
 * for "Undo", so the spot pills before it line up down the list as the web's `PartyList` grid.
 */
private val UpdateActionColumn = 56.dp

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
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        // A face on every place: the person's photo, else their initials or the place's number.
        Avatar(imageUrl = ticket.avatarUrl, initials = ticket.participantName?.let(::initials) ?: "${ticket.number}", diameter = 32.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                ticket.participantName ?: stringResource(R.string.manage_update_seat_unnamed, ticket.typeName ?: stringResource(R.string.manage_update_guest), ticket.number),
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
        // The place's spot, as the booking step's pill, in its column whether or not it has one.
        if (spotColumn) PartySpotPill(ticket.seatLabel?.takeIf { !marked })
        // × marks the place to go; Undo takes its place once marked — in one fixed column, kept
        // empty on a row that can't be changed.
        Box(Modifier.width(UpdateActionColumn), contentAlignment = Alignment.CenterEnd) {
            if (marked) {
                TextButton(onClick = onToggle, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(stringResource(R.string.manage_update_undo), color = brand.surfacePrimaryText, maxLines = 1)
                }
            } else if (locked == null) {
                IconButton(onClick = onToggle) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.manage_update_remove), tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun StepperRow(name: String, price: String?, value: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            price?.let { Note(it) }
        }
        IconButton(onClick = { onChange(value - 1) }, enabled = enabled && value > 0) {
            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.manage_update_one_fewer, name))
        }
        Text("$value", style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        IconButton(onClick = { onChange(value + 1) }, enabled = enabled) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.manage_update_one_more, name))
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
private fun refundLabel(share: RefundShare): String = when {
    share.cardLast4 != null -> stringResource(R.string.manage_update_money_refund_to, "•••• ${share.cardLast4}")
    share.source == "giftCard" -> giftCardLast4(share)
        ?.let { stringResource(R.string.manage_update_money_refund_gift_card_code, "•••• $it") }
        ?: stringResource(R.string.manage_update_money_refund_gift_card)
    share.source == "external" -> stringResource(R.string.manage_update_money_refund_external)
    else -> stringResource(R.string.manage_update_money_refund)
}

/** A refund line read aloud, the card's brand in words since its picture says nothing: "Refund to Visa ending 4242". */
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
    // The business's clock: the days and times are the session's own.
    val zone = booking.zone
    val today = LocalDate.now(zone)
    val booked = booking.startAt?.atZone(zone)?.toLocalDate() ?: today
    var weekStart by remember { mutableStateOf(maxOf(today, booked.minusDays(3))) }
    var day by remember { mutableStateOf(maxOf(today, booked)) }
    var picked by remember { mutableStateOf<Instant?>(null) }
    val state by vm.reschedule.collectAsState()
    val timeFormat = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(zone) }
    val whenFormat = remember { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withZone(zone) }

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
                    Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = SessionsType.caption, color = color)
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
        if (state == null) SkeletonView(Modifier.fillMaxWidth().height(220.dp)) else SeatPicker(state, picker)
        booking.spotChangesUntil?.let { until ->
            Note(
                if (booking.startAt != null && until >= booking.startAt) stringResource(R.string.change_spot_note_until_start)
                else stringResource(
                    R.string.change_spot_note_until,
                    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withZone(booking.zone).format(until),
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
private fun CheckInQr(url: String, description: String, booking: ManagedBooking, dimmed: Boolean = false) {
    val bitmap = remember(url) { runCatching { qrBitmap(url) }.getOrNull() }
    Box(
        Modifier
            .size(260.dp)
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
private fun FullBrightness() {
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
private fun GoogleWalletButton(url: String?) {
    url ?: return
    val context = LocalContext.current
    SessionsButton(
        text = stringResource(R.string.tickets_wallet_add_google),
        variant = ButtonVariant.Secondary,
        onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } },
    )
}

@Composable
private fun CheckInCodeSheet(booking: ManagedBooking, onDismiss: () -> Unit) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    FullBrightness()
    BrandSheet(title = stringResource(R.string.check_in_menu), onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Text(stringResource(R.string.check_in_subheading), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, textAlign = TextAlign.Center)
            booking.checkInUrl(container.environment.host)?.let { CheckInQr(it, stringResource(R.string.check_in_qr_label), booking) }
            booking.spotLabel?.let { label ->
                Row {
                    Text(stringResource(if (booking.spotIsSeat) R.string.tickets_seat else R.string.manage_spot), style = SessionsType.rowTitle, color = brand.surfacePrimaryTextSubdued)
                    Spacer(Modifier.width(Spacing.xs))
                    Text(label, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                }
            }
            GoogleWalletButton(booking.googleWalletUrl)
        }
    }
}

private fun ManagedTicket.title(seatName: (String, String) -> String, ticketName: (Int) -> String): String = when {
    rowLabel != null && seatLabel != null -> seatName(rowLabel, seatLabel)
    !participantName.isNullOrBlank() -> participantName
    else -> ticketName(number)
}

@Composable
private fun TicketsSheet(vm: BookingManagementViewModel, booking: ManagedBooking, onDismiss: () -> Unit) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val tickets = booking.tickets
    val pager = rememberPagerState { tickets.size }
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
            preview = { LinkPreviewBubble(imageUrl = null, title = "$shareText · $title", url = ticket.shareUrl) },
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
