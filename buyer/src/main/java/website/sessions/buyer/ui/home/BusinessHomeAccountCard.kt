package website.sessions.buyer.ui.home

import website.sessions.buyer.ui.SessionZoom
import website.sessions.buyer.ui.sessionZoomSource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import website.sessions.buyer.R
import website.sessions.core.R as CoreR
import website.sessions.buyer.data.AttendanceGoalStore
import website.sessions.buyer.data.BusinessHomeAccount
import website.sessions.buyer.data.GoalCadence
import website.sessions.buyer.data.HomeAccountBooking
import website.sessions.buyer.data.HomeAccountChip
import website.sessions.buyer.data.HomeAccountEntitlement
import website.sessions.buyer.data.HomeAccountMilestone
import website.sessions.buyer.data.HomeEntitlementKind
import website.sessions.buyer.ui.challenges.Oklch
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.SessionCoverArt
import website.sessions.core.design.SessionsMarkTile
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.initials
import website.sessions.core.design.rememberReduceMotion
import website.sessions.core.design.SessionsPasskeyOfferStrip
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.core.design.sessionsPopIn
import website.sessions.core.model.Id
import website.sessions.core.model.MembershipHold
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.Money
import website.sessions.core.util.localizedFormatter
import website.sessions.core.vocabulary.vocabularyText

/** Where the card's rows lead; each app's nav host owns navigation. */
data class HomeAccountCardActions(
    /** Their account at this business (the name); null on the account page itself. */
    val onOpenAccount: (() -> Unit)?,
    val onOpenSchedule: () -> Unit,
    /** The next place's session, where the apps show the booking, its seats and tickets. */
    val onOpenSession: (HomeAccountBooking) -> Unit,
    /** Their purchases here, where a held pass's uses are. */
    val onOpenPurchases: () -> Unit,
    /** What the business sells, for the "Get a pass" invitation. */
    val onOpenProducts: () -> Unit,
    val onOpenChallenge: (Id) -> Unit,
    /** "4 booked": their own bookings here (the schedule on My bookings), never the business's whole schedule. */
    val onOpenBookings: () -> Unit,
    /** The ⋯ menu's Account settings. */
    val onOpenSettings: (() -> Unit)? = null,
    /** The ⋯ menu's Sign out; with none the menu is left out. */
    val onSignOut: (() -> Unit)? = null,
    /**
     * Set while the person has no passkey, where the host offers one (the
     * white label's Account): a strip at the card's foot ("Sign in
     * faster with a passkey", Add) and "Add a passkey" in the ⋯ menu, as the
     * web's account card offers it.
     */
    val onAddPasskey: (() -> Unit)? = null,
)

/** Places the card lists under "Next" before the rest fold into "N booked". */
private const val MAX_NEXT_ROWS = 2

/** Pass art fanned behind the lead's: at most this many. */
private const val MAX_FANNED_ART = 3

/**
 * "You at <business>": the signed-in buyer's own small window into the
 * business, in both buyer apps — riding over the foot of its cover on Home,
 * and heading the business's account page. The same three parts as the web's
 * `BuyerAccountCard` and iPhone's `HomeAccountCard`:
 *
 * - the account identifier: their photo with the business's mark pinned on
 *   (no ring), their name over "Sessions account", and the round ⋯ menu
 *   (Account settings, Sign out),
 * - "Next", with "N booked" and a Book pill at its end, then up to two
 *   places, each with its time in the accent and who teaches it,
 * - one foot: everything they hold as one row (the lead's art with the next
 *   ones fanned behind it, "+N"), and their milestone on one short line
 *   ("0/1 class", a challenge's name).
 *
 * Draws its own skeleton (two places) while [status] loads; from it the card
 * eases to its loaded height, each place then the foot rises in after the one
 * before, and Book pops in. A failed first load leaves the card out.
 */
@Composable
fun BusinessHomeAccountCard(
    status: LoadStatus<BusinessHomeAccount>,
    businessName: String,
    /** The business's mark: pinned to their avatar, and a product's art when it has none. */
    iconUrl: String?,
    /** The business's time zone; the next booking's time reads in the device's instead (#4086). */
    timezone: String?,
    /** The business's currency, for a gift card's balance. */
    currency: String,
    actions: HomeAccountCardActions,
    modifier: Modifier = Modifier,
) {
    if (status is LoadStatus.Failed) return
    val brand = LocalBrandTheme.current
    val shape = brand.radii.cardShape
    val account = status.valueOrNull
    // Their next booking reads on the device's clock, as every session row does (#4086).
    val zone = ZoneId.systemDefault()
    // Their own goal here, kept on this device and read again whenever any
    // card saves one.
    val context = LocalContext.current
    val goals = remember(context) { AttendanceGoalStore(context) }
    val goalRevision by AttendanceGoalStore.revision.collectAsState()
    val userId = account?.userId
    val businessId = account?.businessId
    val goal = remember(userId, businessId, goalRevision) {
        if (userId != null && businessId != null) goals.read(userId, businessId) else null
    }
    val milestone = account?.milestone(goal, zone)
    // The attendance-milestone (or goal) tile's sheet: their milestones, and
    // their goal set from there. A challenge's tile opens the challenge instead.
    var showsMilestone by remember { mutableStateOf(false) }
    val lifetime = account?.lifetime
    if (showsMilestone && lifetime != null) {
        AttendanceMilestoneSheet(
            milestone = lifetime,
            goal = goal,
            onSaveGoal = if (userId != null && businessId != null) {
                { goals.write(userId, businessId, it) }
            } else {
                null
            },
            onBookNext = actions.onOpenSchedule,
            onDismiss = { showsMilestone = false },
        )
    }
    // Rows reveal only when the card has been a skeleton in this composition;
    // a card that arrives loaded (from the cache) just draws.
    val reveals = remember { account == null }
    val reduceMotion = rememberReduceMotion()
    // A quiet identity surface: the page's own card colour with the faintest
    // wash of the accent from the top corner, and a neutral hairline the
    // accent touches there. No shadow: it rides over the cover as the last
    // layer of the header.
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brand.surfacePrimaryBackground)
            .background(Brush.linearGradient(listOf(brand.accent.copy(alpha = 0.06f), Color.Transparent), end = Offset(600f, 500f)))
            .border(
                1.dp,
                Brush.linearGradient(
                    0f to brand.accent.copy(alpha = 0.3f),
                    0.45f to brand.surfacePrimaryText.copy(alpha = 0.1f),
                    1f to brand.surfacePrimaryText.copy(alpha = 0.08f),
                ),
                shape,
            )
            // Skeleton to loaded: the card grows or shrinks to its new height.
            .animateContentSize(if (reduceMotion) tween(0) else spring(stiffness = Spring.StiffnessMediumLow)),
    ) {
        val wide = maxWidth >= 600.dp
        val bands = CardBands(
            account = account,
            businessName = businessName,
            iconUrl = iconUrl,
            zone = zone,
            currency = currency,
            actions = actions,
            wide = wide,
            reveals = reveals && !reduceMotion,
            milestone = milestone,
            onOpenMilestone = { showsMilestone = true },
        )
        val showsFooter = account?.showsFooter != false
        if (wide) {
            // Wide: one summary strip — who | next | what they hold.
            Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    Box(Modifier.widthIn(min = 180.dp, max = 300.dp)) { bands.Who() }
                    VerticalDivider(Modifier.height(bandHeight()), color = brand.surfacePrimaryText.copy(alpha = 0.08f))
                    Box(Modifier.weight(1f)) { bands.Next() }
                    if (showsFooter) {
                        VerticalDivider(Modifier.height(bandHeight()), color = brand.surfacePrimaryText.copy(alpha = 0.08f))
                        Box(Modifier.weight(1f)) { bands.Footer() }
                    }
                }
                PasskeyOffer(visible = account != null, onAdd = actions.onAddPasskey, Modifier.padding(top = Spacing.sm))
            }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(start = Spacing.md, end = Spacing.md, top = Spacing.md, bottom = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                bands.Who()
                bands.Next()
                if (showsFooter) {
                    HorizontalDivider(color = brand.surfacePrimaryText.copy(alpha = 0.08f))
                    bands.Footer()
                }
                PasskeyOffer(visible = account != null, onAdd = actions.onAddPasskey)
            }
        }
    }
}

/**
 * No passkey yet: the offer at the card's foot, under the bands (wide too, as
 * a row of its own). It waits on their passkeys, so it lands after the card:
 * the card grows to it and it pops in.
 */
@Composable
private fun PasskeyOffer(visible: Boolean, onAdd: (() -> Unit)?, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible && onAdd != null, modifier = modifier, enter = sessionsEnter(), exit = sessionsExit()) {
        onAdd?.let { SessionsPasskeyOfferStrip(it, Modifier.sessionsPopIn()) }
    }
}

/** The card in its loading state, for a page skeleton drawn before the account's request starts. */
@Composable
fun HomeAccountCardLoading(businessName: String, iconUrl: String?, modifier: Modifier = Modifier) {
    BusinessHomeAccountCard(
        status = LoadStatus.Loading,
        businessName = businessName,
        iconUrl = iconUrl,
        timezone = null,
        currency = "USD",
        // Its "⋯" holds the place the loaded card's takes.
        actions = HomeAccountCardActions({}, {}, {}, {}, {}, {}, {}, onSignOut = {}),
        modifier = modifier,
    )
}

/** A place's row height: grown with the font scale (to 2× and past) so large text still fits, never with its content. */
@Composable
private fun bandHeight(): Dp = 46.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)

/** The photo grows with the text, up to a point, so the lines beside it keep their room. */
@Composable
private fun mediaSize(): Dp = minOf(40.dp * LocalDensity.current.fontScale.coerceAtLeast(1f), 56.dp)

/** Large text: the next row keeps the time and drops the seat chips (still read aloud). */
@Composable
private fun largeText(): Boolean = LocalDensity.current.fontScale >= 1.5f

/**
 * A loaded part's way in, once the card was a skeleton: a fade and a short
 * rise, [index] steps after the first.
 */
@Composable
private fun Reveal(reveals: Boolean, index: Int, content: @Composable () -> Unit) {
    if (!reveals) {
        content()
        return
    }
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(320, delayMillis = 40 + index * 70)) +
            slideInVertically(tween(320, delayMillis = 40 + index * 70)) { it / 8 },
    ) {
        content()
    }
}

private class CardBands(
    val account: BusinessHomeAccount?,
    val businessName: String,
    val iconUrl: String?,
    val zone: ZoneId,
    val currency: String,
    val actions: HomeAccountCardActions,
    val wide: Boolean,
    /** Loaded from a skeleton in this composition: parts rise in and Book pops. */
    val reveals: Boolean,
    /** The corner's milestone: a live challenge, their goal, or the next lifetime one. */
    val milestone: HomeAccountMilestone?,
    /** The lifetime milestone or goal: opens the attendance sheet. */
    val onOpenMilestone: () -> Unit,
) {
    // ── Who ─────────────────────────────────────────────────────────────

    /**
     * The account identifier: their photo with the business's mark pinned
     * to its foot, their name over "Sessions account", and the menu.
     */
    @Composable
    fun Who() {
        val brand = LocalBrandTheme.current
        val title = stringResource(R.string.home_account_title, businessName)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            val open = actions.onOpenAccount
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(brand.radii.nested.sm))
                    .then(if (open != null) Modifier.clickable(role = Role.Button, onClick = open) else Modifier)
                    // Read as one heading: "You at <business>, <their name>".
                    .clearAndSetSemantics {
                        heading()
                        contentDescription = listOfNotNull(title, account?.person?.name).joinToString(", ")
                        if (open != null) role = Role.Button
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                // Their own face, plain, with the business's mark pinned to
                // it: this is them, at this business.
                Box(Modifier.clearAndSetSemantics {}) {
                    val person = account?.person
                    if (person != null) {
                        Avatar(imageUrl = person.avatarUrl, initials = initials(person.name), diameter = PhotoSize)
                    } else {
                        SkeletonView(Modifier.size(PhotoSize), shape = CircleShape)
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp)
                            .background(brand.surfacePrimaryBackground, RoundedCornerShape(brand.radii.nested.xs))
                            .padding(1.5.dp),
                    ) {
                        Avatar(imageUrl = iconUrl, initials = initials(businessName), diameter = 16.dp, brandFill = true, rounded = true)
                    }
                }
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val name = account?.person?.name
                    if (name != null) {
                        Text(
                            name,
                            style = SessionsType.rowTitleStrong,
                            color = brand.surfacePrimaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        SkeletonText(14, SessionsType.rowTitleStrong)
                    }
                    // Whose account this is: Sessions, by its quiet mark.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Box(Modifier.graphicsLayer { alpha = 0.7f }.clearAndSetSemantics {}) {
                            SessionsMarkTile(size = 12.dp, modifier = Modifier.greyscale())
                        }
                        Text(
                            stringResource(R.string.home_account_account_link),
                            style = SessionsType.captionStrong,
                            color = brand.surfacePrimaryTextSubdued,
                            maxLines = 1,
                        )
                    }
                }
            }
            actions.onSignOut?.let { Menu(it) }
        }
    }

    /** The account's actions, the same on every identifier: Account settings, Add a passkey while they have none, then Sign out apart. */
    @Composable
    private fun Menu(onSignOut: () -> Unit) {
        val brand = LocalBrandTheme.current
        var open by remember { mutableStateOf(false) }
        val label = stringResource(R.string.home_account_menu)
        Box {
            Box(
                Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(brand.surfacePrimaryText.copy(alpha = 0.06f))
                    .clickable(role = Role.Button) { open = true }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.MoreHoriz, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = brand.surfaceTertiaryBackground) {
                actions.onOpenSettings?.let { settings ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_account_menu_settings), style = SessionsType.rowTitle, color = brand.surfacePrimaryText) },
                        leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null, tint = brand.surfacePrimaryText) },
                        onClick = {
                            open = false
                            settings()
                        },
                    )
                }
                actions.onAddPasskey?.let { add ->
                    DropdownMenuItem(
                        text = { Text(stringResource(CoreR.string.design_accountCard_passkey_menu), style = SessionsType.rowTitle, color = brand.surfacePrimaryText) },
                        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null, tint = brand.surfacePrimaryText) },
                        onClick = {
                            open = false
                            add()
                        },
                    )
                }
                if (actions.onOpenSettings != null || actions.onAddPasskey != null) {
                    HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.6f))
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_account_menu_sign_out), style = SessionsType.rowTitle, color = brand.critical) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = brand.critical) },
                    onClick = {
                        open = false
                        onSignOut()
                    },
                )
            }
        }
    }

    // ── Next ────────────────────────────────────────────────────────────

    /** "Next" with "N booked" and Book at its end, then a place or two. */
    @Composable
    fun Next() {
        val brand = LocalBrandTheme.current
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_account_next_eyebrow).uppercase(LocalConfiguration.current.locales[0]),
                    style = SessionsType.badgeLabel.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                    color = brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.weight(1f))
                val upcoming = account?.upcoming.orEmpty()
                // Everything booked, counted, when there is more than the
                // card lists: a link of its own in the heading.
                if (upcoming.size > MAX_NEXT_ROWS) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(brand.radii.nested.xs))
                            .clickable(role = Role.Button, onClick = actions.onOpenBookings)
                            .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            pluralStringResource(R.plurals.home_account_all_booked, upcoming.size, upcoming.size),
                            style = SessionsType.captionStrong,
                            color = brand.surfacePrimaryText,
                            maxLines = 1,
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = brand.surfacePrimaryTextSubdued,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(Spacing.xs))
                }
                // Not in the skeleton: it pops in once the card has loaded.
                if (account != null) BookPill(empty = account.upcoming.isEmpty())
            }
            when {
                account == null -> {
                    // As many rows as the card lists at most, so the card
                    // holds its height through the load.
                    repeat(MAX_NEXT_ROWS) {
                        Row(
                            Modifier.fillMaxWidth().height(bandHeight()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            SkeletonView(Modifier.size(mediaSize()), shape = RoundedCornerShape(brand.radii.nested.sm))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                SkeletonText(14, SessionsType.rowTitleStrong)
                                SkeletonText(20, SessionsType.caption)
                            }
                        }
                    }
                }
                account.upcoming.isEmpty() -> Reveal(reveals, 0) {
                    // A performance's buyer holds tickets: "No upcoming tickets", as its account schedule says.
                    val vocabulary = vocabularyText()
                    val tickets = vocabulary.vocabulary.saysTickets
                    BandRow(
                        title = if (tickets) vocabulary.accountEmptyHeading else stringResource(R.string.home_account_empty_title),
                        detail = if (tickets) vocabulary.accountEmptySubheading else stringResource(R.string.home_account_empty_body),
                        onClick = actions.onOpenSchedule,
                        modifier = Modifier.fillMaxWidth().height(bandHeight()),
                    ) {
                        Box(
                            Modifier.size(mediaSize()).dashedBorder(brand.surfacePrimaryText.copy(alpha = 0.3f), RoundedCornerShape(brand.radii.nested.sm)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                else -> account.upcoming.take(MAX_NEXT_ROWS).forEachIndexed { index, booking ->
                    androidx.compose.runtime.key(booking.id.raw) {
                        Reveal(reveals, index) { NextRow(booking, Modifier.fillMaxWidth().height(bandHeight())) }
                    }
                }
            }
        }
    }

    /** Book, at the end of "Next": a small neutral pill, words always. */
    @Composable
    private fun BookPill(empty: Boolean) {
        val brand = LocalBrandTheme.current
        // Not in the skeleton: it pops in once the card has loaded.
        val pop = if (reveals) Modifier.sessionsPopIn() else Modifier
        Row(
            pop
                .clip(CircleShape)
                .background(brand.surfacePrimaryText.copy(alpha = 0.06f))
                .clickable(role = Role.Button, onClick = actions.onOpenSchedule)
                .padding(start = Spacing.xs, end = Spacing.sm, top = Spacing.xxs, bottom = Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(16.dp))
            Text(
                stringResource(if (empty) R.string.home_account_empty_action else R.string.home_account_book),
                style = SessionsType.captionStrong.copy(fontWeight = FontWeight.Bold),
                color = brand.surfacePrimaryText,
                maxLines = 1,
            )
        }
    }

    @Composable
    private fun NextRow(booking: HomeAccountBooking, modifier: Modifier) {
        val brand = LocalBrandTheme.current
        val locale = LocalConfiguration.current.locales[0]
        val time = remember(booking.startAt, zone, locale) { localizedFormatter("EEEjmm", zone, locale).format(booking.startAt) }
        val chips = booking.chips.map { chipLabel(it) }
        val spoken = booking.chips.map { chip ->
            if (chip is HomeAccountChip.More) pluralStringResource(R.plurals.home_account_more_seats, chip.count, chip.count) else chipLabel(chip)
        }
        val upNext = stringResource(R.string.home_account_up_next)
        val described = listOfNotNull(upNext, booking.title, time, *spoken.toTypedArray(), booking.instructor).joinToString(", ")
        val showChips = !largeText()
        // The row the session page grows out of, once tapped.
        val zoomRow = remember { Any() }
        Row(
            modifier
                .sessionZoomSource(booking.sessionId.raw, zoomRow)
                .clip(RoundedCornerShape(brand.radii.nested.sm))
                .clickable(role = Role.Button) {
                    SessionZoom.tap(zoomRow)
                    actions.onOpenSession(booking)
                }
                .clearAndSetSemantics {
                    contentDescription = described
                    role = Role.Button
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            val tile = Modifier.size(mediaSize()).clip(RoundedCornerShape(brand.radii.nested.sm))
            val cover = booking.cover
            if (cover != null) SessionCoverArt(cover, tile) else DateTile(booking.startAt, tile)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    booking.title,
                    style = SessionsType.rowTitleStrong.copy(fontSize = 16.sp),
                    color = brand.surfacePrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // When, in the accent (it is what "up next" means), then who
                // teaches it (their face and name), then the seats. The name
                // gives way first: the seats are measured before it.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(time, style = SessionsType.caption.copy(fontWeight = FontWeight.Bold), color = brand.accentText, maxLines = 1, softWrap = false)
                    booking.instructor?.let { name ->
                        Avatar(imageUrl = booking.instructorPhotoUrl, initials = initials(name), diameter = 16.dp)
                        Text(
                            name,
                            style = SessionsType.caption,
                            color = brand.surfacePrimaryTextSubdued,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    if (showChips) booking.chips.zip(chips).forEach { (chip, label) -> Chip(label, ticket = chip is HomeAccountChip.Tickets) }
                }
            }
        }
    }

    @Composable
    private fun chipLabel(chip: HomeAccountChip): String = when (chip) {
        is HomeAccountChip.Spot -> if (chip.label.all(Char::isDigit)) stringResource(R.string.home_account_spot, chip.label) else chip.label
        is HomeAccountChip.More -> stringResource(R.string.home_account_more, chip.count)
        is HomeAccountChip.Tickets -> pluralStringResource(R.plurals.home_account_tickets, chip.count, chip.count)
        HomeAccountChip.Waitlisted -> stringResource(R.string.home_account_waitlisted)
    }

    @Composable
    private fun Chip(label: String, ticket: Boolean) {
        val brand = LocalBrandTheme.current
        Row(
            Modifier.background(brand.surfacePrimaryText.copy(alpha = 0.06f), RoundedCornerShape(brand.radii.nested.xs)).padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            if (ticket) Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(12.dp))
            Text(label, style = SessionsType.captionStrong.copy(fontSize = 11.sp), color = brand.surfacePrimaryText, maxLines = 1, softWrap = false)
        }
    }

    /** No photo: the weekday over the day, neutral, so the accent stays on the time. */
    @Composable
    private fun DateTile(startAt: Instant, modifier: Modifier) {
        val brand = LocalBrandTheme.current
        val locale = LocalConfiguration.current.locales[0]
        val weekday = remember(startAt, zone, locale) {
            localizedFormatter("EEE", zone, locale).format(startAt).trimEnd('.').uppercase(locale)
        }
        val day = remember(startAt, zone, locale) { localizedFormatter("d", zone, locale).format(startAt) }
        Column(
            modifier.background(brand.surfacePrimaryText.copy(alpha = 0.06f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(weekday, style = SessionsType.badgeLabel, color = brand.surfacePrimaryText)
            Text(day, style = SessionsType.rowTitleStrong.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 18.sp), color = brand.surfacePrimaryText)
        }
    }

    // ── What they hold, and the milestone ───────────────────────────────

    /** What they hold and their milestone on one line, so the foot takes a single row. */
    @Composable
    fun Footer() {
        val brand = LocalBrandTheme.current
        val index = minOf(account?.upcoming?.size ?: 0, MAX_NEXT_ROWS).coerceAtLeast(1)
        Reveal(reveals && account != null, index) {
            Row(
                Modifier.fillMaxWidth().height(FooterHeight * LocalDensity.current.fontScale.coerceAtLeast(1f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                if (account == null) {
                    SkeletonView(Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(brand.radii.nested.sm))
                    return@Row
                }
                if (account.showsPassBand) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        val lead = account.entitlements.firstOrNull()
                        if (lead != null) {
                            Wallet(account.entitlements)
                        } else {
                            BandRow(
                                title = stringResource(R.string.home_account_passes_title),
                                detail = stringResource(R.string.home_account_passes_body),
                                onClick = actions.onOpenProducts,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .dashedBorder(brand.surfacePrimaryText.copy(alpha = 0.3f), RoundedCornerShape(brand.radii.nested.sm))
                                    .padding(horizontal = Spacing.sm),
                            ) {
                                Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                milestone?.let { milestone ->
                    if (account.showsPassBand) {
                        VerticalDivider(Modifier.height(28.dp), color = brand.surfacePrimaryText.copy(alpha = 0.08f))
                    }
                    // Its words are short and come whole: they take their
                    // room before the pass's name, which trims instead.
                    Milestone(milestone, Modifier.widthIn(max = 160.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)))
                }
            }
        }
    }

    /** A band's row: a fixed-size leading mark and two short lines. */
    @Composable
    private fun BandRow(
        title: String,
        detail: String,
        onClick: () -> Unit,
        modifier: Modifier,
        leading: @Composable () -> Unit,
    ) {
        val brand = LocalBrandTheme.current
        Row(
            modifier.clip(RoundedCornerShape(brand.radii.nested.sm)).clickable(role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            leading()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(title, style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold), color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    /**
     * Everything they hold, as one row that never outgrows the card: the
     * lead's art with the next ones fanned behind it like cards in a wallet,
     * the lead's name and what is left of it, and "+N".
     */
    @Composable
    private fun Wallet(entitlements: List<HomeAccountEntitlement>) {
        val brand = LocalBrandTheme.current
        val lead = entitlements.first()
        val more = entitlements.size - 1
        val counted = lead.counted
        val detail = holdingDetail(lead)
        val fanned = entitlements.take(MAX_FANNED_ART)
        Row(
            Modifier
                .clip(RoundedCornerShape(brand.radii.nested.sm))
                .clickable(role = Role.Button, onClick = actions.onOpenPurchases)
                .padding(vertical = Spacing.xxs, horizontal = Spacing.xxs)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // The lead's card, the next ones peeking a little higher and
            // smaller over its top edge, quieter, in a box of its own size.
            Box(
                Modifier
                    .padding(top = (3 * (fanned.size - 1)).dp)
                    .clearAndSetSemantics {},
            ) {
                fanned.withIndex().reversed().forEach { (index, entitlement) ->
                    Box(
                        Modifier
                            .graphicsLayer {
                                val s = 1f - index * 0.12f
                                scaleX = s
                                scaleY = s
                                translationY = -index * 3.dp.toPx() - size.height * (1f - s) / 2f
                                alpha = if (index == 0) 1f else 1f - index * 0.15f
                            },
                    ) {
                        WalletCardArt(entitlement)
                    }
                }
            }
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    lead.name,
                    style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = brand.surfacePrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (lead.billingIssue) {
                    // A declined renewal says so, critical, in place of its count.
                    Text(
                        stringResource(R.string.home_account_billing_issue),
                        style = SessionsType.caption.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = brand.critical,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (counted != null) {
                    val leftText = pluralStringResource(R.plurals.home_account_left, counted.first, counted.first)
                    val ofTotal = stringResource(R.string.home_account_progress, counted.first, counted.second)
                    val spoken = if (lead.countIsOfTotal) "$leftText, $ofTotal" else leftText
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = brand.accentText, fontWeight = FontWeight.Bold)) { append(leftText) }
                            detail?.let { append(" · $it") }
                        },
                        modifier = Modifier.semantics { contentDescription = listOfNotNull(spoken, detail).joinToString(", ") },
                        style = SessionsType.caption.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (detail != null) {
                    Text(detail, style = SessionsType.caption.copy(fontSize = 12.sp), color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (more > 0) {
                val morePasses = pluralStringResource(R.plurals.home_account_more_passes, more, more)
                Text(
                    stringResource(R.string.home_account_more, more),
                    style = SessionsType.captionStrong.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = brand.surfacePrimaryTextSubdued,
                    maxLines = 1,
                    modifier = Modifier
                        .semantics { contentDescription = morePasses }
                        .background(brand.surfacePrimaryText.copy(alpha = 0.06f), RoundedCornerShape(brand.radii.nested.xs))
                        .padding(horizontal = Spacing.xs, vertical = 1.dp),
                )
            }
        }
    }

    @Composable
    private fun holdingDetail(entitlement: HomeAccountEntitlement): String? {
        val locale = LocalConfiguration.current.locales[0]
        fun date(at: Instant) = localizedFormatter("MMMd", zone, locale).format(at)
        return when (entitlement.kind) {
            HomeEntitlementKind.GiftCard -> entitlement.balanceRemaining?.let {
                stringResource(R.string.home_account_gift_balance, Money.format(it, currency))
            }
            HomeEntitlementKind.Membership -> {
                // Reached only without a count: an unlimited membership says so.
                val unlimited = stringResource(R.string.home_account_unlimited)
                // A hold is its state while it runs or is still to come: it
                // says so instead of the renewal it has already moved.
                val held = entitlement.hold?.let { hold ->
                    when (val line = hold.buyerLine()) {
                        MembershipHold.Line.OnHold -> stringResource(R.string.home_account_on_hold)
                        is MembershipHold.Line.OnHoldUntil -> stringResource(R.string.home_account_on_hold_until, date(line.lastDay))
                        is MembershipHold.Line.Scheduled ->
                            stringResource(R.string.home_account_hold_scheduled, date(line.from), date(line.lastDay))
                    }
                }
                val dated = held
                    ?: entitlement.cancelsAt?.let { stringResource(R.string.home_account_ends, date(it)) }
                    ?: entitlement.currentPeriodEnd?.let { stringResource(R.string.home_account_renews, date(it)) }
                if (entitlement.counted != null) dated else dated?.let { "$unlimited · $it" } ?: unlimited
            }
            HomeEntitlementKind.Pass -> {
                val expires = entitlement.expiresAt?.let { stringResource(R.string.home_account_expires, date(it)) }
                // An unlimited pass has no count to show: it says so, as an unlimited membership does.
                if (entitlement.isUnlimitedPass) {
                    val unlimited = stringResource(R.string.home_account_unlimited)
                    expires?.let { "$unlimited · $it" } ?: unlimited
                } else {
                    expires
                }
            }
        }
    }

    /** The product's small wallet card: its art or the brand's accent, the business's mark at its edge. */
    @Composable
    private fun WalletCardArt(entitlement: HomeAccountEntitlement) {
        ProductMiniCard(
            kind = when (entitlement.kind) {
                HomeEntitlementKind.Pass -> ProductCardKind.Pass
                HomeEntitlementKind.Membership -> ProductCardKind.Membership
                HomeEntitlementKind.GiftCard -> ProductCardKind.GiftCard
            },
            issuer = ProductCardIssuer(businessName, iconUrl),
            artUrl = entitlement.image?.url,
            remaining = entitlement.counted?.let { (left, total) -> left.toFloat() / total.coerceAtLeast(1) },
            total = entitlement.counted?.second,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }

    /**
     * Their challenge or next milestone: a small ring filling toward it, the
     * count ("0/1", "3/5", "Goal met") and what it counts ("class", the
     * challenge's name) — whole words, never a cut-off "Next milesto…". A
     * lifetime milestone is named on a line above.
     */
    @Composable
    private fun Milestone(milestone: HomeAccountMilestone, modifier: Modifier) {
        val brand = LocalBrandTheme.current
        val source = milestone.source
        // The challenge's own colour draws only the ring.
        val ring = (source as? HomeAccountMilestone.Source.Challenge)?.accentColor?.let { Oklch.parse(it)?.color() } ?: brand.accent
        val label = when (source) {
            is HomeAccountMilestone.Source.Challenge -> source.name
            HomeAccountMilestone.Source.Lifetime -> stringResource(R.string.home_account_next_milestone)
            is HomeAccountMilestone.Source.Goal -> stringResource(R.string.home_account_goal_label)
        }
        val unit = when (source) {
            is HomeAccountMilestone.Source.Challenge -> source.name
            HomeAccountMilestone.Source.Lifetime ->
                pluralStringResource(R.plurals.home_account_milestone_unit, milestone.target, milestone.target)
            is HomeAccountMilestone.Source.Goal -> stringResource(
                if (source.cadence == GoalCadence.Month) R.string.home_account_goal_this_month else R.string.home_account_goal_this_week,
            )
        }
        val met = stringResource(R.string.home_account_goal_met)
        val count = if (milestone.complete) met else stringResource(R.string.home_account_fraction, milestone.shown, milestone.target)
        val described = listOf(
            label,
            stringResource(R.string.home_account_progress, milestone.done, milestone.target),
            if (milestone.complete) met else pluralStringResource(R.plurals.home_account_to_go, milestone.toGo, milestone.toGo),
        ).joinToString(", ")
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val onClick = {
            if (source is HomeAccountMilestone.Source.Challenge) actions.onOpenChallenge(source.id) else onOpenMilestone()
        }
        Row(
            modifier
                .clip(RoundedCornerShape(brand.radii.nested.sm))
                .clickable(role = Role.Button, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = described
                    role = Role.Button
                }
                .padding(Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Box(Modifier.size(18.dp * scale), contentAlignment = Alignment.Center) {
                if (milestone.complete) {
                    Box(Modifier.fillMaxSize().background(ring, CircleShape))
                    Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentOn, modifier = Modifier.size(11.dp))
                } else {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 3.dp.toPx()
                        val inset = stroke / 2
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(ring.copy(alpha = 0.2f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                        drawArc(ring, -90f, 360f * milestone.fraction, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                }
            }
            Column {
                // A lifetime milestone says what it is above its count, so
                // "0/1 class" beside a pass never reads as the pass's own
                // count. (A challenge's count already carries its name.)
                if (source == HomeAccountMilestone.Source.Lifetime) {
                    Text(
                        label,
                        style = SessionsType.micro,
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // The count, then what it counts, on one line; a long challenge
                // name trims at its end, the count never does.
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = brand.surfacePrimaryText, fontWeight = FontWeight.Bold)) { append(count) }
                        append(" ")
                        append(unit)
                    },
                    style = SessionsType.caption.copy(fontFeatureSettings = "tnum"),
                    color = brand.surfacePrimaryTextSubdued,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Their photo on the card. */
private val PhotoSize = 40.dp

/** The foot's row height, before the font scale. */
private val FooterHeight = 44.dp

/** A dashed outline: an empty band's invitation, at the band's own size. */
private fun Modifier.dashedBorder(color: Color, shape: RoundedCornerShape): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    val radius = shape.topStart.toPx(size, this)
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
    )
}

/** Draws its content without colour: the Sessions mark, kept quiet. */
private fun Modifier.greyscale(): Modifier = drawWithContent {
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
    drawContent()
    drawContext.canvas.restore()
}
