package website.sessions.buyer.ui.session

import website.sessions.core.design.SessionsModalBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.ui.home.SocialIconRow
import website.sessions.buyer.ui.booking.FavoriteInstructorButton
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ResourceHeader
import website.sessions.core.design.ResourceTopAppBar
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsCloseButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.formatClockRange
import website.sessions.core.util.localizedFormatter
import website.sessions.buyer.data.StaffDetail
import website.sessions.buyer.data.StaffSessionRef
import website.sessions.core.util.openCustomTab

/**
 * Profile sheet for one instructor. Their big photo, with the favourite heart
 * beside it (where a business's page keeps its heart by its mark), then their
 * name and pronouns open it as a resource header that folds into the bar as the sheet
 * scrolls, leaving the X, a small photo and the name. Under it, as one block,
 * the bio and a row of round social icons (the web's `InstructorBio`); then
 * upcoming sessions on date tiles, with See all as the card's last row.
 * Mirrors the iOS staff sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffSheet(
    staff: StaffDetail,
    timezone: String?,
    onSeeAll: () -> Unit,
    /** Opens one of the staff member's upcoming sessions, as the iOS sheet does. */
    onOpenSession: (StaffSessionRef) -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val origin = Deps.current.origin
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val formatters = remember(timezone) { DateFormatters(timezone) }
    // The header folds first as the list scrolls up, and opens again before the
    // sheet itself is dragged down.
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfaceSecondaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(Modifier.fillMaxWidth().nestedScroll(scrollBehavior.nestedScrollConnection)) {
            ResourceTopAppBar(
                header = staffResourceHeader(staff),
                scrollBehavior = scrollBehavior,
                navigationIcon = { SessionsCloseButton(onClick = onDismiss) },
                collapsedMark = { Avatar(imageUrl = staff.imageUrl, initials = staff.initials, diameter = 28.dp, colorSeed = staff.name) },
                containerColor = brand.surfaceSecondaryBackground,
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                StaffAbout(staff, origin = origin, onOpenLink = { openCustomTab(context, it) })

                if (staff.upcoming.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        SectionHeader(title = stringResource(R.string.session_staff_upcoming))
                        SessionsCard(padding = 0.dp) {
                            Column {
                                staff.upcoming.forEach { ref ->
                                    UpcomingStaffRow(ref = ref, formatters = formatters, onClick = { onOpenSession(ref) })
                                    RowDivider(Modifier.padding(start = DividerInset))
                                }
                                // The rest of their schedule as the card's last row: the web list's foot.
                                SeeAllRow(onClick = onSeeAll)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The staff member's photo, name and pronouns as a [ResourceHeader]: the big
 * avatar with the favourite heart beside it, the name as the heading under it,
 * as the business home's profile header leads. Shared with any surface that heads
 * itself with the person (a long-press preview of the instructor chip).
 */
@Composable
fun staffResourceHeader(staff: StaffDetail, showsFavorite: Boolean = true): ResourceHeader =
    ResourceHeader(
        name = staff.name,
        identifyingLine = staff.pronouns,
        // The name under it says who this is; the initials aren't read twice.
        media = {
            Box(Modifier.clearAndSetSemantics {}) {
                Avatar(imageUrl = staff.imageUrl, initials = staff.initials, diameter = website.sessions.buyer.ui.home.blocks.PROFILE_MARK_SIZE, colorSeed = staff.name)
            }
        },
        trailing = if (showsFavorite) ({ FavoriteInstructorButton(staffId = staff.id, name = staff.name, onProfile = true) }) else null,
        // The business home's profile shape: the big face, the heart beside it, the name under it.
        stacked = true,
    )

/** The bio over a row of round social icons, the web's `InstructorBio`; nothing when both are empty. */
@Composable
fun StaffAbout(staff: StaffDetail, origin: String, onOpenLink: (String) -> Unit) {
    val brand = LocalBrandTheme.current
    val bio = staff.bio?.takeIf { it.isNotBlank() }
    if (bio == null && staff.socialLinks.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        bio?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
        if (staff.socialLinks.isNotEmpty()) {
            // The touch targets overhang the icons; pull the row back to the text's edge.
            Box(Modifier.offset(x = (-4).dp)) {
                SocialIconRow(staff.socialLinks, origin = origin, onOpen = onOpenLink)
            }
        }
    }
}

@Composable
private fun SeeAllRow(onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = DividerInset, end = Spacing.lg)
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.common_see_all),
            style = SessionsType.rowTitle,
            color = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = brand.surfacePrimaryTextSubdued,
        )
    }
}

internal val TileSize = 44.dp

/** Where a row's divider starts: past the date tile, under the title. */
private val DividerInset = Spacing.lg + TileSize + Spacing.md

@Composable
private fun UpcomingStaffRow(ref: StaffSessionRef, formatters: DateFormatters, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    val locale = LocalConfiguration.current.locales[0]
    // The locale's own clock ("18:00–19:00" in French, the web's "6:00–7:00 pm"
    // in English), and its own day order for the spoken date.
    val times = remember(ref.startAt, ref.endAt, formatters.zone, locale) {
        formatClockRange(ref.startAt, ref.endAt, formatters.zone, locale)
    }
    val spoken = remember(ref.startAt, formatters.zone, locale, times) {
        "${localizedFormatter("EEEEMMMMd", formatters.zone, locale).format(ref.startAt)}, $times"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            // The tile is drawn for the eye; the row says its whole date aloud.
            .semantics(mergeDescendants = true) { contentDescription = "${ref.name}, $spoken" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        DateTile(ref.startAt, formatters.zone)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                ref.name,
                style = SessionsType.rowTitle,
                color = brand.surfacePrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // No line limit: at a large font scale the range wraps rather than
            // being cut off mid-time.
            Text(
                times,
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = brand.surfacePrimaryTextSubdued,
        )
    }
}

/** The weekday over the day, on a faint wash: the web's `DateTile` and the home account card's. */
@Composable
internal fun DateTile(startAt: Instant, zone: ZoneId) {
    val brand = LocalBrandTheme.current
    val locale = LocalConfiguration.current.locales[0]
    val weekday = remember(startAt, zone, locale) {
        localizedFormatter("EEE", zone, locale).format(startAt).trimEnd('.').uppercase(locale)
    }
    val day = remember(startAt, zone, locale) { localizedFormatter("d", zone, locale).format(startAt) }
    Column(
        Modifier
            // A fixed width lines the numerals up; the height grows with a large font scale.
            .width(TileSize)
            .heightIn(min = TileSize)
            .background(brand.surfacePrimaryText.copy(alpha = 0.06f), RoundedCornerShape(brand.radii.nested.sm))
            .clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(weekday, style = SessionsType.badgeLabel, color = brand.surfacePrimaryTextSubdued)
        Text(
            day,
            style = SessionsType.rowTitleStrong.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 18.sp),
            color = brand.surfacePrimaryText,
        )
    }
}

@Composable
private fun RowDivider(modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(brand.surfacePrimaryBorder.copy(alpha = 0.6f)),
    )
}
