package website.sessions.buyer.ui.schedule

import website.sessions.core.design.SessionsModalBottomSheet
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import website.sessions.buyer.data.BusinessData

/**
 * Bottom sheet listing the distinct locations, activities, and instructors found
 * in the loaded sessions. Each option is a toggle row wired straight to the
 * [ScheduleViewModel] selection sets; a "Clear" action resets everything.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
    data: BusinessData,
    viewModel: ScheduleViewModel,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val selectedLocations by viewModel.selectedLocations.collectAsState()
    val selectedActivities by viewModel.selectedActivities.collectAsState()
    val selectedInstructors by viewModel.selectedInstructors.collectAsState()

    // With per-location pages the bar's location switcher picks the location,
    // so the sheet leaves its location facet out.
    val locationNames = if (data.hasLocationPages) emptyList() else data.sessions
        .mapNotNull { it.locationName?.takeIf { name -> name.isNotBlank() } }
        .distinct()
        .sorted()
    val activityNames = data.sessions
        .mapNotNull { it.activityName?.takeIf { name -> name.isNotBlank() } }
        .distinct()
        .sorted()
    val instructors = data.sessions
        .flatMap { it.instructors }
        .distinctBy { it.name }
        .sortedBy { it.name }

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
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.schedule_filter_title), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                TextButton(onClick = { viewModel.clearFilters() }) {
                    Text(stringResource(R.string.schedule_filter_clear), style = SessionsType.rowSubtitle, color = brand.accentText)
                }
            }

            if (locationNames.isNotEmpty()) {
                FilterGroupHeader(stringResource(R.string.schedule_filter_locations))
                locationNames.forEach { name ->
                    FilterRow(
                        label = name,
                        selected = name in selectedLocations,
                        onToggle = { viewModel.toggleLocation(name) },
                    )
                }
            }

            if (activityNames.isNotEmpty()) {
                FilterGroupHeader(stringResource(R.string.schedule_filter_activities))
                activityNames.forEach { name ->
                    FilterRow(
                        label = name,
                        selected = name in selectedActivities,
                        onToggle = { viewModel.toggleActivity(name) },
                    )
                }
            }

            if (instructors.isNotEmpty()) {
                FilterGroupHeader(stringResource(R.string.schedule_filter_instructors))
                instructors.forEach { staff ->
                    FilterRow(
                        label = staff.name,
                        selected = staff.name in selectedInstructors,
                        onToggle = { viewModel.toggleInstructor(staff.name) },
                        leading = { Avatar(staff.imageUrl, staff.initials, diameter = 28.dp) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterGroupHeader(title: String) {
    val brand = LocalBrandTheme.current
    Spacer(Modifier.height(Spacing.lg))
    Text(
        title,
        style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
        color = brand.surfacePrimaryTextSubdued,
    )
    Spacer(Modifier.height(Spacing.xs))
}

@Composable
private fun FilterRow(
    label: String,
    selected: Boolean,
    onToggle: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(Spacing.md))
        }
        Text(
            label,
            style = SessionsType.rowTitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.width(Spacing.lg), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = stringResource(R.string.schedule_filter_selected),
                    tint = brand.accentText,
                )
            }
        }
    }
}
