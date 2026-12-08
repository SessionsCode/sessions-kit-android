package website.sessions.buyer.ui.leagues

import website.sessions.core.design.SessionsModalBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.InlineError
import website.sessions.core.design.ButtonVariant
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import website.sessions.core.design.Avatar
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Pill
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.buyer.data.TeamAbsence
import website.sessions.buyer.data.TeamBranding
import website.sessions.buyer.data.TeamDetail
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/*
 * The roster's actions: a player's availability (their own, or anyone's for a
 * captain), handing over captaincy, and the captain's branding. The Kotlin
 * twin of the iOS `TeamActionViews.swift`.
 */

/** A roster row: photo, role, absence, and the viewer's actions on that player. */
@Composable
internal fun TeamMemberRow(
    member: TeamDetail.Member,
    team: TeamDetail,
    onSetAvailability: () -> Unit,
    onHandOver: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val canSet = team.canSetAvailability(member)
    val canHandOver = team.canHandOver(member)
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.padding(start = Spacing.md, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(imageUrl = member.photoUrl, initials = leagueInitials(member.name), diameter = 36.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(member.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                if (member.isViewer) Pill(stringResource(R.string.leagues_you), brand.surfacePrimaryTextSubdued)
            }
            member.absence?.let { absence ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Pill(stringResource(absenceTagRes(absence.reason)), absenceTint())
                    absenceLine(absence)?.let {
                        Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 2)
                    }
                }
            }
        }
        when (member.role) {
            "captain" -> Pill(stringResource(R.string.leagues_role_captain), brand.accent)
            "substitute" -> Pill(stringResource(R.string.leagues_role_substitute), brand.surfacePrimaryTextSubdued)
        }
        if (canSet || canHandOver) {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.leagues_lineup_actions, member.name),
                        tint = brand.surfacePrimaryTextSubdued,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (canSet) {
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(if (member.isViewer) R.string.leagues_availability_own_action else R.string.leagues_availability_action))
                            },
                            onClick = {
                                menuOpen = false
                                onSetAvailability()
                            },
                        )
                    }
                    if (canHandOver) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.leagues_hand_over_action)) },
                            onClick = {
                                menuOpen = false
                                onHandOver()
                            },
                        )
                    }
                }
            }
        }
    }
}

/** When they are due back (or how long they have been out), then the note. */
@Composable
private fun absenceLine(absence: TeamAbsence): String? {
    val parts = mutableListOf<String>()
    val back = absence.expectedReturn
    val since = absence.since
    if (back != null) {
        parts += stringResource(R.string.leagues_availability_back_on, shortDate(back))
    } else if (since != null) {
        parts += stringResource(R.string.leagues_availability_out_since, shortDate(since.atZone(ZoneId.systemDefault()).toLocalDate()))
    }
    absence.note?.let { parts += it }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private val absenceReasons = listOf("injured", "away", "other")

private fun reasonRes(reason: String): Int = when (reason) {
    "injured" -> R.string.leagues_availability_reason_injured
    "away" -> R.string.leagues_availability_reason_away
    else -> R.string.leagues_availability_reason_other
}

/** One choice in an [InlineSelectRow]: its name, and optionally its glyph. */
private data class InlineOption<T>(val value: T, val label: String, val icon: ImageVector? = null)

/**
 * An inline select row: the field's label at the start, the chosen option (with
 * its icon) and a dropdown mark at the end, opening every option as a menu.
 * The twin of web's inline `SelectRow` and of an iOS form row's menu picker;
 * the sheet's status and reason both use it.
 */
@Composable
private fun <T> InlineSelectRow(label: String, options: List<InlineOption<T>>, selected: T, onChange: (T) -> Unit) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val current = options.first { it.value == selected }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(brandFieldShape())
            .border(1.dp, brand.surfacePrimaryText.copy(alpha = 0.12f), brandFieldShape())
            .clickable(role = Role.DropdownList) { open = true }
            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
            .semantics(mergeDescendants = true) { stateDescription = current.label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Spacing.sm))
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                current.icon?.let {
                    Icon(it, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(Spacing.xs))
                }
                Text(current.label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, maxLines = 1)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = brand.surfacePrimaryBackground) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        leadingIcon = option.icon?.let { icon -> { Icon(icon, contentDescription = null) } },
                        trailingIcon = if (option.value == selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null) }
                        } else {
                            null
                        },
                        onClick = {
                            open = false
                            onChange(option.value)
                        },
                        modifier = Modifier.semantics { this.selected = option.value == selected },
                    )
                }
            }
        }
    }
}

private fun statusRes(out: Boolean): Int =
    if (out) R.string.leagues_availability_out else R.string.leagues_availability_available

/** The status's glyph — web's `UserCheckIcon` / `UserRemoveIcon`. */
private fun statusIcon(out: Boolean): ImageVector =
    if (out) Icons.Outlined.PersonRemove else Icons.Outlined.HowToReg

/** The status first; the details of an absence only once it is one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TeamAvailabilitySheet(vm: TeamViewModel, member: TeamDetail.Member, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val saving by vm.saving.collectAsState()
    val error by vm.actionError.collectAsState()
    var out by remember { mutableStateOf(member.absence != null) }
    var reason by remember { mutableStateOf(member.absence?.reason) }
    var note by remember { mutableStateOf(member.absence?.note.orEmpty()) }
    var expectedReturn by remember { mutableStateOf(member.absence?.expectedReturn) }
    var pickingDate by remember { mutableStateOf(false) }

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            // Headed by "Set availability", with whose availability under it
            // and their photo beside it, as web's sheet header draws it.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(imageUrl = member.photoUrl, initials = leagueInitials(member.name), diameter = 40.dp)
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                    Text(stringResource(R.string.leagues_availability_action), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                    Text(
                        if (member.isViewer) stringResource(R.string.leagues_availability_own_heading) else member.name,
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
            }
            // A select row, not a segmented control: each status carries its
            // icon, as on web.
            InlineSelectRow(
                label = stringResource(R.string.leagues_availability_status),
                options = listOf(false, true).map { InlineOption(it, stringResource(statusRes(it)), statusIcon(it)) },
                selected = out,
                onChange = { out = it },
            )
            if (out) {
                // A row like the status above it, as on web.
                InlineSelectRow(
                    label = stringResource(R.string.leagues_availability_reason),
                    options = listOf(InlineOption<String?>(null, stringResource(R.string.leagues_availability_reason_none))) +
                        absenceReasons.map { InlineOption<String?>(it, stringResource(reasonRes(it))) },
                    selected = reason,
                    onChange = { reason = it },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.leagues_availability_expected_back), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                        Text(
                            expectedReturn?.let { shortDate(it) } ?: stringResource(R.string.leagues_availability_not_sure),
                            style = SessionsType.rowSubtitle,
                            color = brand.surfacePrimaryTextSubdued,
                        )
                    }
                    if (expectedReturn != null) {
                        IconButton(onClick = { expectedReturn = null }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.leagues_availability_clear_date), tint = brand.surfacePrimaryTextSubdued)
                        }
                    }
                    TextButton(onClick = { pickingDate = true }) {
                        Text(stringResource(R.string.leagues_availability_pick_date), color = brand.accentText)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.leagues_availability_note)) },
                    supportingText = { Text(stringResource(R.string.leagues_availability_note_help)) },
                    minLines = 2,
                    shape = brandFieldShape(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            InlineError(error?.resolve())
            SessionsButton(
                text = stringResource(R.string.leagues_save),
                loading = saving,
                onClick = { vm.setAvailability(member, out, reason, note, expectedReturn, onDismiss) },
            )
        }
    }

    if (pickingDate) {
        val today = LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (expectedReturn ?: today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                // Today or later — the day they expect to play again.
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(today)
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        expectedReturn = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickingDate = false
                }) { Text(stringResource(R.string.common_done), color = brand.accentText) }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.common_cancel), color = brand.accentText) }
            },
        ) { DatePicker(state) }
    }
}

/** Hand this teammate one or more of the viewer's leagues; with one, a confirmation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransferCaptaincySheet(vm: TeamViewModel, member: TeamDetail.Member, leagues: List<TeamDetail.CaptainedLeague>, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val saving by vm.saving.collectAsState()
    val error by vm.actionError.collectAsState()
    var selected by remember { mutableStateOf(leagues.map { it.id }.toSet()) }

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(stringResource(R.string.leagues_hand_over_heading), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            Text(
                if (leagues.size == 1) stringResource(R.string.leagues_hand_over_body_one, leagues[0].name, member.name)
                else stringResource(R.string.leagues_hand_over_body_many, member.name),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
            )
            if (leagues.size > 1) {
                Column {
                    leagues.forEach { league ->
                        val checked = league.id in selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .toggleable(value = checked, role = Role.Checkbox) {
                                    selected = if (it) selected + league.id else selected - league.id
                                }
                                .padding(vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = brand.accent))
                            Spacer(Modifier.width(Spacing.sm))
                            Text(league.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                        }
                    }
                }
            }
            InlineError(error?.resolve())
            SessionsButton(
                text = stringResource(R.string.leagues_hand_over_submit),
                loading = saving,
                enabled = selected.isNotEmpty(),
                onClick = { vm.transferCaptaincy(member, leagues.filter { it.id in selected }, onDismiss) },
            )
        }
    }
}

/** Colours a captain can pick from; any authored colour outside them still shows and can be removed. */
private val teamPalette = listOf(
    "#d32f2f", "#f57c00", "#fbc02d", "#388e3c", "#00897b", "#0288d1",
    "#1a237e", "#6a1b9a", "#ad1457", "#5d4037", "#212121", "#ffffff",
)

/**
 * A captain's branding: the icon, the abbreviation and three colour sets,
 * saved together. A picked icon uploads straight away (as the web's image
 * well does) but is only attached by Save.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TeamBrandingSheet(vm: TeamViewModel, branding: TeamBranding, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val saving by vm.saving.collectAsState()
    val uploadingIcon by vm.uploadingIcon.collectAsState()
    val error by vm.actionError.collectAsState()
    val scope = rememberCoroutineScope()
    var icon by remember { mutableStateOf(branding.icon) }
    var abbreviation by remember { mutableStateOf(branding.authoredAbbreviation.orEmpty()) }
    var primary by remember { mutableStateOf(branding.primary) }
    var home by remember { mutableStateOf(branding.homeJersey) }
    var away by remember { mutableStateOf(branding.awayJersey) }
    val dirty = icon?.id != branding.icon?.id || abbreviation.trim() != branding.authoredAbbreviation.orEmpty() ||
        primary != branding.primary || home != branding.homeJersey || away != branding.awayJersey

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(stringResource(R.string.leagues_branding_action), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            if (vm.canUploadIcon) {
                TeamIconWell(
                    iconUrl = icon?.url,
                    name = abbreviation.trim().ifEmpty { branding.abbreviation },
                    uploading = uploadingIcon,
                    enabled = !saving,
                    onPicked = { bytes -> scope.launch { vm.uploadIcon(bytes)?.let { icon = it } } },
                    onRemove = { icon = null },
                )
            }
            OutlinedTextField(
                value = abbreviation,
                onValueChange = { abbreviation = it.uppercase() },
                label = { Text(stringResource(R.string.leagues_branding_abbreviation)) },
                placeholder = { Text(branding.abbreviation) },
                singleLine = true,
                shape = brandFieldShape(),
                modifier = Modifier.fillMaxWidth(),
            )
            ColorSetEditor(stringResource(R.string.leagues_branding_colors), primary) { primary = it }
            ColorSetEditor(stringResource(R.string.leagues_branding_home_jersey), home) { home = it }
            ColorSetEditor(stringResource(R.string.leagues_branding_away_jersey), away) { away = it }
            InlineError(error?.resolve())
            SessionsButton(
                text = stringResource(R.string.leagues_save),
                loading = saving,
                enabled = dirty && !uploadingIcon,
                onClick = { vm.updateBranding(icon, abbreviation, primary, home, away, onDismiss) },
            )
        }
    }
}

/**
 * A team's icon slot — the web's `TeamIconWell`: the mark as it will be drawn
 * (the picture, or the lettering when there is none) beside the system photo
 * picker and, once there is a picture, Remove. [onPicked] gets the picture
 * already squared and compressed for the upload (null when unreadable).
 */
@Composable
internal fun TeamIconWell(
    iconUrl: String?,
    name: String,
    uploading: Boolean,
    enabled: Boolean,
    onPicked: (ByteArray?) -> Unit,
    onRemove: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch { onPicked(withContext(Dispatchers.IO) { squareIconImage(context, uri) }) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(stringResource(R.string.community_icon_label), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The mark is decoration; its progress is announced as a polite status instead.
            val status = if (uploading) stringResource(R.string.community_icon_uploading) else ""
            Box(
                Modifier.clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    if (status.isNotEmpty()) contentDescription = status
                },
                contentAlignment = Alignment.Center,
            ) {
                Avatar(imageUrl = iconUrl, initials = leagueInitials(name), diameter = 56.dp)
                if (uploading) CircularProgressIndicator(Modifier.size(24.dp), color = brand.accentText, strokeWidth = 2.dp)
            }
            Spacer(Modifier.width(Spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SessionsButton(
                    stringResource(if (iconUrl == null) R.string.community_icon_upload else R.string.community_icon_replace),
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    variant = ButtonVariant.Secondary,
                    enabled = enabled && !uploading,
                    fullWidth = false,
                )
                if (iconUrl != null) {
                    TextButton(onClick = onRemove, enabled = enabled && !uploading) {
                        Text(stringResource(R.string.community_icon_remove), color = brand.critical)
                    }
                }
            }
        }
    }
}

/** Fits a picked picture to the icon slot: a centred square, at most 512 px a side, under the 5 MB cap. */
internal fun squareIconImage(context: Context, uri: Uri): ByteArray? {
    val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
    val side = minOf(source.width, source.height)
    if (side <= 0) return null
    val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
    val target = minOf(side, 512)
    val scaled = if (target < side) Bitmap.createScaledBitmap(square, target, target, true) else square
    // Most crests are transparent: keep a PNG then, so they don't land on a black square.
    return ByteArrayOutputStream().use { out ->
        if (scaled.hasAlpha()) scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        else scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        out.toByteArray()
    }
}

/** One colour set: chosen swatches in order (tap to remove), then the palette to add from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSetEditor(title: String, colors: List<String>, onChange: (List<String>) -> Unit) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(title, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        if (colors.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                colors.forEach { hex ->
                    val label = stringResource(R.string.leagues_branding_remove_color, hex.uppercase())
                    Row(
                        Modifier
                            .clip(brand.radii.roundShape)
                            .background(brand.surfaceSecondaryBackground)
                            .clickable(onClickLabel = label) { onChange(colors - hex) }
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Swatch(hex, 20)
                        Text(hex.uppercase(), style = SessionsType.caption.copy(fontFamily = FontFamily.Monospace), color = brand.surfacePrimaryText)
                        Icon(Icons.Filled.Close, contentDescription = label, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        if (colors.size < TeamBranding.MAX_COLORS) {
            Text(stringResource(R.string.leagues_branding_add_color), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                teamPalette.filter { it !in colors }.forEach { hex ->
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .clickable(onClickLabel = hex.uppercase()) { onChange(colors + hex) },
                    ) { Swatch(hex, 32) }
                }
            }
        }
    }
}

@Composable
private fun Swatch(hex: String, size: Int) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(BrandTheme.parseHex(hex) ?: brand.surfaceSecondaryBackground)
            .border(1.dp, brand.surfacePrimaryBorder, CircleShape),
    )
}

