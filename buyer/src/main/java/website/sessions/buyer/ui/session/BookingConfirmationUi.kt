package website.sessions.buyer.ui.session

import website.sessions.core.util.listedNames
import website.sessions.core.util.stringsLocale
import website.sessions.core.vocabulary.SessionTerm
import website.sessions.core.vocabulary.LocalVocabulary
import website.sessions.core.vocabulary.Vocabulary
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.layout
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Map
import androidx.compose.runtime.LaunchedEffect
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import website.sessions.core.design.Avatar
import website.sessions.core.design.initials
import java.time.Duration
import java.time.Instant
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.runtime.key
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.BookedGuest
import website.sessions.buyer.data.AddedGuests
import website.sessions.buyer.data.AddedGuestsWords
import website.sessions.buyer.ui.booking.GuestBookingMenuItems
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.booking.BookingManagementSheets
import website.sessions.buyer.ui.booking.hasGuestMenu
import website.sessions.buyer.ui.booking.rememberBookingManagement
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.foundation.focusable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.material.icons.outlined.PersonAdd
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.buyer.ui.util.businessCurrency
import androidx.compose.material.icons.outlined.HowToReg
import website.sessions.buyer.data.BookedPayment
import website.sessions.buyer.data.NextStep
import website.sessions.buyer.data.TestBookingFate
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.resourceCard
import website.sessions.core.util.Money
import website.sessions.core.util.formatShortDateTime
import java.time.ZoneId
import java.util.Locale
import website.sessions.core.design.Peekable

/**
 * The booking's confirmation code: a "CONFIRMATION" eyebrow over the code in monospace, and a copy
 * button that puts it on the clipboard and says so. The web's `ConfirmationCodeChip`.
 */
@Composable
fun ConfirmationCodeChip(code: String, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val copied = stringResource(R.string.booking_confirmation_code_copied)
    val eyebrow = stringResource(R.string.booking_confirmation_code_eyebrow)
    Row(
        modifier
            .background(brand.surfaceTertiaryBackground, brand.radii.mdShape)
            .padding(start = Spacing.md, top = Spacing.xs, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Read out a character at a time ("A B 1 2 C D"), as it is read to the desk — never as a word.
        val spelled = remember(code) { spelledOut(code) }
        Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "$eyebrow, $spelled" }) {
            Text(
                eyebrow.uppercase(Locale.getDefault()),
                style = SessionsType.captionStrong,
                color = brand.surfacePrimaryTextSubdued,
            )
            Text(
                code,
                style = SessionsType.rowTitle.copy(fontFamily = FontFamily.Monospace),
                color = brand.surfacePrimaryText,
            )
        }
        IconButton(onClick = {
            context.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText(eyebrow, code))
            toasts.show(copied)
        }) {
            Icon(
                Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.booking_confirmation_code_copy),
                tint = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * A booking's confirmation code as one quiet line at the foot of a booked view: a thin wrapper
 * over android-core's [website.sessions.core.design.ConfirmationCodeLine], kept under its old
 * name so the buyer's other booked views keep calling it.
 */
@Composable
fun ConfirmationCodeLine(code: String, modifier: Modifier = Modifier) =
    website.sessions.core.design.ConfirmationCodeLine(code, modifier)

/**
 * Where the check-in is, for its timeline step: the address, and Open in Maps / Copy address; with
 * the place's coordinates and the platform Mapbox token (root `services.mapBox.token`), its map.
 */
data class CheckInPlace(
    val address: String?,
    val onOpenMaps: () -> Unit,
    val onCopyAddress: (() -> Unit)?,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val mapboxToken: String? = null,
    /** The place's name, over the address in its press-and-hold peek. */
    val name: String? = null,
)

/**
 * "390 Bank St, Ottawa, ON K2P 1Y5" as its street line and the rest: "390 Bank St" over
 * "Ottawa, ON K2P 1Y5". An address with no comma is one line, and a civic number set off by a comma
 * ("390, rue Bank", as Québec writes it) stays with its street.
 */
internal fun splitAddress(address: String): Pair<String, String?> {
    val parts = address.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
    if (parts.isEmpty()) return address.trim() to null
    if (parts.size > 1 && Regex("^\\d+[A-Za-z]?$").matches(parts[0])) {
        parts[0] = "${parts[0]}, ${parts[1]}"
        parts.removeAt(1)
    }
    return parts[0] to parts.drop(1).joinToString(", ").ifEmpty { null }
}

@Composable
private fun CheckInPlaceRow(place: CheckInPlace) {
    val brand = LocalBrandTheme.current
    var menuOpen by remember { mutableStateOf(false) }
    // One card under the step's time: the place's map edge to edge across its top, then a pin and
    // the address with ⋯ (Open in Maps, Copy address); the card itself opens maps — the web's
    // `CheckInPlaceCard`. The app has no map SDK, so the map is a Mapbox Static Images tile (as the
    // home page's location block draws it); no token or no coordinates, and the card is the row alone.
    val mapUrl = if (place.latitude != null && place.longitude != null && !place.mapboxToken.isNullOrBlank()) {
        website.sessions.buyer.ui.home.blocks.mapboxStaticMapUrl(
            place.latitude,
            place.longitude,
            brand.accent.toArgb(),
            brand.colorScheme == website.sessions.core.design.BrandColorScheme.Dark,
            place.mapboxToken,
        )
    } else {
        null
    }
    Column(
        Modifier
            .padding(top = Spacing.md)
            .fillMaxWidth()
            // The booked page's resource-card surface, the payment card's and the check-in stub's own.
            .resourceCard()
            .clickable(onClick = place.onOpenMaps),
    ) {
        if (mapUrl != null) {
            var loaded by remember(mapUrl) { mutableStateOf(false) }
            var failed by remember(mapUrl) { mutableStateOf(false) }
            if (!failed) {
                Box(Modifier.fillMaxWidth().height(112.dp).background(brand.surfacePrimaryText.copy(alpha = 0.06f))) {
                    if (!loaded) website.sessions.core.design.SkeletonView(Modifier.matchParentSize(), shape = androidx.compose.ui.graphics.RectangleShape)
                    coil.compose.AsyncImage(
                        model = mapUrl,
                        // Decorative: the address is right below as text.
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        onSuccess = { loaded = true },
                        onError = { failed = true },
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
        }
    // The pin leads the address's first line in the cards' leading column, as the payment card's
    // mark does; the ⋮ sits on that line.
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = website.sessions.core.design.ResourceCard.LeadingPadding),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(vertical = website.sessions.core.design.ResourceCard.VerticalPadding)
                .size(website.sessions.core.design.ResourceCard.LeadingColumn, website.sessions.core.design.ResourceCard.LineHeight),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Place, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(Spacing.sm))
        // The street on its own line, the city and postcode under it, quieter: a long address reads
        // at a glance rather than wrapping mid-postcode.
        val (street, locality) = splitAddress(place.address.orEmpty())
        // One Text, two styled lines: the street, then the rest in the caption's size and colour.
        val subdued = brand.surfacePrimaryTextSubdued
        val captionSize = SessionsType.caption.fontSize
        val lines = remember(street, locality, subdued, captionSize) {
            androidx.compose.ui.text.buildAnnotatedString {
                withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) { append(street) }
                locality?.let {
                    append("\n")
                    withStyle(androidx.compose.ui.text.SpanStyle(color = subdued, fontSize = captionSize)) { append(keepAddressTailTogether(it)) }
                }
            }
        }
        Text(
            lines,
            style = SessionsType.rowSubtitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = website.sessions.core.design.ResourceCard.VerticalPadding)
                .heightIn(min = website.sessions.core.design.ResourceCard.LineHeight)
                .wrapContentHeight(Alignment.CenterVertically),
        )
        Box(
            Modifier.size(48.dp, website.sessions.core.design.ResourceCard.LineHeight + website.sessions.core.design.ResourceCard.VerticalPadding * 2),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.requiredSize(48.dp)) {
                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.session_directions), tint = brand.surfacePrimaryTextSubdued)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.homeblocks_location_open_in_maps)) },
                    leadingIcon = { Icon(Icons.Outlined.Map, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        place.onOpenMaps()
                    },
                )
                place.onCopyAddress?.let { copy ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.session_copy_address)) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            copy()
                        },
                    )
                }
            }
        }
    }
    }
}

/**
 * "390 Bank St, Ottawa, ON K2P 1Y5" breaks between its parts, never inside the last one: "ON K2P
 * 1Y5" stays on one line, as the web's `CheckInPlaceCard` keeps it.
 */
internal fun keepAddressTailTogether(address: String): String {
    val cut = address.lastIndexOf(", ")
    if (cut < 0) return address
    return address.substring(0, cut + 2) + address.substring(cut + 2).replace(' ', '\u00A0')
}

/** [code] with a space between its characters, so a screen reader spells it: "AB12" → "A B 1 2". */
internal fun spelledOut(code: String): String = website.sessions.core.design.spelledOutCode(code)

/**
 * "Spot 18", or "Spots 18 and 27" in number order however they were picked; "Seat E11" / "Seats W1, C1"
 * where the places are tickets ([spots] false). Null without a label.
 */
@Composable
internal fun placesSeatsLabel(labels: List<String>, spots: Boolean): String? = when {
    labels.isEmpty() -> null
    !spots && labels.size == 1 -> stringResource(R.string.session_booking_seat, labels[0])
    !spots -> stringResource(R.string.session_booking_seats, labels.joinToString(", "))
    labels.size == 1 -> stringResource(R.string.session_booking_spot, labels[0])
    else -> stringResource(
        R.string.session_booking_spots,
        labels.sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it })).let { sorted ->
            stringResource(R.string.alerts_list_and, sorted.dropLast(1).joinToString(", "), sorted.last())
        },
    )
}

/**
 * Who is coming and where, under "You’re in!" as on iPhone: "2 people · Spot 3" for a class booked
 * for a party, "Spot 4" for one place on a spot map, "2 tickets · Seats A1, A2" where the places are
 * [tickets]; null for one unseated place.
 */
@Composable
fun bookedPartyLine(admissions: Int, seatLabels: List<String>, tickets: Boolean): String? {
    val count = when {
        tickets && admissions >= 1 -> pluralStringResource(R.plurals.session_booking_tickets, admissions, admissions)
        admissions > 1 -> pluralStringResource(R.plurals.manage_people, admissions, admissions)
        else -> null
    }
    return listOfNotNull(count, placesSeatsLabel(seatLabels, spots = !tickets))
        .takeIf { it.isNotEmpty() }
        ?.joinToString(" · ")
}

/**
 * The words for the viewer's guests in the screen's language: "Added: %1$s", "2 guests", "2 others",
 * "Guest 1", "You", "3 codes", with lists joined by ICU's `ListFormatter` ("a, b and c").
 */
@Composable
fun addedGuestsWords(): AddedGuestsWords {
    val resources = LocalContext.current.resources
    val locale = stringsLocale()
    return remember(resources, locale) {
        AddedGuestsWords(
            added = { resources.getString(R.string.booking_added_guests, it) },
            guests = { resources.getQuantityString(R.plurals.booking_added_guests_unnamed, it, it) },
            others = { resources.getQuantityString(R.plurals.booking_added_guests_others, it, it) },
            join = { listedNames(it, locale) },
            guestNumber = { resources.getString(R.string.session_booking_party_guest, it) },
            you = resources.getString(R.string.check_in_you),
            codes = { resources.getQuantityString(R.plurals.check_in_codes_count, it, it) },
        )
    }
}

/**
 * The places the viewer booked for others on a session, as ONE done step of the booked timeline: a
 * person-add medallion, "Added: Goo Bar and 2 guests", their spots under it, then a compact row per
 * guest booking (face, name or "Guest 1", spot), each with its payment card (code and receipt) under it.
 * A row is not a button: a long press offers that guest's own booking's actions ([BookedGuestRow]);
 * their check-in codes stack in the check-in step's stub. iPhone's `BookedGuestsStep`, the web's
 * `AddedGuestsStep`.
 */
@Composable
internal fun BookedGuestsStep(
    guests: List<BookedGuest>,
    continues: Boolean,
    saysSeats: Boolean = false,
    /** A guest's booking changed from its menu's sheets: the session reloads. */
    onChanged: () -> Unit = {},
    /**
     * The step heads its timeline (booked only for guests, no booked step above it): the larger accent
     * disc and section-sized title every timeline's head draws. Under the viewer's own booked step it is
     * a done step like any other.
     */
    lead: Boolean = false,
) {
    if (guests.isEmpty()) return
    val words = addedGuestsWords()
    val names = guests.map { it.name }
    val rowNames = remember(names, words) { AddedGuests.rowNames(names, words) }
    val heading = remember(names, words) { AddedGuests.heading(names, words) } ?: return
    // A show's places are seats, a class's spots, as the page says them.
    val spots = guests.mapNotNull { it.spotLabel }
        .sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it }))
        .takeIf { it.isNotEmpty() }
        ?.let { labels ->
            when {
                saysSeats && labels.size == 1 -> stringResource(R.string.session_booking_seat, labels[0])
                saysSeats -> stringResource(R.string.session_booking_seats, labels.joinToString(", "))
                labels.size == 1 -> stringResource(R.string.session_booking_spot, labels[0])
                else -> stringResource(R.string.session_booking_spots, labels.joinToString(", "))
            }
        }
    TimelineRow(
        icon = Icons.Outlined.PersonAdd,
        title = heading,
        time = spots,
        past = true,
        strong = lead,
        lead = lead,
        last = !continues,
        extra = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                guests.forEachIndexed { index, guest ->
                    // Leading its own card, no check-in step below stacks the guests' codes, so
                    // each row's menu offers theirs.
                    key(guest.id) { BookedGuestRow(guest, rowNames[index], saysSeats, offersCode = lead, onChanged = onChanged) }
                }
            }
        },
    )
}

/**
 * One guest booking under the "Added" step: their face, name and spot, drawn as plain text rather than
 * a button, then its payment card. The guest's booking loads with the row, so a long press offers only
 * what it can still do ([GuestBookingMenuItems]), each opening the same sheet as on the viewer's own
 * booking; with nothing to offer the row has no menu at all. The same actions are in TalkBack's actions
 * menu. iPhone's `BookedGuestRow`, the web's `AddedGuestRows`.
 */
@Composable
private fun BookedGuestRow(guest: BookedGuest, name: String, saysSeats: Boolean, offersCode: Boolean, onChanged: () -> Unit) {
    val brand = LocalBrandTheme.current
    val origin = website.sessions.buyer.app.Deps.current.origin
    val spot = guest.spotLabel?.let { stringResource(if (saysSeats) R.string.session_booking_seat else R.string.session_booking_spot, it) }
    val management = rememberBookingManagement(guest.id, onChanged)
    // Their code sheet names them, not "you".
    LaunchedEffect(management, guest) { management.holder = guest }
    val booking by management.vm.booking.collectAsState()
    val hasMenu = booking?.hasGuestMenu(offersCode) == true
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val moreActions = stringResource(R.string.common_more_actions)
    val focus = remember { MutableInteractionSource() }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (hasMenu) {
                            Modifier
                                .pointerInput(Unit) {
                                    detectTapGestures(onLongPress = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        menu = true
                                    })
                                }
                                // A hardware keyboard, D-pad or switch reaches it too: focus, then
                                // Enter, Space, the D-pad's centre or the Menu key.
                                .onPreviewKeyEvent { event ->
                                    val opens = event.type == KeyEventType.KeyUp && event.key in menuKeys
                                    if (opens) menu = true
                                    opens
                                }
                                // Focused, the row shows it, as a clickable row would.
                                .indication(focus, LocalIndication.current)
                                .focusable(interactionSource = focus)
                                .semantics(mergeDescendants = true) {
                                    onLongClick(label = moreActions) { menu = true; true }
                                }
                        } else {
                            Modifier.semantics(mergeDescendants = true) {}
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Avatar(
                    imageUrl = guest.avatarUrl?.let { absoluteAssetUrl(origin, it) },
                    initials = initials(name),
                    diameter = 28.dp,
                )
                Text(
                    name,
                    style = SessionsType.rowTitle,
                    color = brand.surfacePrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                spot?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1) }
            }
            DropdownMenu(
                expanded = menu && hasMenu,
                onDismissRequest = { menu = false },
                containerColor = brand.surfacePrimaryBackground,
            ) {
                GuestBookingMenuItems(management, offersCode) { menu = false }
            }
        }
        GuestPaymentChip(guest)
    }
    BookingManagementSheets(management, LocalBusiness.current.chrome?.name.orEmpty())
}

/** The keys that open a focused guest row's menu. */
private val menuKeys = setOf(Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.DirectionCenter, Key.Menu)

/**
 * A guest booking's payment card — what paid, its code and ⋯ View receipt — under its row on the
 * "Added" step. Just booked, before the session's read
 * has the guest's payment, it says what the checkout knew paid.
 */
@Composable
internal fun GuestPaymentChip(guest: BookedGuest, modifier: Modifier = Modifier) {
    val currency = businessCurrency()
    val money = { cents: Int -> Money.format(cents, currency) }
    val lines = guest.payment?.chipLines(money) ?: landedChipLines(guest.landedPayment, currency)
    BookedPaymentChip(
        lines = lines,
        code = guest.confirmationCode,
        receiptUrl = guest.receiptUrl,
        modifier = modifier,
    )
}

/**
 * "What happens next" for a confirmed booking, as the web's `WhatHappensNext` draws it: each step
 * behind a round icon, the icons joined by a rail, in the order they happen. Dates are short
 * ("Tue, Dec 1 · 4:30 PM") on [zone]'s clock — the business's.
 */
@Composable
fun WhatHappensNextTimeline(
    steps: List<NextStep>,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    /** The check-in's address and its ⋮ (Open in Maps, Copy address): the step the buyer acts on. */
    checkInPlace: CheckInPlace? = null,
    /**
     * Drawn under steps already done (the booked card's "You’re booked" and "Paid"): the door rings
     * in the accent rather than filling, so the filled check at the head stays the one piece of news.
     */
    ringsDoor: Boolean = false,
    /** The check-in code, as a ticket stub under the check-in step's time (`CheckInStub`): with a spot. */
    checkInCode: (@Composable () -> Unit)? = null,
    /** The check-in step's heading buttons (`CheckInRowButtons`): the QR button and ⋮. */
    checkInActions: (@Composable () -> Unit)? = null,
    /** The reminder step's Turn on: the system's prompt, and nothing before it. */
    onTurnOnReminders: (() -> Unit)? = null,
    /**
     * The first step's place in a just-booked page's arrival ([bookingAssemblyStep]), each step after
     * it the next; the steps above take the places before it.
     */
    assemblyOrder: Int = 2,
    /**
     * Whether the screen drawing the steps has the ⋮ that cancels — the session page's booked card
     * does, the booking sheet's confirmation doesn't — and so whether free cancellation adds "Cancel
     * from the ⋮ menu until then". iPhone's `BookingTimeline.rows(cancelsFromMenu:)`.
     */
    cancelsFromMenu: Boolean = true,
) {
    if (steps.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        steps.forEachIndexed { index, step ->
            key(step::class) {
            Box(Modifier.bookingAssemblyStep(assemblyOrder + index)) {
            when (step) {
                is NextStep.ConfirmationSent -> TimelineRow(
                    icon = Icons.Outlined.MailOutline,
                    title = stringResource(if (step.tickets) R.string.booking_next_tickets_sent else R.string.booking_next_confirmation_sent),
                    inlineTime = stringResource(R.string.booking_next_sent_today),
                    past = true,
                    last = index == steps.lastIndex,
                )
                is NextStep.Reminder -> TimelineRow(
                    icon = Icons.Outlined.Notifications,
                    title = stringResource(
                        when {
                            step.on && step.event -> R.string.booking_next_reminders_on_event
                            step.on -> R.string.booking_next_reminders_on_class
                            step.event -> R.string.booking_next_remind_me_event
                            else -> R.string.booking_next_remind_me_class
                        },
                    ),
                    // On, it is a step done; offered, one still ahead, outlined.
                    past = step.on,
                    last = index == steps.lastIndex,
                    trailing = onTurnOnReminders?.takeIf { !step.on }?.let { turnOn -> { TurnOnRemindersButton(turnOn) } },
                )
                is NextStep.FreeCancellationCloses -> TimelineRow(
                    icon = Icons.AutoMirrored.Outlined.Undo,
                    title = stringResource(R.string.booking_next_free_cancellation),
                    time = stringsLocale().let { locale -> remember(step.at, zone, locale) { formatShortDateTime(step.at, zone, locale) } },
                    detail = if (cancelsFromMenu) stringResource(R.string.booking_next_free_cancellation_detail) else null,
                    last = index == steps.lastIndex,
                )
                is NextStep.CheckIn -> TimelineRow(
                    icon = Icons.Outlined.MeetingRoom,
                    title = step.place?.let { stringResource(R.string.booking_next_check_in, it) }
                        ?: stringResource(R.string.booking_next_check_in_no_place),
                    time = stringsLocale().let { locale -> remember(step.at, zone, locale) { formatShortDateTime(step.at, zone, locale) } },
                    detail = testBookingDetail(step.testBooking),
                    last = index == steps.lastIndex,
                    strong = !ringsDoor,
                    ringed = ringsDoor,
                    place = checkInPlace,
                    code = checkInCode,
                    trailing = checkInActions,
                )
                is NextStep.ShowTickets -> TimelineRow(
                    icon = Icons.Outlined.ConfirmationNumber,
                    title = step.place?.let { stringResource(R.string.booking_next_show_tickets_at, it) }
                        ?: stringResource(R.string.booking_next_show_tickets),
                    time = stringsLocale().let { locale -> remember(step.at, zone, locale) { formatShortDateTime(step.at, zone, locale) } },
                    detail = testBookingDetail(step.testBooking),
                    last = index == steps.lastIndex,
                    ringed = ringsDoor,
                    // The door's map and address, as a check-in's: the place said once, here.
                    place = checkInPlace,
                    // The door's step all the same: its QR button and ⋮ (Show tickets, the spot map,
                    // Change seat), as iPhone's check-in row carries them for a show too.
                    code = checkInCode,
                    trailing = checkInActions,
                )
            }
            }
            }
        }
    }
}

/** The reminder step's Turn on: a small pill at the step's trailing edge, in the accent. */
@Composable
private fun TurnOnRemindersButton(onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, brand.accentText),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = brand.accentText),
        contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp),
        modifier = Modifier.heightIn(min = 32.dp),
    ) {
        Text(stringResource(R.string.booking_next_turn_on), style = SessionsType.captionStrong)
    }
}

/** The door step's line at a business in test mode: a test booking, no real spot or charge, and when it goes. */
@Composable
private fun testBookingDetail(fate: TestBookingFate?): String? = when (fate) {
    TestBookingFate.Cleared -> stringResource(R.string.booking_next_test_booking_cleared)
    TestBookingFate.Deleted -> stringResource(R.string.booking_next_test_booking_deleted)
    null -> null
}

/**
 * One step: its icon (filled once it has happened, outlined while it is ahead) with the rail running
 * down to the next, then the title — the time beside it for a step already done ("Confirmation sent
 * Today"), under it for one ahead — and any detail.
 *
 * The timeline keeps one geometry, the web's `WhatHappensNext` and iPhone's `BookingTimelineStep`:
 * every marker centres in one [TimelineColumn], so the rail runs straight down through all of them and
 * every step's words start on one edge. The head ([lead], the news) draws a [TimelineLeadMarker] marker
 * and a section-sized title; every other step a [TimelineStepMarker] marker and a row title. A step
 * that's done is a filled disc, one still ahead an outlined one, the door an accent ring, always the
 * same outer size. The rail is one [TimelineRailWidth] line, unbroken from each marker to the next, and
 * each title's first line is centred on its marker.
 */
@Composable
internal fun TimelineRow(
    icon: ImageVector,
    title: String,
    last: Boolean,
    time: String? = null,
    inlineTime: String? = null,
    detail: String? = null,
    past: Boolean = false,
    /** The step the buyer acts on: the icon filled in the accent. */
    strong: Boolean = false,
    /** The step ahead the buyer acts on, under a filled head: an accent ring and glyph. */
    ringed: Boolean = false,
    place: CheckInPlace? = null,
    /** At the title row's end: the head's door button and ⋮, the paid step's View receipt. */
    trailing: (@Composable () -> Unit)? = null,
    /** Under the title, time and detail: the head's payment card. */
    extra: (@Composable () -> Unit)? = null,
    /** The check-in step's code, as a ticket stub above its place. */
    code: (@Composable () -> Unit)? = null,
    /** The head that is the page's news ("You're in"): the larger marker and title, and a heading. */
    lead: Boolean = false,
    /**
     * A person's step (a guest booked on a booking of their own): their face is the medallion,
     * ringed in the accent, so the title and line sit in the same column as every other step's.
     */
    face: Pair<String?, String>? = null,
    /**
     * The step as a way to do what it names ("Book a class with your pass"): the whole row taps,
     * one TalkBack button, with a trailing chevron saying so — the same action as the sheet's
     * primary button, so the step and the bar never disagree. Null keeps the step a status row.
     */
    onClick: (() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val density = LocalDensity.current
    // A step that goes somewhere ends on the About row's chevron, where a step's own buttons sit.
    val chevron: (@Composable () -> Unit)? = if (onClick == null) null else {
        {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
            )
        }
    }
    val trailingContent = trailing ?: chevron
    // The title's first line and the marker share one centre: whichever is shorter is let down by
    // half the difference (a large font scale makes the line the taller).
    val line = if (lead) TimelineLeadTitleLine else TimelineTitleLine
    val iconSize = if (lead) TimelineLeadMarker else TimelineStepMarker
    val titleLine = with(density) { line.toDp() }
    val titleInset = ((iconSize - titleLine) / 2).coerceAtLeast(0.dp)
    val markerInset = ((titleLine - iconSize) / 2).coerceAtLeast(0.dp)
    // Still ahead and asking nothing yet (free cancellation closing): an outlined marker, a quieter title.
    val upcoming = !past && !strong && !ringed && face == null
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}
                } else {
                    Modifier
                },
            ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.width(TimelineColumn).fillMaxHeight().padding(top = markerInset), horizontalAlignment = Alignment.CenterHorizontally) {
            if (face != null) {
                Avatar(
                    imageUrl = face.first,
                    initials = face.second,
                    diameter = iconSize,
                    modifier = Modifier.border(1.5.dp, brand.accent, brand.radii.roundShape),
                )
            } else Box(
                Modifier
                    .size(iconSize)
                    .then(
                        // One outer size for every kind: a ring or border is drawn inside the disc.
                        if (strong) {
                            Modifier.background(brand.accent, brand.radii.roundShape)
                        } else if (ringed) {
                            Modifier
                                .background(brand.surfacePrimaryBackground, brand.radii.roundShape)
                                .border(1.5.dp, brand.accent, brand.radii.roundShape)
                        } else if (past) {
                            // A tint of the text colour (the web's text-a14), so it reads on any card.
                            Modifier.background(brand.surfacePrimaryText.copy(alpha = 0.1f), brand.radii.roundShape)
                        } else {
                            Modifier
                                .background(brand.surfacePrimaryBackground, brand.radii.roundShape)
                                .border(1.5.dp, brand.surfacePrimaryTextSubdued.copy(alpha = 0.45f), brand.radii.roundShape)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (strong) brand.accentOn else if (ringed) brand.accentText else if (past) brand.surfacePrimaryText else brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.size(if (lead) 20.dp else 15.dp),
                )
            }
            if (!last) {
                // The rail down to the next marker: one width, centred under this marker and meeting
                // both. From a step that's done it starts in the accent and fades into the timeline's
                // grey by the time it leaves the row, the web booked card's rail.
                Box(
                    Modifier
                        .width(TimelineRailWidth)
                        .weight(1f)
                        .background(
                            if (strong || face != null) {
                                Brush.verticalGradient(0f to brand.accent, 0.85f to brand.surfacePrimaryBorder)
                            } else {
                                SolidColor(brand.surfacePrimaryBorder)
                            },
                        ),
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(top = titleInset, bottom = if (last) 0.dp else Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Column(
                    // A status row reads its title, time and detail as one stop. A row that goes
                    // somewhere already merges them into its button, and a merging node of its own
                    // here would keep them out of it, leaving TalkBack a button with no name.
                    Modifier.weight(1f).then(if (onClick == null) Modifier.semantics(mergeDescendants = true) {} else Modifier),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(
                            title,
                            style = when {
                                lead -> SessionsType.sectionTitle.timelineTitle(TimelineLeadTitleLine)
                                upcoming -> SessionsType.rowTitle.timelineTitle(TimelineTitleLine)
                                else -> SessionsType.rowTitleStrong.timelineTitle(TimelineTitleLine)
                            },
                            color = if (upcoming) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .alignByBaseline()
                                .then(if (lead) Modifier.semantics { heading() } else Modifier),
                        )
                        inlineTime?.let {
                            Text(
                                it,
                                style = SessionsType.rowSubtitle,
                                color = brand.surfacePrimaryTextSubdued,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                    }
                    time?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
                    detail?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
                }
                trailingContent?.let {
                    // Its 48dp targets centred on the title's first line (and so the marker), taking
                    // only that line's height, so they never push the title or the next step down.
                    Box(
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                            val lineHeight = line.roundToPx()
                            layout(placeable.width, lineHeight) { placeable.place(0, (lineHeight - placeable.height) / 2) }
                        },
                    ) { it() }
                }
            }
            // Cards under a title (what paid, the door's stub, the place) start one step below it.
            extra?.let { Box(Modifier.padding(top = Spacing.md)) { it() } }
            code?.let { Box(Modifier.padding(top = Spacing.md)) { it() } }
            place?.let { Peekable(preview = { CheckInPlacePeek(it) }, enabled = it.showsPeek) { CheckInPlaceRow(it) } }
        }
    }
}

/** The column every marker centres in, the web's 2.5rem. */
private val TimelineColumn = 40.dp

/** The head's marker, the step that is the news: the web's 2.25rem. */
private val TimelineLeadMarker = 36.dp

/** Every other step's marker, whatever its kind: the web's 1.75rem. */
private val TimelineStepMarker = 28.dp

/** The rail, from every marker to the next. */
private val TimelineRailWidth = 2.dp

/** A step title's line: every title is set on it, its glyphs centred, so the marker centres on it. */
private val TimelineTitleLine = 22.sp

/** The head's title line, a section title's. */
private val TimelineLeadTitleLine = 26.sp

/** A title set on [line], its glyphs centred in the line, so the marker centres on it. */
private fun TextStyle.timelineTitle(line: androidx.compose.ui.unit.TextUnit): TextStyle = copy(
    lineHeight = line,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/**
 * The booked view's lead, as the web's booked row says it the moment a place lands: the title, who
 * is coming and where ([partyLine], "2 people · Spot 3"), the line of what paid, then the code chip.
 * [title] is "You’re in!" (or the guest's own).
 */
@Composable
fun BookedHeadline(title: String, paymentLine: String?, modifier: Modifier = Modifier, partyLine: String? = null) {
    val brand = LocalBrandTheme.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText, modifier = Modifier.semantics { heading() })
        partyLine?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
        paymentLine?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
    }
}

/**
 * One "Add to calendar" control in place of two links that truncated side by side: an outlined button
 * opening a menu of "Calendar app" (the .ics feed, which Android hands to the calendar app) and
 * "Google Calendar". iPhone draws the same choice as a `Menu` of Apple Calendar and Google Calendar.
 * Nothing when the session has neither link.
 */
@Composable
fun AddToCalendarButton(
    calendarUrl: String?,
    googleCalendarUrl: String?,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (calendarUrl == null && googleCalendarUrl == null) return
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            enabled = enabled,
            shape = brand.radii.buttonShape,
            // The web's default button: a neutral surface, never the accent — the booking's strong
            // colour is for the booking itself.
            border = BorderStroke(1.dp, brand.surfacePrimaryBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = brand.surfacePrimaryText.copy(alpha = 0.05f),
                contentColor = brand.surfacePrimaryText,
            ),
            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
        ) {
            Icon(Icons.Outlined.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.session_calendar_add), style = SessionsType.rowTitleStrong)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = brand.surfacePrimaryBackground,
        ) {
            calendarUrl?.let { url ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.session_calendar_app), color = brand.surfacePrimaryText) },
                    leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = brand.surfacePrimaryText) },
                    onClick = {
                        open = false
                        onOpen(url)
                    },
                )
            }
            googleCalendarUrl?.let { url ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.session_calendar_google), color = brand.surfacePrimaryText) },
                    leadingIcon = { Icon(Icons.Outlined.Event, contentDescription = null, tint = brand.surfacePrimaryText) },
                    onClick = {
                        open = false
                        onOpen(url)
                    },
                )
            }
        }
    }
}

/**
 * "Add to calendar" as a row of a booked card's ⋯ menu, where the outlined [AddToCalendarButton]
 * used to sit under the card: one link opens straight away; both open the same choice the button
 * offered — "Calendar app" (the .ics feed, which Android hands to the calendar app) or "Google
 * Calendar" — beside the row. [close] closes the ⋯ menu. Nothing when the session has neither link.
 */
@Composable
fun AddToCalendarMenuItem(calendarUrl: String?, googleCalendarUrl: String?, onOpen: (String) -> Unit, close: () -> Unit) {
    if (calendarUrl == null && googleCalendarUrl == null) return
    val brand = LocalBrandTheme.current
    var choosing by remember { mutableStateOf(false) }
    Box {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.session_calendar_add), color = brand.surfacePrimaryText) },
            leadingIcon = { Icon(Icons.Outlined.EditCalendar, contentDescription = null, tint = brand.surfacePrimaryText) },
            onClick = {
                val only = if (calendarUrl == null) googleCalendarUrl else if (googleCalendarUrl == null) calendarUrl else null
                if (only != null) {
                    close()
                    onOpen(only)
                } else {
                    choosing = true
                }
            },
        )
        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }, containerColor = brand.surfacePrimaryBackground) {
            listOfNotNull(
                calendarUrl?.let { Triple(R.string.session_calendar_app, Icons.Outlined.CalendarMonth, it) },
                googleCalendarUrl?.let { Triple(R.string.session_calendar_google, Icons.Outlined.Event, it) },
            ).forEach { (label, icon, url) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label), color = brand.surfacePrimaryText) },
                    leadingIcon = { Icon(icon, contentDescription = null, tint = brand.surfacePrimaryText) },
                    onClick = {
                        choosing = false
                        close()
                        onOpen(url)
                    },
                )
            }
        }
    }
}

/**
 * The booked sheet's way back to the session, as the web's: the instructor's photo, "About this
 * class", "Lucy Hua · 50 minutes" (the length from start to end), a chevron. One TalkBack stop.
 */
@Composable
fun AboutSessionRow(
    activityType: String?,
    instructorName: String?,
    instructorImageUrl: String?,
    startAt: Instant,
    endAt: Instant?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val minutes = endAt?.let { Duration.between(startAt, it).toMinutes().toInt() }?.takeIf { it > 0 }
    val line = listOfNotNull(
        instructorName?.takeIf { it.isNotBlank() },
        minutes?.let { pluralStringResource(R.plurals.booking_about_minutes, it, it) },
    ).takeIf { it.isNotEmpty() }?.joinToString(" · ")
    ListItem(
        headlineContent = { Text(aboutHeading(activityType), style = SessionsType.rowTitleStrong) },
        supportingContent = line?.let { { Text(it, style = SessionsType.rowSubtitle) } },
        leadingContent = instructorName?.takeIf { it.isNotBlank() }?.let { name ->
            { Avatar(instructorImageUrl, initials(name), diameter = 44.dp) }
        },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        colors = ListItemDefaults.colors(
            containerColor = brand.surfacePrimaryBackground,
            headlineColor = brand.surfacePrimaryText,
            supportingColor = brand.surfacePrimaryTextSubdued,
            trailingIconColor = brand.surfacePrimaryTextSubdued,
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {},
    )
}

/** "About this class", "… session", "… appointment", "… game", "… show": the web's `aboutHeading`. */
@Composable
internal fun aboutHeading(activityType: String?): String = stringResource(
    when {
        // A show (`performance.theater`, `film.screening` …) by android-core's one list, as the
        // booked page's About row asks it. An untyped activity is not a show here.
        activityType != null && Vocabulary.activitySaysTickets(activityType) -> R.string.booking_about_showtime
        // Otherwise the business's own word for its sessions, as the web's sheet resolves it and
        // iPhone's "About this class" reads: a studio's classes, a clinic's appointments.
        else -> when (LocalVocabulary.current.session) {
            SessionTerm.Class -> R.string.booking_about_class
            SessionTerm.Appointment -> R.string.booking_about_appointment
            SessionTerm.Game -> R.string.booking_about_game
            SessionTerm.Showtime -> R.string.booking_about_showtime
            SessionTerm.Session -> R.string.booking_about_session
        }
    },
)
