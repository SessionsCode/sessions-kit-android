package website.sessions.core.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.core.R

// The one "who's signed in" card every app draws — ScoreKeep, Go, white
// label, Polls and Business. A condensed card on the page's own plain
// surface: a "Sessions account" eyebrow with the round mark, always there, then the
// person — their photo, name and email — and a small round menu that holds
// the account's actions (Account settings, Add a passkey, Sign out last). Signed out, the same shape asks
// you to sign in. The iPhone twin is `SessionsAccountCard` in
// swift-core's SessionsDesignSystem.

/** The signed-in person, as the card shows them. Blank fields count as missing. */
@Immutable
data class SessionsAccountPerson(
    val name: String?,
    val email: String?,
    /** An absolute URL: callers resolve a host-relative upload first. */
    val photoUrl: String? = null,
) {
    private val shownName get() = name?.trim()?.takeIf { it.isNotEmpty() }
    private val shownEmail get() = email?.trim()?.takeIf { it.isNotEmpty() }

    /** The line that leads: the name, else the email (null when neither). */
    val title: String? get() = shownName ?: shownEmail

    /** The line under it: the email, when the name led. */
    val subtitle: String? get() = if (shownName == null) null else shownEmail
}

sealed interface SessionsAccountCardState {
    /** Not known yet: the card's shape, quiet. */
    data object Loading : SessionsAccountCardState
    data object SignedOut : SessionsAccountCardState
    data class SignedIn(val person: SessionsAccountPerson) : SessionsAccountCardState
}

/**
 * How loudly the card says "Sessions". [Sessions] — the default, in Sessions'
 * own apps — draws the coloured mark and a Sessions-purple Sign in. [Brand] is
 * for an app that is a business's own (the white label): the mark drawn in
 * the page's quiet text colour and Sign in in the business's accent — still
 * plainly a Sessions account, but never a purple block on a page that isn't
 * purple. Both sit on the card's plain surface.
 */
enum class SessionsAccountCardTone { Sessions, Brand }

/** The [SessionsAccountCardTone] cards below take; a branded app provides [SessionsAccountCardTone.Brand] at its root. */
val LocalSessionsAccountCardTone = staticCompositionLocalOf { SessionsAccountCardTone.Sessions }

/**
 * The business a [SessionsAccountCard] heads the account page of: the home
 * page's "You at <business>" identity, carried onto that page. The person's
 * photo has the business's mark pinned to it (no ring), and the card's
 * hairline is touched with the accent at its top corner over the faintest
 * accent wash. iPhone's `SessionsAccountBusiness`.
 */
data class SessionsAccountBusiness(val name: String, val iconUrl: String?)

/** Provided around a business's account page; null (Sessions' own look) everywhere else. */
val LocalSessionsAccountCardBusiness = staticCompositionLocalOf<SessionsAccountBusiness?> { null }

private val NoMenuItems: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit = {}

/**
 * The account card. [onOpen] makes the person's half a button (their account
 * settings) and leads the menu as "Account settings"; [menuItems] adds the
 * app's own actions above Sign out — draw them with [SessionsAccountMenuItem]
 * and call `dismiss` before acting.
 *
 * Sits on the page like a [SessionsCard] (same plain surface, border and
 * radius), like the sections under it. In a business's own app
 * ([LocalSessionsAccountCardTone]) its mark and Sign in take that business's
 * colours.
 *
 * @param pitch The signed-out line under "Sign in with Sessions" — what
 *   signing in adds in this app.
 * @param onAddPasskey Set while the person has no passkey: a strip at the
 *   card's foot offers one ("Sign in faster with a passkey", Add), popping in
 *   since it lands after the card, and the menu adds "Add a passkey".
 */
@Composable
fun SessionsAccountCard(
    state: SessionsAccountCardState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    pitch: String? = null,
    onOpen: (() -> Unit)? = null,
    onAddPasskey: (() -> Unit)? = null,
    menuItems: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit = NoMenuItems,
) {
    val brand = LocalBrandTheme.current
    val business = LocalSessionsAccountCardBusiness.current
    val shape = brand.radii.cardShape
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brand.surfacePrimaryBackground)
            .then(
                if (business != null) {
                    // At a business: its home card's identity surface.
                    Modifier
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
                } else {
                    Modifier
                },
            )
            .then(if (business == null) Modifier.border(0.5.dp, brand.surfacePrimaryBorder.copy(alpha = 0.6f), shape) else Modifier)
            .padding(start = Spacing.lg, end = Spacing.md, top = Spacing.md, bottom = Spacing.md),
    ) {
        // On a narrow card (a small phone, a long translation) the Sign in pill
        // goes under the pitch rather than squeezing the title to an ellipsis.
        val compact = maxWidth < CompactWidth
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Eyebrow()
        // Loading → the person (or Sign in) cross-fades in place; a new
        // person's details update without a fade. A polite live region, so
        // TalkBack says what the card settled on (VoiceOver gets an announcement).
        AnimatedContent(
            targetState = state,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            contentKey = { it::class },
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
            label = "account card",
        ) { state ->
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            when (state) {
                SessionsAccountCardState.Loading -> {
                    // Sign out already, so a slow load never strands anyone.
                    LoadingIdentity()
                    AccountMenu(onSignOut, onSettings = null, onAddPasskey = null, menuItems)
                }
                SessionsAccountCardState.SignedOut -> {
                    Identity(
                        person = null,
                        title = stringResource(R.string.design_accountCard_signIn_title),
                        subtitle = pitch,
                        modifier = Modifier.weight(1f),
                        below = if (compact) ({ SignInPill(onSignIn) }) else null,
                    )
                    if (!compact) SignInPill(onSignIn)
                }
                is SessionsAccountCardState.SignedIn -> {
                    val person = state.person
                    val openLabel = stringResource(R.string.design_accountCard_open)
                    Identity(
                        person = person,
                        title = person.title ?: stringResource(R.string.design_accountCard_signedIn),
                        subtitle = person.subtitle,
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (onOpen == null) {
                                    Modifier
                                } else {
                                    Modifier
                                        .clip(brand.radii.nested.mdShape)
                                        .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
                                },
                            ),
                    )
                    AccountMenu(onSignOut, onSettings = onOpen, onAddPasskey = onAddPasskey, menuItems)
                }
            }
        }
        }
        // No passkey yet: an offer on its own neutral inset at the foot, set
        // apart from the person's details. It waits on their passkeys, so it
        // lands after the card: the card grows to it and it pops in.
        AnimatedVisibility(
            visible = state is SessionsAccountCardState.SignedIn && onAddPasskey != null,
            enter = sessionsEnter(),
            exit = sessionsExit(),
        ) {
            onAddPasskey?.let { SessionsPasskeyOfferStrip(it, Modifier.sessionsPopIn()) }
        }
        }
    }
}

/**
 * "Sign in faster with a passkey", and a short Add at its end: the offer at
 * the foot of an account identifier's card while the person has no passkey
 * (this card's, and the white label's "You at <business>" card). A
 * neutral inset meant for a card's plain surface. iPhone's
 * `SessionsPasskeyOfferStrip`.
 */
@Composable
fun SessionsPasskeyOfferStrip(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val add = stringResource(R.string.design_accountCard_passkey_add)
    val addLabel = stringResource(R.string.design_accountCard_passkey_menu)
    Row(
        modifier
            .padding(top = Spacing.xs)
            .fillMaxWidth()
            .clip(brand.radii.nested.smShape)
            .background(brand.surfacePrimaryText.copy(alpha = 0.05f))
            .padding(start = Spacing.md, end = Spacing.xs, top = Spacing.xxs, bottom = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(Icons.Outlined.Key, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(18.dp))
        // Wraps rather than truncating: the offer is the whole point of the strip.
        Text(
            stringResource(R.string.design_accountCard_passkey_title),
            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = brand.surfacePrimaryText,
            modifier = Modifier.weight(1f).padding(vertical = Spacing.xs),
        )
        Box(
            Modifier
                .minimumInteractiveComponentSize()
                .clip(brand.radii.nested.smShape)
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics { contentDescription = addLabel }
                .padding(horizontal = Spacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            Text(add, style = SessionsType.caption.copy(fontWeight = FontWeight.Bold), color = brand.accentText)
        }
    }
}

/** Whose account this is: Sessions, named beside its round mark, the same in every state and every app. */
@Composable
private fun Eyebrow() {
    val brand = LocalBrandTheme.current
    Row(
        Modifier.semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (LocalSessionsAccountCardTone.current == SessionsAccountCardTone.Brand) {
            // The mark in the page's own quiet ink, on the controls' fill.
            Box(
                Modifier.size(18.dp).clip(CircleShape).background(brand.signInControlFill),
                contentAlignment = Alignment.Center,
            ) {
                SessionsLanesMark(18.dp, color = brand.surfacePrimaryTextSubdued)
            }
        } else {
            SessionsMarkTile(18.dp)
        }
        Text(
            stringResource(R.string.design_accountCard_eyebrow),
            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = brand.surfacePrimaryTextSubdued,
        )
    }
}

private val CompactWidth = 340.dp

/**
 * One of an app's own actions in the card's menu, drawn like Sign out minus
 * the red: an icon and a label.
 */
@Composable
fun SessionsAccountMenuItem(text: String, icon: ImageVector?, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    DropdownMenuItem(
        text = { Text(text, style = SessionsType.rowTitle, color = brand.surfacePrimaryText) },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null, tint = brand.surfacePrimaryText) } },
        onClick = onClick,
    )
}

@Composable
private fun Identity(
    person: SessionsAccountPerson?,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    below: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    // Signed in, the person reads as who you're signed in as.
    val spoken = person?.let {
        stringResource(R.string.design_accountCard_signedInAs, listOfNotNull(title, subtitle).joinToString(", "))
    }
    Row(
        if (spoken != null) {
            modifier.clearAndSetSemantics { contentDescription = spoken }
        } else {
            modifier.semantics(mergeDescendants = true) {}
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (person != null) {
            val business = LocalSessionsAccountCardBusiness.current
            if (business == null) {
                Avatar(imageUrl = person.photoUrl, initials = initials(person.name ?: person.email), diameter = AvatarSize)
            } else {
                // Plain, with the business's mark pinned to it, as on its
                // home card: no ring, which read as a stray crescent of colour.
                Box {
                    Avatar(imageUrl = person.photoUrl, initials = initials(person.name ?: person.email), diameter = AvatarSize)
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 5.dp, y = 5.dp)
                            .background(brand.surfacePrimaryBackground, RoundedCornerShape(6.dp))
                            .padding(1.5.dp),
                    ) {
                        Avatar(imageUrl = business.iconUrl, initials = initials(business.name), diameter = 18.dp, brandFill = true, rounded = true)
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = SessionsType.rowTitleStrong,
                color = brand.surfacePrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(
                    it,
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                    // The signed-out pitch wraps; a person's email keeps to
                    // one line.
                    maxLines = if (person == null) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            below?.let {
                Box(Modifier.padding(top = Spacing.xs)) { it() }
            }
        }
    }
}

/** The signed-in shape with nothing in it: the seat and two quiet lines. */
@Composable
private fun RowScope.LoadingIdentity() {
    val brand = LocalBrandTheme.current
    val loading = stringResource(R.string.design_accountCard_loading)
    Row(
        Modifier.weight(1f).clearAndSetSemantics { contentDescription = loading },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(AvatarSize).clip(CircleShape).background(brand.signInControlFill))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            SkeletonText(characters = 14, style = SessionsType.rowTitleStrong)
            SkeletonText(characters = 22, style = SessionsType.rowSubtitle)
        }
    }
}

@Composable
private fun SignInPill(onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    val branded = LocalSessionsAccountCardTone.current == SessionsAccountCardTone.Brand
    val app = LocalSessionsApp.current
    // The app's own sign-in colour (Cue's green, Polls' plum; Go's is the
    // Sessions violet), the colour the sheet it opens wears.
    val appColor = if (app.markPalette.signIn == null) SessionsMarkArt.fieldStops[1] else brand.signIn(app).accent
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 34.dp)
            .clip(CircleShape)
            // The app's sign-in colour in Sessions' apps; a business's own app
            // takes its accent.
            .background(if (branded) brand.accent else appColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.design_accountCard_signIn_action),
            style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
            color = if (branded) brand.accentOn else Color.White,
            maxLines = 1,
        )
    }
}

/**
 * The account's actions, the same on every identifier: Account settings,
 * Add a passkey while they have none, the app's own, then Sign out last.
 * Small and round, so the way out is one tap further than the person's own
 * name.
 */
@Composable
private fun AccountMenu(
    onSignOut: () -> Unit,
    onSettings: (() -> Unit)?,
    onAddPasskey: (() -> Unit)?,
    menuItems: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.design_accountCard_menu)
    Box {
        Box(
            Modifier
                .minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(brand.signInControlFill)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MoreHoriz, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = brand.surfaceTertiaryBackground,
        ) {
            val dismiss = { open = false }
            onSettings?.let { settings ->
                SessionsAccountMenuItem(stringResource(R.string.design_accountCard_settings), Icons.Outlined.Settings) {
                    open = false
                    settings()
                }
            }
            onAddPasskey?.let { add ->
                SessionsAccountMenuItem(stringResource(R.string.design_accountCard_passkey_menu), Icons.Outlined.Key) {
                    open = false
                    add()
                }
            }
            menuItems(dismiss)
            if (onSettings != null || onAddPasskey != null || menuItems !== NoMenuItems) {
                HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.6f))
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.design_accountCard_signOut), style = SessionsType.rowTitle, color = brand.critical) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = brand.critical) },
                onClick = {
                    open = false
                    onSignOut()
                },
            )
        }
    }
}

private val AvatarSize = 44.dp
