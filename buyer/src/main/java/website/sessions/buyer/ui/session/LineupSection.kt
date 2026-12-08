package website.sessions.buyer.ui.session

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.brandSheetShape
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.initials
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.social.SocialLink
import website.sessions.core.social.SocialLinks
import website.sessions.buyer.R
import website.sessions.buyer.data.Lineup
import website.sessions.buyer.data.LineupArtist
import website.sessions.buyer.data.LineupSet

/**
 * Who performs, as one row on the page — "Lineup" over the first names on the
 * bill ("VELVET NOISE, LUNAVALE +4"), beside a stack of their photos — that opens the whole bill in a sheet of its own, the way a
 * music app credits an album's artists: the web's `Lineup` row and the
 * iPhone's `LineupSection`. The stack leads with the artists who have a photo,
 * so a bill whose opener has none still shows faces; a bill with no photos at
 * all shows their initials.
 */
@Composable
fun LineupSection(lineup: Lineup, origin: String, onOpen: (String) -> Unit) {
    val brand = LocalBrandTheme.current
    var showsBill by rememberSaveable { mutableStateOf(false) }
    val artists = remember(lineup) { lineup.sets.flatMap { it.artists }.distinctBy { it.id } }
    if (artists.isEmpty()) return
    val heading = stringResource(
        if (lineup.presentation == Lineup.Presentation.Cast) R.string.session_cast_heading
        else R.string.session_lineup_heading,
    )
    val names = remember(lineup) { lineupRowNames(lineup) }
    val spoken = if (names.second > 0) "${names.first} +${names.second}" else names.first
    val stacked = remember(lineup) { lineupRowArtists(lineup).take(4) }

    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { showsBill = true }
                .clearAndSetSemantics {
                    contentDescription = "$heading, $spoken"
                    role = Role.Button
                    onClick { showsBill = true; true }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                stacked.forEach { artist ->
                    // Ringed in the card's surface, so the edge between two
                    // faces reads.
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(brand.surfacePrimaryBackground),
                        contentAlignment = Alignment.Center,
                    ) {
                        Avatar(
                            imageUrl = artist.imageUrl?.let { absoluteUrl(it, origin) },
                            initials = initials(artist.name),
                            diameter = 32.dp,
                        )
                    }
                }
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(heading, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                // The names ellipsize; the "+4" never does, since it is the
                // one part that says there is more to open.
                Row {
                    Text(
                        names.first,
                        Modifier.weight(1f, fill = false),
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (names.second > 0) {
                        Text(
                            " +${names.second}",
                            style = SessionsType.rowSubtitle,
                            color = brand.surfacePrimaryTextSubdued,
                            maxLines = 1,
                        )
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

    if (showsBill) {
        LineupSheet(lineup, heading, origin, onOpen, onDismiss = { showsBill = false })
    }
}

/** The sheet the lineup row opens: the whole bill under its heading. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LineupSheet(
    lineup: Lineup,
    heading: String,
    origin: String,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SectionHeader(title = heading)
            LineupList(lineup, origin, onOpen)
        }
    }
}

/**
 * The whole bill, laid out like a printed bill, one artist per row: their
 * photo, their name, and under it a small row of their links (muted glyphs
 * that take their brand colour while pressed, named "LUNAVALE on Spotify" for
 * TalkBack). Artists playing back to back share a set, the later ones prefixed
 * "b2b"; a headliner's set carries a small "Headliner" eyebrow and a larger
 * photo and name. When any artist has a photo, one without gets their initials
 * in its place so every name starts on the same line; a bill with no photos at
 * all reads as plain type.
 */
@Composable
private fun LineupList(lineup: Lineup, origin: String, onOpen: (String) -> Unit) {
    val anyPhoto = lineup.sets.any { set -> set.artists.any { it.imageUrl != null } }
    Column {
        lineup.sets.forEachIndexed { index, set ->
            if (index > 0) HorizontalDivider()
            LineupSetRow(set, origin, onOpen, anyPhoto, Modifier.padding(vertical = Spacing.sm))
        }
    }
}

@Composable
private fun LineupSetRow(
    set: LineupSet,
    origin: String,
    onOpen: (String) -> Unit,
    initialsStandIn: Boolean,
    modifier: Modifier,
) {
    val brand = LocalBrandTheme.current
    val subdued = brand.surfacePrimaryText.copy(alpha = 0.65f)
    Column(modifier.fillMaxWidth()) {
        if (set.headliner) {
            Text(
                stringResource(R.string.session_lineup_headliner).uppercase(),
                style = SessionsType.captionStrong,
                color = subdued,
            )
        }
        // One artist per row: their photo when they have one, their name, and
        // under the name a small row of their links, so each artist reads as
        // one unit and a b2b set stacks those units close together.
        set.artists.forEachIndexed { index, artist ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Initials stand in for a missing photo only when others have
                // one, so a lineup without photos reads as plain type.
                if (artist.imageUrl != null || initialsStandIn) {
                    // The name beside it is the label.
                    Avatar(
                        imageUrl = artist.imageUrl?.let { absoluteUrl(it, origin) },
                        initials = initials(artist.name),
                        modifier = Modifier.clearAndSetSemantics {},
                        diameter = if (set.headliner) 52.dp else 40.dp,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (index > 0) {
                            Text(
                                stringResource(R.string.session_lineup_b2b),
                                style = SessionsType.rowSubtitle,
                                color = subdued,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                        Text(
                            artist.name,
                            // A headliner is billed a full step up, as on a poster.
                            style = if (set.headliner) SessionsType.numberLarge else SessionsType.rowTitleStrong,
                            color = brand.surfacePrimaryText,
                        )
                    }
                    if (artist.links.isNotEmpty()) {
                        // The glyphs' own padding pulled back, so the first
                        // lines up with the name's first letter.
                        Row(Modifier.offset(x = (-3).dp)) {
                            artist.links.forEach { link -> LineupLinkButton(link, artist.name, origin, onOpen) }
                        }
                    }
                }
            }
        }
    }
}

/** A photo URL the server sent host-relative, made absolute against the site. */
private fun absoluteUrl(url: String, origin: String): String =
    if (url.startsWith("http://") || url.startsWith("https://")) url else origin.trimEnd('/') + "/" + url.trimStart('/')

@Composable
private fun LineupLinkButton(link: SocialLink, artistName: String, origin: String, onOpen: (String) -> Unit) {
    val brand = LocalBrandTheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val spoken = stringResource(R.string.session_lineup_artist_link, artistName, link.label)
    // Muted to monochrome at rest, like the web's icon row; brand colour while
    // pressed. A small row nested under the name, glyphs 6dp apart, so the
    // targets are compact.
    val tint = if (pressed) null else MUTED
    Box(
        Modifier
            .width(28.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
            ) { onOpen(link.url) }
            .semantics { contentDescription = spoken }
            .alpha(if (pressed) 1f else MUTED_ALPHA),
        contentAlignment = Alignment.Center,
    ) {
        val bundled = SocialLinks.bundledIcon(link.platform)
        if (bundled != null) {
            Image(painterResource(bundled), contentDescription = null, colorFilter = tint, modifier = Modifier.size(18.dp))
            return@Box
        }
        val fallback = if (link.platform == "website") Icons.Default.Public else Icons.Default.Link
        val icon = SocialLinks.iconUrl(link.platform, origin)
        var failed by remember(icon) { mutableStateOf(icon == null) }
        if (failed) {
            Icon(fallback, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(18.dp))
        } else {
            AsyncImage(
                model = icon,
                contentDescription = null,
                colorFilter = tint,
                modifier = Modifier.size(18.dp),
                onError = { failed = true },
            )
        }
    }
}

private const val MUTED_ALPHA = 0.55f
private val MUTED = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * The order the row pictures and names its artists, so the first name is the
 * first face: headliners first, then artists with a photo, then the rest, each
 * group in running order and each artist once — the web's `lineupRowArtists`.
 */
internal fun lineupRowArtists(lineup: Lineup): List<LineupArtist> =
    lineup.sets
        .flatMap { set -> set.artists.map { it to set.headliner } }
        .distinctBy { it.first.id }
        // sortedBy is stable, so running order holds within each rank.
        .sortedBy { (artist, headliner) -> (if (headliner) 0 else 2) + (if (artist.imageUrl != null) 0 else 1) }
        .map { it.first }

/**
 * The first two of [lineupRowArtists] by name and the others as "+4" —
 * "VELVET NOISE, LUNAVALE +4", the web's `lineupRowNames`. Names sell a
 * night out; a count alone sent the buyer into the sheet to learn who was
 * playing.
 */
internal fun lineupRowNames(lineup: Lineup): Pair<String, Int> {
    val ordered = lineupRowArtists(lineup).map { it.name }
    return ordered.take(2).joinToString(", ") to maxOf(0, ordered.size - 2)
}
