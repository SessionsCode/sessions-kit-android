package website.sessions.buyer.ui.schedule

import website.sessions.core.design.SessionsModalBottomSheet
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.StaffRef
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ScheduleViewMode
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.icon
import website.sessions.buyer.data.BusinessData
import website.sessions.core.R as CoreR

/**
 * The business Schedule's one filter place, opened from the top bar's filter action — the
 * web's Filter menu: how it's laid out (View), then Location (without per-location pages, whose
 * switcher picks it), Activity, Staff, Time of day and, signed in, Booking. Each choice applies
 * at once; Reset turns every filter off.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterSheet(
    data: BusinessData,
    viewModel: ScheduleViewModel,
    /** Null on the search view: its results are a list, so the sheet has only filters. */
    mode: ScheduleViewMode?,
    onModeChange: (ScheduleViewMode) -> Unit,
    /** Signed in: the Booking filter, which has nothing to pick from signed out. */
    showsBooking: Boolean,
    onDismiss: () -> Unit,
) {
    val selectedLocations by viewModel.selectedLocations.collectAsState()
    val selectedActivities by viewModel.selectedActivities.collectAsState()
    val selectedInstructors by viewModel.selectedInstructors.collectAsState()
    val selectedTimes by viewModel.selectedTimes.collectAsState()
    val booking by viewModel.booking.collectAsState()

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
    val instructors = data.sessions.flatMap { it.instructors }.distinctBy { it.name }.sortedBy { it.name }

    ScheduleFilterSheetFrame(onDismiss = onDismiss, onReset = { viewModel.clearFilters() }) {
        if (mode != null) {
            FilterGroupHeader(stringResource(CoreR.string.design_schedule_mode_label))
            FilterSegments(
                options = ScheduleViewMode.entries.map { it to stringResource(it.label) },
                selected = mode,
                onSelect = onModeChange,
                icon = { it.icon },
            )
        }
        if (locationNames.size > 1) {
            FilterGroupHeader(stringResource(R.string.schedule_filter_location))
            locationNames.forEach { name ->
                FilterRow(name, name in selectedLocations, onToggle = { viewModel.toggleLocation(name) })
            }
        }
        if (activityNames.isNotEmpty()) {
            FilterGroupHeader(stringResource(R.string.schedule_filter_activity))
            activityNames.forEach { name ->
                FilterRow(name, name in selectedActivities, onToggle = { viewModel.toggleActivity(name) })
            }
        }
        StaffFilter(instructors, selectedInstructors, onToggle = viewModel::toggleInstructor)
        TimeOfDayFilter(selectedTimes, onToggle = viewModel::toggleTime)
        if (showsBooking) {
            FilterGroupHeader(stringResource(R.string.schedule_filter_booking))
            FilterSegments(
                options = listOf(
                    BookingFilter.Any to stringResource(R.string.schedule_booking_any),
                    BookingFilter.Booked to stringResource(R.string.schedule_booking_booked),
                    BookingFilter.NotBooked to stringResource(R.string.schedule_booking_not_booked),
                ),
                selected = booking,
                onSelect = viewModel::setBooking,
            )
        }
    }
}

/**
 * A schedule filter sheet's frame: the drag handle, the "Filter" heading with Reset across
 * from it, then [content] scrolling beneath.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleFilterSheetFrame(
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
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
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.schedule_filter),
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                TextButton(onClick = onReset) {
                    Text(stringResource(R.string.schedule_filter_clear), style = SessionsType.rowSubtitle, color = brand.accentText)
                }
            }
            content()
        }
    }
}

/** The staff who teach what's listed, each with their photo. */
@Composable
internal fun StaffFilter(staff: List<StaffRef>, selected: Set<String>, onToggle: (String) -> Unit) {
    if (staff.isEmpty()) return
    FilterGroupHeader(stringResource(R.string.schedule_filter_staff))
    staff.forEach { person ->
        FilterRow(
            label = person.name,
            selected = person.name in selected,
            onToggle = { onToggle(person.name) },
            leading = { Avatar(person.imageUrl, person.initials, diameter = 28.dp) },
        )
    }
}

/** Morning, Afternoon and Evening as Material filter chips: any number on, none for any time. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimeOfDayFilter(selected: Set<TimeOfDay>, onToggle: (TimeOfDay) -> Unit) {
    val brand = LocalBrandTheme.current
    FilterGroupHeader(stringResource(R.string.schedule_filter_time))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        TimeOfDay.entries.forEach { time ->
            val on = time in selected
            FilterChip(
                selected = on,
                onClick = { onToggle(time) },
                label = { Text(stringResource(time.label)) },
                leadingIcon = { Icon(if (on) Icons.Filled.Check else time.icon, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = brand.surfacePrimaryBackground,
                    labelColor = brand.surfacePrimaryText,
                    iconColor = brand.surfacePrimaryTextSubdued,
                    selectedContainerColor = brand.accent,
                    selectedLabelColor = brand.accentOn,
                    selectedLeadingIconColor = brand.accentOn,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = on,
                    borderColor = brand.surfacePrimaryBorder,
                ),
            )
        }
    }
}

internal val TimeOfDay.label: Int
    get() = when (this) {
        TimeOfDay.Morning -> R.string.schedule_time_morning
        TimeOfDay.Afternoon -> R.string.schedule_time_afternoon
        TimeOfDay.Evening -> R.string.schedule_time_evening
    }

internal val TimeOfDay.icon: ImageVector
    get() = when (this) {
        TimeOfDay.Morning -> Icons.Outlined.WbTwilight
        TimeOfDay.Afternoon -> Icons.Outlined.LightMode
        TimeOfDay.Evening -> Icons.Outlined.DarkMode
    }

/** One choice of a few, side by side: Material's single-choice segmented buttons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> FilterSegments(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    icon: ((T) -> ImageVector)? = null,
) {
    val brand = LocalBrandTheme.current
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = brand.accent.copy(alpha = 0.16f),
                    activeContentColor = brand.surfacePrimaryText,
                    activeBorderColor = brand.surfacePrimaryBorder,
                    inactiveContainerColor = brand.surfacePrimaryBackground,
                    inactiveContentColor = brand.surfacePrimaryText,
                    inactiveBorderColor = brand.surfacePrimaryBorder,
                ),
                icon = {
                    if (value == selected || icon == null) {
                        SegmentedButtonDefaults.Icon(value == selected)
                    } else {
                        Icon(icon(value), contentDescription = null, modifier = Modifier.size(SegmentedButtonDefaults.IconSize))
                    }
                },
            ) {
                Text(label, maxLines = 1)
            }
        }
    }
}

/** A labelled switch row: Account › Schedule's Booked. */
@Composable
internal fun FilterSwitchRow(label: String, icon: ImageVector, checked: Boolean, onChange: (Boolean) -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
        Spacer(Modifier.width(Spacing.md))
        Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = brand.accent, checkedThumbColor = brand.accentOn),
        )
    }
}

@Composable
internal fun FilterGroupHeader(title: String) {
    val brand = LocalBrandTheme.current
    Spacer(Modifier.height(Spacing.lg))
    Text(
        title,
        style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
        color = brand.surfacePrimaryTextSubdued,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(Spacing.sm))
}

@Composable
internal fun FilterRow(
    label: String,
    selected: Boolean,
    onToggle: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    // A checkbox in both states, so a row not yet picked still reads as one to pick.
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = Spacing.sm),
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
        Checkbox(
            checked = selected,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = brand.accent,
                checkmarkColor = brand.accentOn,
                uncheckedColor = brand.surfacePrimaryTextSubdued,
            ),
        )
    }
}

/**
 * The viewer's own schedule across businesses' filter sheet (Go's Schedule tab), opened from the
 * top bar's filter action: how it's laid out (View), then Business (only when the schedule spans
 * more than one, each with its mark), Activity, Staff and Time of day. Each choice applies at
 * once; Reset turns every facet off, never the layout.
 */
@Composable
fun MyScheduleFilterSheet(
    businesses: List<ScheduleBusinessOption>,
    activities: List<String>,
    staff: List<StaffRef>,
    filters: MyScheduleFilters,
    onChange: (MyScheduleFilters) -> Unit,
    mode: ScheduleViewMode,
    onModeChange: (ScheduleViewMode) -> Unit,
    onDismiss: () -> Unit,
) {
    fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value
    ScheduleFilterSheetFrame(onDismiss = onDismiss, onReset = { onChange(MyScheduleFilters()) }) {
        FilterGroupHeader(stringResource(CoreR.string.design_schedule_mode_label))
        FilterSegments(
            options = ScheduleViewMode.entries.map { it to stringResource(it.label) },
            selected = mode,
            onSelect = onModeChange,
            icon = { it.icon },
        )
        if (businesses.isNotEmpty()) {
            FilterGroupHeader(stringResource(R.string.schedule_filter_business))
            businesses.forEach { business ->
                FilterRow(
                    label = business.name,
                    selected = business.name in filters.businesses,
                    onToggle = { onChange(filters.copy(businesses = filters.businesses.toggled(business.name))) },
                    leading = {
                        Avatar(business.iconUrl, website.sessions.core.design.initials(business.name), diameter = 28.dp, rounded = true, brandFill = true)
                    },
                )
            }
        }
        if (activities.isNotEmpty()) {
            FilterGroupHeader(stringResource(R.string.schedule_filter_activity))
            activities.forEach { name ->
                FilterRow(name, name in filters.activities, onToggle = { onChange(filters.copy(activities = filters.activities.toggled(name))) })
            }
        }
        StaffFilter(staff, filters.staff, onToggle = { onChange(filters.copy(staff = filters.staff.toggled(it))) })
        TimeOfDayFilter(filters.times, onToggle = { onChange(filters.copy(times = filters.times.toggled(it))) })
    }
}
