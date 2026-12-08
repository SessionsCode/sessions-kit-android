package website.sessions.buyer.ui.session

import website.sessions.core.design.SessionsModalBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.ui.booking.FavoriteInstructorButton
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import website.sessions.core.util.DateFormatters
import website.sessions.core.social.SocialLink
import website.sessions.buyer.data.StaffDetail
import website.sessions.buyer.data.StaffSessionRef
import website.sessions.core.util.openCustomTab

/**
 * Profile sheet for one instructor: header, bio, upcoming sessions, and social
 * links that hand off to a Custom Tab. Mirrors the iOS staff detail sheet.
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val formatters = remember(timezone) { DateFormatters(timezone) }

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            // Header.
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Avatar(imageUrl = staff.imageUrl, initials = staff.initials, diameter = 96.dp)
                Text(staff.name, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                FavoriteInstructorButton(staffId = staff.id, name = staff.name)
                staff.pronouns?.takeIf { it.isNotBlank() }?.let { pronouns ->
                    Text(pronouns, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
            }

            staff.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                Text(bio, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
            }

            if (staff.upcoming.isNotEmpty()) {
                SectionHeader(
                    title = stringResource(R.string.session_staff_upcoming),
                    actionLabel = stringResource(R.string.common_see_all),
                    onAction = onSeeAll,
                )
                Column {
                    staff.upcoming.forEachIndexed { index, ref ->
                        UpcomingStaffRow(ref = ref, formatters = formatters, onClick = { onOpenSession(ref) })
                        if (index < staff.upcoming.lastIndex) RowDivider()
                    }
                }
            }

            if (staff.socialLinks.isNotEmpty()) {
                SectionHeader(title = stringResource(R.string.session_staff_links))
                Column {
                    staff.socialLinks.forEachIndexed { index, link ->
                        SocialRow(link = link, onClick = { openCustomTab(context, link.url) })
                        if (index < staff.socialLinks.lastIndex) RowDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingStaffRow(ref: StaffSessionRef, formatters: DateFormatters, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(ref.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
        Text(
            formatters.longDateTime(ref.startAt, ref.endAt),
            style = SessionsType.caption,
            color = brand.accentText,
        )
    }
}

@Composable
private fun SocialRow(link: SocialLink, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            link.displayText,
            style = SessionsType.rowTitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(Spacing.sm))
        Icon(
            Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = brand.accentText,
            modifier = Modifier.width(20.dp),
        )
    }
}

@Composable
private fun RowDivider() {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(brand.surfacePrimaryBorder.copy(alpha = 0.6f)),
    )
}
