package website.sessions.buyer.ui.session

import androidx.compose.foundation.background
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
import website.sessions.buyer.data.SessionDetail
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
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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
internal fun timeRangeText(start: Instant, end: Instant?, zone: ZoneId, locale: Locale): String {
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).withZone(zone)
    if (end == null || !end.isAfter(start) || Duration.between(start, end) >= Duration.ofDays(1)) return time.format(start)
    return "${time.format(start)} – ${time.format(end)}"
}

/** Whether the details sheet holds anything the page doesn't draw: today, the lineup. */
internal fun SessionDetail.detailsSheetHasMore(): Boolean = lineup?.sets?.isNotEmpty() == true || metadata.isNotEmpty()

/** "Lineup · Details": what the details sheet adds, for its row's subtitle. */
@Composable
internal fun SessionDetail.detailsSheetParts(): String = buildList {
    if (lineup?.sets?.isNotEmpty() == true) add(stringResource(R.string.session_see_more_part_lineup))
    add(stringResource(R.string.session_see_more_part_details))
}.joinToString(" · ")

/** The class's full details, over the page: what See more and About this class open. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SessionDetailsSheet(
    detail: SessionDetail,
    dateLine: String,
    coverUrl: String?,
    /** An event's poster: drawn whole, at its own shape. */
    posterWhole: Boolean,
    facts: List<SessionFact>,
    origin: String,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            coverUrl?.let {
                SessionCover(
                    it,
                    null,
                    null,
                    topInset = 0.dp,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)),
                    showsWhole = posterWhole,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    detail.title,
                    style = SessionsType.heroTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                Text(dateLine, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            detail.description?.takeIf { it.isNotBlank() }?.let {
                SelectionContainer {
                    Text(it, style = SessionsType.rowSubtitle.copy(lineHeight = 23.sp), color = brand.surfacePrimaryText)
                }
            }
            if (facts.isNotEmpty()) SessionFactList(facts)
            if (detail.metadata.isNotEmpty()) MetadataTiles(detail.metadata)
            AdmissionAgeFacts(detail.admissionAge)
            detail.trailer?.let { TrailerTile(it, onOpen = onOpenUrl) }
            detail.lineup?.let { LineupSection(it, origin = origin, onOpen = onOpenUrl) }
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
