package website.sessions.buyer.ui.session

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import website.sessions.core.util.localePattern
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.withTimeoutOrNull
import website.sessions.core.R as CoreR
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.traversalIndex
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import website.sessions.buyer.R
import website.sessions.buyer.ui.booking.SessionAlertOffer
import website.sessions.buyer.data.MusicService
import website.sessions.buyer.data.SessionDetail
import website.sessions.buyer.data.SessionPlaylist
import website.sessions.buyer.data.StaffDetail
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

// The web session sheet's "See more", as a Material bottom sheet: the class whole — its
// cover, the full date, the whole description, every detail row, the trailer and the lineup as its
// own section — over the page.

/**
 * The instructors as compact two-line chips under the title: the photo, the name, and under it
 * their pronouns and role (the role only when roles differ). One row that scrolls past what fits.
 */
@Composable
internal fun StaffChips(instructors: List<StaffDetail>, onOpen: (StaffDetail) -> Unit) {
    val brand = LocalBrandTheme.current
    val showsRoles = instructors.size == 1 || instructors.map { it.role.orEmpty() }.toSet().size > 1
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(horizontal = Spacing.lg),
        modifier = Modifier.bleed(Spacing.lg),
    ) {
        items(instructors, key = { it.id.raw }) { staff ->
            val role = if (showsRoles) staffRoleLabel(staff.role, staff.pronouns) else null
            val subtitle = listOfNotNull(staff.pronouns?.takeIf { it.isNotBlank() }, role).joinToString(" · ")
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(brand.surfacePrimaryText.copy(alpha = 0.06f))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.session_staff_chip_hint)) { onOpen(staff) }
                    .heightIn(min = 48.dp)
                    .padding(start = 4.dp, end = Spacing.md, top = 4.dp, bottom = 4.dp)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(imageUrl = staff.imageUrl, initials = staff.initials, diameter = 36.dp)
                Spacer(Modifier.width(Spacing.sm))
                Column {
                    Text(
                        staff.name,
                        style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                        color = brand.surfacePrimaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // Always two lines tall, so a chip with no pronouns sits level with one that has them.
                    Text(
                        subtitle.ifEmpty { " " },
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** "12:00 – 12:50 PM": the session's start to end, in the business's zone. */
internal fun timeRangeText(
    start: Instant,
    end: Instant?,
    zone: ZoneId,
    locale: Locale,
    /** `DateFormat.getBestDateTimePattern`; the JVM tests hand in the pattern Android gives. */
    bestPattern: (Locale, String) -> String = android.text.format.DateFormat::getBestDateTimePattern,
): String {
    val time = DateTimeFormatter.ofPattern(localePattern(locale, "jmm", bestPattern), locale).withZone(zone)
    if (end == null || !end.isAfter(start) || Duration.between(start, end) >= Duration.ofDays(1)) return time.format(start)
    return "${time.format(start)} – ${time.format(end)}"
}

/**
 * Whether the details sheet holds anything the page doesn't draw: the lineup, the catalog fields
 * and the playlist.
 */
internal fun SessionDetail.detailsSheetHasMore(): Boolean =
    lineup?.sets?.isNotEmpty() == true || metadata.isNotEmpty() || playlist != null

/** "Music · Lineup · Details": what the details sheet adds, for its row's subtitle. */
@Composable
internal fun SessionDetail.detailsSheetParts(): String = buildList {
    // The web's See more names the business's apps first.
    if (playlist != null) add(stringResource(R.string.session_see_more_part_music))
    if (lineup?.sets?.isNotEmpty() == true) add(stringResource(R.string.session_see_more_part_lineup))
    add(stringResource(R.string.session_see_more_part_details))
}.joinToString(" · ")

/**
 * The class's full details, over the page: what See more and About this class open. It is the
 * page opened up — the same full-bleed photo, the business's mark on its foot, the title with its
 * day and who leads it, the same bar (close and the business's pill naming the session) once that
 * heading has scrolled away, in the business's colours — then everything the page leaves out: the
 * whole description, every detail row, the catalog fields, the trailer and the lineup. iPhone's
 * `SessionDetailsSheet`, the web's See more sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SessionDetailsSheet(
    detail: SessionDetail,
    dateLine: String,
    /** "Thu, Dec 10 · 7:00 PM": the pill's second line once the heading has gone. */
    whenLine: String?,
    /** The page's band: the class's photo, or a show's poster whole in front of its photo. */
    cover: CoverArt?,
    business: String?,
    iconUrl: String?,
    staff: List<SessionStaffPerson>,
    onOpenStaff: () -> Unit,
    facts: List<SessionFact>,
    origin: String,
    onOpenUrl: (String) -> Unit,
    /** The playlist's name, looked up on its service; null when it has none. */
    loadPlaylistName: suspend () -> String?,
    onDismiss: () -> Unit,
    /** The page's "Notify me about new sessions", for the bar's ⋯ menu. */
    alertOffer: SessionAlertOffer? = null,
) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    // Where the heading's foot sits in the scrolled column: once it has gone under the bar, the bar
    // names the session.
    var headingBottom by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val barHeightPx = with(density) { SessionDetailsBarHeight.toPx() }
    val headingGone by remember { derivedStateOf { scroll.value > headingBottom - barHeightPx } }
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // The page's own surface, as the card it opens from.
        containerColor = brand.surfaceSecondaryBackground,
        shape = brandSheetShape(),
        // The handle over the photo, which runs to the sheet's top edge, rather than in a band of
        // its own above it: light, as iPhone's grabber is over a photo, in either theme.
        dragHandleOverContent = if (cover != null) {
            Color.White.copy(alpha = 0.75f)
        } else {
            brand.surfacePrimaryTextSubdued.copy(alpha = 0.4f)
        },
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = Spacing.lg)
                    .padding(top = if (cover == null) SessionDetailsBarHeight else 0.dp, bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                SessionHero(
                    cover = cover?.heroCover(),
                    barBottom = 0.dp,
                    business = business,
                    iconUrl = iconUrl,
                    title = detail.title,
                    dateLine = dateLine,
                    staff = staff,
                    // Their sheet once this one has gone, never two sheets moving at once.
                    onOpenStaff = { scope.launch { sheetState.hide() }.invokeOnCompletion { onOpenStaff() } },
                    effects = null,
                    // Once the bar's pill names the session, the title under it leaves
                    // TalkBack's headings, so the session is one heading, not two.
                    handedOff = headingGone,
                    reduceMotion = true,
                )
                Spacer(
                    Modifier
                        .height(0.dp)
                        .onPlaced { headingBottom = it.positionInParent().y },
                )
                detail.description?.takeIf { it.isNotBlank() }?.let {
                    SelectionContainer {
                        Text(it, style = SessionsType.rowSubtitle.copy(lineHeight = 23.sp), color = brand.surfacePrimaryText)
                    }
                }
                if (facts.isNotEmpty()) SessionFactList(facts)
                if (detail.metadata.isNotEmpty()) MetadataTiles(detail.metadata)
                // The business's apps' rows, in a group of their own after the details, as the
                // web's See more draws them.
                detail.playlist?.let { SessionPlaylistRow(it, loadPlaylistName) }
                AdmissionAgeFacts(detail.admissionAge)
                detail.trailer?.let { TrailerTile(it, onOpen = onOpenUrl) }
                detail.lineup?.let { LineupSection(it, origin = origin, onOpen = onOpenUrl) }
            }
            SessionDetailsBar(
                takesOver = headingGone,
                onClose = close,
                alertOffer = alertOffer,
                pill = { SessionBarPill(business, iconUrl, detail.title, whenLine) },
            )
        }
    }
}

/** The details sheet's bar: a top app bar's height. */
private val SessionDetailsBarHeight = 64.dp

/**
 * The details sheet's bar, as the page's own: close at rest over the photo, then the page's surface
 * and the business's pill naming the session once the heading has scrolled under it.
 */
@Composable
private fun SessionDetailsBar(
    takesOver: Boolean,
    onClose: () -> Unit,
    alertOffer: SessionAlertOffer?,
    pill: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val solid by animateFloatAsState(if (takesOver) 1f else 0f, tween(220), label = "details-bar-solid")
    Box(
        Modifier
            .fillMaxWidth()
            .height(SessionDetailsBarHeight)
            .semantics { isTraversalGroup = true; traversalIndex = -1f },
    ) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = solid }.background(brand.surfaceSecondaryBackground))
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionBarButton(Icons.Outlined.Close, stringResource(R.string.common_close), onClose)
            Box(Modifier.weight(1f)) {
                // The plain overload: inside this Box, not the Row's scoped one.
                androidx.compose.animation.AnimatedVisibility(
                    visible = takesOver,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(160)),
                ) { pill() }
            }
            // The ⋯ menu ("Notify me about new sessions"); this sheet has no Share.
            alertOffer?.let { SessionMoreMenu(it, onShare = null, shareLabel = "") }
        }
    }
}

/** The activity's catalog fields as labelled tiles, two to a row: the web See more's tiles. */
@Composable
private fun MetadataTiles(tiles: List<website.sessions.buyer.data.MetadataTile>) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                pair.forEach { tile ->
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(brand.surfacePrimaryText.copy(alpha = 0.05f))
                            .padding(Spacing.md)
                            .semantics(mergeDescendants = true) {},
                    ) {
                        Text(tile.name.uppercase(), style = SessionsType.captionStrong, color = brand.surfacePrimaryTextSubdued)
                        Text(tile.value, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** How long the playlist row waits for the name before it says "Playlist". */
private const val PlaylistNameTimeoutMillis = 6_000L

/**
 * The session's playlist, as the web's Music row draws it: the service's mark, the playlist's
 * name over the service, and out to the service's own app on a tap. The name is looked up on the
 * service, so it arrives on its own after the row: a skeleton until then, and "Playlist" when the
 * lookup finds none or takes too long — the row never waits on it.
 */
@Composable
private fun SessionPlaylistRow(playlist: SessionPlaylist, loadName: suspend () -> String?) {
    val context = LocalContext.current
    var name by remember(playlist) { mutableStateOf<String?>(null) }
    var settled by remember(playlist) { mutableStateOf(false) }
    LaunchedEffect(playlist) {
        name = withTimeoutOrNull(PlaylistNameTimeoutMillis) { runCatching { loadName() }.getOrNull() }
        settled = true
    }
    val fallback = stringResource(R.string.session_playlist)
    SessionFactList(
        listOf(
            SessionFact(
                "playlist",
                Icons.Outlined.MusicNote,
                AnnotatedString(name ?: fallback),
                subtitle = playlist.service.displayName,
                onClick = { openExternally(context, playlist.url) },
                titlePlaceholder = !settled,
                leading = {
                    val mark = when (playlist.service) {
                        MusicService.Spotify -> CoreR.drawable.social_spotify
                        MusicService.AppleMusic -> CoreR.drawable.social_apple_music
                        MusicService.YouTube -> CoreR.drawable.music_service_youtube
                    }
                    Image(painterResource(mark), contentDescription = null, modifier = Modifier.size(24.dp))
                },
            ),
        ),
    )
}

/**
 * Opens a link in the app that claims it (Spotify, YouTube Music, Apple Music), else the browser:
 * a playlist plays in its own app, never in a tab over the session.
 */
private fun openExternally(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Nothing on the phone opens links: nothing to do.
    }
}
