package website.sessions.buyer.ui.booking


import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.util.rethrowIfCancellation
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import website.sessions.core.design.BrandColorScheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import website.sessions.core.util.localizedFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.Toast
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.UserFacingException
import website.sessions.core.design.rememberConfirmationState
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.Icons as MaterialIcons
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.model.Id
import website.sessions.buyer.data.AlertContext
import website.sessions.buyer.data.AlertKinds
import website.sessions.buyer.data.AlertDraft
import website.sessions.buyer.data.AlertSave
import website.sessions.buyer.data.AlertViewer
import website.sessions.buyer.data.AvailabilityAlert
import website.sessions.buyer.data.BookingManagementRepository
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

private val ALERT_DAYS = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
private const val AFTERNOON = 12 * 60
private const val EVENING = 18 * 60

private enum class TimePreset(val from: Int?, val until: Int?, val label: Int) {
    Any(null, null, R.string.alerts_time_any),
    Morning(null, AFTERNOON, R.string.alerts_time_morning),
    Afternoon(AFTERNOON, EVENING, R.string.alerts_time_afternoon),
    Evening(EVENING, null, R.string.alerts_time_evening),
    Custom(null, null, R.string.alerts_time_custom),
    ;

    companion object {
        fun of(from: Int?, until: Int?): TimePreset =
            if (from == null && until == null) Any else entries.firstOrNull { it != Custom && it != Any && it.from == from && it.until == until } ?: Custom
    }
}

/**
 * "Notify me about new sessions" on a session that can't be booked, offered from the session
 * page's ⋯ menu ([website.sessions.buyer.ui.session.SessionMoreMenu]): who, which days, what time
 * of day, and how to reach the viewer, set up, changed or deleted from one sheet. The web's
 * `SessionAvailabilityAlert`, which leads its session sheet's ⋯ menu too.
 */
@Stable
class SessionAlertOffer internal constructor() {
    /** The menu offers it: a session the viewer holds no place on that can't be booked. */
    var offered by mutableStateOf(false)
        internal set

    /** An alert is already set (and not paused): the item says how it reaches the viewer. */
    var setChannels by mutableStateOf<List<String>?>(null)
        internal set

    internal var onOpen: () -> Unit = {}

    /** Signed out, signs in first so the alert knows where to reach them. */
    fun open() = onOpen()
}

/** The menu item's words: "Notify me about new sessions", or how a set alert reaches them. */
@Composable
fun SessionAlertOffer.label(): String =
    setChannels?.let { stringResource(R.string.alerts_sessions_trigger_set, channelList(it)) }
        ?: stringResource(R.string.alerts_sessions_trigger)

/**
 * The page's one alert offer for [sessionId], loaded once whichever bar draws the menu, with the
 * sheet it opens. Null (a place held, still loading) offers nothing.
 */
@Composable
fun rememberSessionAlertOffer(sessionId: Id?): SessionAlertOffer {
    val offer = remember { SessionAlertOffer() }
    val container = Deps.current
    val repo = container.bookingManagement
    val phase by container.session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    val toasts = LocalToastCenter.current
    var alertContext by remember { mutableStateOf<AlertContext?>(null) }
    var viewer by remember { mutableStateOf<AlertViewer?>(null) }
    var viewerFailed by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    // Here rather than in the sheet: deleting closes the sheet, and the
    // confirmation still has to report the outcome after it has gone.
    val confirm = rememberConfirmationState()
    ConfirmationHost(confirm)
    val scope = rememberCoroutineScope()

    suspend fun loadViewer(activity: Id?) {
        viewerFailed = false
        val loaded = runCatching { repo.alertViewer(activity) }.getOrNull()
        viewer = loaded
        viewerFailed = loaded == null
    }
    LaunchedEffect(sessionId, signedIn) {
        if (sessionId == null) {
            alertContext = null
            return@LaunchedEffect
        }
        alertContext = runCatching { repo.alertContext(sessionId) }.getOrNull()
        if (signedIn) alertContext?.let { loadViewer(it.activityId) } else viewer = null
    }
    val ctx = alertContext?.takeIf { it.eligible && sessionId != null }
    val existing = viewer?.alerts?.firstOrNull { it.kind == "sessionsOpen" && it.status != "sent" }
    offer.offered = ctx != null
    offer.setChannels = existing?.takeIf { it.status != "paused" }?.channels
    offer.onOpen = {
        if (ctx != null) {
            if (signedIn) {
                editing = true
            } else {
                container.session.requestSignIn(SignInIntent.Browse) {
                    scope.launch {
                        loadViewer(ctx.activityId)
                        editing = true
                    }
                }
            }
        }
    }

    if (editing && ctx != null) {
        AvailabilityAlertSheet(
            repo = repo,
            context = ctx,
            viewer = viewer,
            existing = existing,
            confirm = confirm,
            onSaved = { message, alert ->
                message?.let { toasts.show(it) }
                viewer = viewer?.let { v -> v.copy(alerts = listOfNotNull(alert) + v.alerts.filter { it.id != existing?.id }) }
                editing = false
            },
            onDismiss = { editing = false },
            viewerFailed = viewerFailed,
            onRetryViewer = { scope.launch { loadViewer(ctx.activityId) } },
        )
    }
    return offer
}

@Composable
internal fun channelList(channels: List<String>): String {
    val words = channels.mapNotNull {
        when (it) {
            "email" -> stringResource(R.string.alerts_by_email)
            "push" -> stringResource(R.string.alerts_by_push)
            "sms" -> stringResource(R.string.alerts_by_text)
            else -> null
        }
    }
    return when (words.size) {
        0 -> ""
        1 -> words[0]
        else -> stringResource(R.string.alerts_list_and, words.dropLast(1).joinToString(", "), words.last())
    }
}

private fun dayName(day: String, style: TextStyle = TextStyle.SHORT): String =
    DayOfWeek.valueOf(day.uppercase()).getDisplayName(style, Locale.getDefault())

/**
 * The alert sheet. [signUps] is "Notify me when sign-ups open" on a league —
 * only how to reach the viewer; otherwise who, which days and what time too.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AvailabilityAlertSheet(
    repo: BookingManagementRepository,
    context: AlertContext,
    viewer: AlertViewer?,
    existing: AvailabilityAlert?,
    confirm: website.sessions.core.design.ConfirmationState,
    onSaved: (String?, AvailabilityAlert?) -> Unit,
    onDismiss: () -> Unit,
    signUps: Boolean = false,
    /** The viewer's channels couldn't be read: an inline error with Retry instead of the skeleton. */
    viewerFailed: Boolean = false,
    onRetryViewer: (() -> Unit)? = null,
    /** Who leads the activity, for the "With" picker when [context] has none. */
    staff: List<website.sessions.buyer.data.AlertStaff> = emptyList(),
) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    val available = viewer?.channels?.filter { it in setOf("email", "push", "sms") }?.ifEmpty { null } ?: listOf("email")
    var staffId by remember { mutableStateOf(existing?.staff?.id ?: if (existing == null) context.seedStaff else null) }
    var anywhere by remember { mutableStateOf(existing != null && existing.activityId == null) }
    var days by remember { mutableStateOf(existing?.daysOfWeek?.ifEmpty { null }?.toSet() ?: ALERT_DAYS.toSet()) }
    var preset by remember { mutableStateOf(TimePreset.of(existing?.from, existing?.until)) }
    var customFrom by remember { mutableIntStateOf(existing?.from?.takeIf { preset == TimePreset.Custom } ?: (9 * 60)) }
    var customUntil by remember { mutableIntStateOf(existing?.until?.takeIf { preset == TimePreset.Custom } ?: (17 * 60)) }
    var channels by remember { mutableStateOf(existing?.channels?.toSet() ?: setOf("email")) }
    var phone by remember { mutableStateOf(existing?.smsPhone ?: viewer?.phone.orEmpty()) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val customInvalid = preset == TimePreset.Custom && customFrom >= customUntil
    val canSave = viewer != null && !saving && (signUps || (days.isNotEmpty() && !customInvalid)) && channels.any { it in available }
    val staffOptions = (context.staff + staff + listOfNotNull(existing?.staff)).distinctBy { it.id }
    val needsNumber = stringResource(R.string.alerts_text_needs_number)
    val deleted = stringResource(R.string.alerts_deleted_toast)
    val deleteHeading = stringResource(R.string.alerts_delete_heading)
    val deleteBody = stringResource(R.string.alerts_delete_body)
    val deleteLabel = stringResource(R.string.alerts_delete)
    val deleteFailed = stringResource(R.string.alerts_delete_failed)
    val savedTemplates = SavedTemplates(
        plain = stringResource(R.string.alerts_sessions_summary),
        withStaff = stringResource(R.string.alerts_sessions_summary_with_staff),
        anywhere = stringResource(R.string.alerts_sessions_summary_anywhere),
    )
    val signUpsSummary = stringResource(R.string.signups_alert_summary)
    val channelWords = channelList(channels.filter { it in available })
    val whenWords = whenPhrase(days, preset, customFrom, customUntil)

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfaceSecondaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    // Opened by My alerts' Update, it says so; new, it repeats its trigger.
                    stringResource(
                        when {
                            existing != null -> R.string.alerts_update_heading
                            signUps -> R.string.signups_alert_heading
                            else -> R.string.alerts_sessions_heading
                        },
                    ),
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                // An alert that exists can go: Delete is the header's ⋮ menu's End item, last and
                // red, never a button under Save. It confirms before anything is deleted.
                if (existing != null) {
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.common_more_actions), tint = brand.surfacePrimaryTextSubdued)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = brand.surfacePrimaryBackground) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.alerts_delete), color = brand.critical) },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = brand.critical) },
                                onClick = {
                                    menuOpen = false
                                    confirm.request(
                                        ConfirmationRequest(
                                            title = deleteHeading,
                                            message = deleteBody,
                                            confirmLabel = deleteLabel,
                                            successMessage = deleted,
                                            failureMessage = deleteFailed,
                                            illustration = ConfirmIllustrationKind.Delete,
                                        ) {
                                            repo.deleteAlert(existing.id)?.let { throw UserFacingException(it) }
                                            onSaved(null, null)
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
            if (context.activityName.isNotBlank()) {
                Text(context.activityName, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            error?.let { Text(it.ifBlank { stringResource(R.string.manage_error_generic) }, style = SessionsType.caption, color = brand.critical) }

            if (!signUps && staffOptions.isNotEmpty()) {
                Label(stringResource(R.string.alerts_with_label))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    FilterChip(selected = staffId == null, onClick = { staffId = null }, label = { Text(stringResource(R.string.alerts_anyone)) })
                    staffOptions.forEach { option ->
                        FilterChip(selected = staffId == option.id, onClick = { staffId = option.id }, label = { Text(option.name) })
                    }
                }
                val selected = staffOptions.firstOrNull { it.id == staffId }
                if (selected != null && existing == null) {
                    Label(stringResource(R.string.alerts_what_label))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        FilterChip(selected = !anywhere, onClick = { anywhere = false }, label = { Text(context.activityName) })
                        FilterChip(selected = anywhere, onClick = { anywhere = true }, label = { Text(stringResource(R.string.alerts_anything_they_lead, selected.name)) })
                    }
                }
            }

            if (!signUps) {
            Label(stringResource(R.string.alerts_days_label))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ALERT_DAYS.forEach { day ->
                    val on = day in days
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                            .background(if (on) brand.accent else brand.surfaceTertiaryBackground, brand.radii.roundShape)
                            // The tertiary fill is close to a light sheet's own background,
                            // so an off day also takes the attendance pills' hairline.
                            .border(1.dp, if (on) Color.Transparent else brand.surfacePrimaryBorder, brand.radii.roundShape)
                            .clickable { days = if (on) days - day else days + day },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(dayName(day, TextStyle.NARROW), style = SessionsType.caption, color = if (on) brand.accentOn else brand.surfacePrimaryText)
                    }
                }
            }
            if (days.isEmpty()) Text(stringResource(R.string.alerts_no_days_help), style = SessionsType.caption, color = brand.critical)

            Label(stringResource(R.string.alerts_time_label))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                TimePreset.entries.forEach { option ->
                    FilterChip(selected = preset == option, onClick = { preset = option }, label = { Text(stringResource(option.label)) })
                }
            }
            if (preset == TimePreset.Custom) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TimeStepper(stringResource(R.string.alerts_time_from), customFrom, Modifier.weight(1f)) { customFrom = it }
                    TimeStepper(stringResource(R.string.alerts_time_until), customUntil, Modifier.weight(1f)) { customUntil = it }
                }
                if (customInvalid) Text(stringResource(R.string.alerts_time_invalid), style = SessionsType.caption, color = brand.critical)
            }
            }

            Label(stringResource(R.string.alerts_reach_label))
            if (viewer == null && viewerFailed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.alerts_parity_load_error),
                        style = SessionsType.caption,
                        color = brand.critical,
                        modifier = Modifier.weight(1f),
                    )
                    onRetryViewer?.let { retry -> TextButton(onClick = retry) { Text(stringResource(R.string.manage_update_preview_retry)) } }
                }
            } else if (viewer == null) {
                SkeletonView(Modifier.fillMaxWidth().heightIn(min = 48.dp))
            } else {
                if ("email" in available) {
                    ChannelRow(stringResource(R.string.alerts_email_channel), viewer.email, "email" in channels) { on ->
                        channels = if (on) channels + "email" else channels - "email"
                    }
                }
                if ("push" in available) {
                    ChannelRow(stringResource(R.string.alerts_push_channel), stringResource(R.string.alerts_push_channel_help), "push" in channels) { on ->
                        channels = if (on) channels + "push" else channels - "push"
                    }
                }
                if ("sms" in available && context.businessName.isNotBlank()) {
                    ChannelRow(stringResource(R.string.alerts_text_channel), stringResource(R.string.alerts_sms_disclosure, context.businessName), "sms" in channels) { on ->
                        channels = if (on) channels + "sms" else channels - "sms"
                    }
                    if ("sms" in channels) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it; phoneError = null },
                            label = { Text(stringResource(R.string.alerts_phone_label)) },
                            singleLine = true,
                            isError = phoneError != null,
                            supportingText = phoneError?.let { { Text(it) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = brandFieldShape(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            SessionsButton(
                text = stringResource(if (existing == null) R.string.alerts_save else R.string.alerts_update),
                loading = saving,
                enabled = canSave,
                onClick = {
                    val send = listOf("email", "push", "sms").filter { it in channels && it in available }
                    val number = if ("sms" in send) phone.trim() else null
                    if (number == "") {
                        phoneError = needsNumber
                        return@SessionsButton
                    }
                    val window = when (preset) {
                        TimePreset.Custom -> customFrom to customUntil
                        else -> preset.from to preset.until
                    }
                    val draft = AlertDraft(
                        staffId = staffId,
                        anywhere = anywhere,
                        // Every day picked reads as no day filter: it already matches any day.
                        daysOfWeek = if (days.size == ALERT_DAYS.size) emptyList() else ALERT_DAYS.filter { it in days },
                        from = window.first,
                        until = window.second,
                        channels = send,
                        smsPhone = number,
                        kind = if (signUps) AlertKinds.SIGN_UPS else AlertKinds.SESSIONS,
                    )
                    scope.launch {
                        saving = true
                        error = null
                        try {
                            when (val result = repo.saveAlert(existing?.id, context.activityId, draft)) {
                                is AlertSave.Saved -> {
                                    val staffName = result.alert.staff?.name
                                    val message = when {
                                        signUps -> signUpsSummary.format(channelWords, context.activityName)
                                        staffName != null && result.alert.activityId == null -> savedTemplates.anywhere.format(channelWords, staffName, whenWords)
                                        staffName != null -> savedTemplates.withStaff.format(channelWords, context.activityName, staffName, whenWords)
                                        else -> savedTemplates.plain.format(channelWords, context.activityName, whenWords)
                                    }
                                    onSaved(message, result.alert)
                                }
                                is AlertSave.PhoneProblem -> phoneError = result.message
                                is AlertSave.Failed -> error = result.message
                            }
                        } catch (e: Exception) {
                            e.rethrowIfCancellation()
                            error = e.message.orEmpty()
                        } finally {
                            saving = false
                        }
                    }
                },
            )
        }
    }

}

private data class SavedTemplates(val plain: String, val withStaff: String, val anywhere: String)

@Composable
private fun whenPhrase(days: Set<String>, preset: TimePreset, from: Int, until: Int): String {
    val parts = mutableListOf<String>()
    if (days.size != ALERT_DAYS.size && days.isNotEmpty()) {
        parts += stringResource(R.string.alerts_summary_days, ALERT_DAYS.filter { it in days }.joinToString(", ") { dayName(it, TextStyle.FULL) })
    }
    when (preset) {
        TimePreset.Any -> Unit
        TimePreset.Morning -> parts += stringResource(R.string.alerts_summary_morning)
        TimePreset.Afternoon -> parts += stringResource(R.string.alerts_summary_afternoon)
        TimePreset.Evening -> parts += stringResource(R.string.alerts_summary_evening)
        TimePreset.Custom -> parts += stringResource(R.string.alerts_summary_between, clock(from), clock(until))
    }
    return if (parts.isEmpty()) stringResource(R.string.alerts_summary_any_time) else parts.joinToString(" ")
}

private fun clock(minutes: Int): String =
    LocalTime.of(minutes / 60, minutes % 60).format(localizedFormatter("jmm"))

@Composable
private fun Label(text: String) {
    Text(text, style = SessionsType.caption, color = LocalBrandTheme.current.surfacePrimaryTextSubdued)
}

@Composable
private fun ChannelRow(label: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            detail?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
        }
        Spacer(Modifier.width(Spacing.sm))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A time of day in half-hour steps. */
@Composable
private fun TimeStepper(label: String, minutes: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val brand = LocalBrandTheme.current
    Column(modifier) {
        Label(label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(maxOf(0, minutes - 30)) }) {
                Icon(MaterialIcons.Filled.Remove, contentDescription = stringResource(R.string.alerts_time_earlier, label))
            }
            Text(clock(minutes), style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            IconButton(onClick = { onChange(minOf(23 * 60 + 30, minutes + 30)) }) {
                Icon(MaterialIcons.Filled.Add, contentDescription = stringResource(R.string.alerts_time_later, label))
            }
        }
    }
}

/** The viewer's favourite instructors, read once and kept in step as hearts are tapped. */
object FavoriteInstructors {
    private val _ids = MutableStateFlow<Set<Id>?>(null)
    val ids = _ids.asStateFlow()

    suspend fun load(repo: BookingManagementRepository, force: Boolean = false) {
        if (_ids.value != null && !force) return
        runCatching { repo.favoriteInstructors() }.onSuccess { _ids.value = it }
    }

    /** Flips the heart; returns the refusal, or null. */
    suspend fun toggle(repo: BookingManagementRepository, staff: Id): Pair<Boolean, String?> {
        val adding = staff !in _ids.value.orEmpty()
        _ids.value = if (adding) _ids.value.orEmpty() + staff else _ids.value.orEmpty() - staff
        val error = runCatching { repo.setFavoriteInstructor(staff, adding) }.getOrElse { it.message.orEmpty() }
        if (error != null) _ids.value = if (adding) _ids.value.orEmpty() - staff else _ids.value.orEmpty() + staff
        return adding to error
    }
}

/** A heart that adds an instructor to the viewer's favourites, or takes them off. */
@Composable
fun FavoriteInstructorButton(
    staffId: Id,
    name: String,
    /** Beside a big avatar (the staff sheet's header): the business home's tinted round ([ProfileHeart]). */
    onProfile: Boolean = false,
) {
    val container = Deps.current
    val repo = container.bookingManagement
    val phase by container.session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    val ids by FavoriteInstructors.ids.collectAsState()
    val on = staffId in ids.orEmpty()
    val brand = LocalBrandTheme.current
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    val added = stringResource(R.string.favorites_added, name)
    val removed = stringResource(R.string.favorites_removed, name)
    val generic = stringResource(R.string.manage_error_generic)
    LaunchedEffect(signedIn) { if (signedIn) FavoriteInstructors.load(repo, force = true) }

    val toggle: () -> Unit = {
        scope.launch {
            val (adding, error) = FavoriteInstructors.toggle(repo, staffId)
            if (error != null) toasts.show(error.ifBlank { generic }, tone = Toast.Tone.Critical) else toasts.show(if (adding) added else removed)
        }
    }
    val onClick: () -> Unit = {
        if (signedIn) toggle() else container.session.requestSignIn(SignInIntent.Browse) {
            scope.launch {
                FavoriteInstructors.load(repo, force = true)
                toggle()
            }
        }
    }
    val description = stringResource(if (on) R.string.favorites_remove else R.string.favorites_add)
    if (onProfile) {
        ProfileHeart(on, description, onClick)
        return
    }
    IconButton(onClick = onClick) {
        Icon(
            if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = description,
            tint = if (on) brand.accent else brand.surfacePrimaryTextSubdued,
        )
    }
}

/**
 * A profile header's heart, beside its mark: a soft round in the accent's tint, the heart in the
 * accent's text colour — outlined at rest, filled once favourited, popping as it fills. The web's
 * `FavoriteToggle appearance="tinted"`, iOS's `.profile` style; the business home's and the staff
 * sheet's alike.
 */
@Composable
private fun ProfileHeart(on: Boolean, description: String, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    // Favouriting pops the heart: it squashes, springs past full size and settles (instant
    // with animations off, as the animator scale sets every Compose animation's length).
    val pop = remember { Animatable(1f) }
    var wasOn by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !wasOn) {
            pop.snapTo(0.7f)
            pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
        }
        wasOn = on
    }
    // A 12% tint all but vanishes on a near-black page; a touch more, as the tag beside it.
    val tint = if (brand.colorScheme == BrandColorScheme.Dark) 0.18f else 0.12f
    // The 30dp round is what shows; the press is a full 48dp around it (round 2's rule 15), never
    // left to hit testing's widening, which gives way to whatever sits beside it.
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(brand.accent.copy(alpha = tint)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = description,
                tint = brand.accentText,
                modifier = Modifier.size(17.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            )
        }
    }
}

/**
 * The businesses the viewer follows — Sessions Go's favourites row and the
 * heart on a business page — read once and kept in step as hearts are tapped.
 * [ids] changes on every toggle, so the favourites row can re-read itself.
 */
object FavoriteBusinesses {
    private val _ids = MutableStateFlow<Set<Id>?>(null)
    val ids = _ids.asStateFlow()

    suspend fun load(repo: BookingManagementRepository, force: Boolean = false) {
        if (_ids.value != null && !force) return
        runCatching { repo.favoriteBusinesses() }.onSuccess { _ids.value = it }
    }

    /** Flips the heart; returns whether it was added and the refusal, or null. */
    suspend fun toggle(repo: BookingManagementRepository, business: Id): Pair<Boolean, String?> {
        val adding = business !in _ids.value.orEmpty()
        _ids.value = if (adding) _ids.value.orEmpty() + business else _ids.value.orEmpty() - business
        val error = runCatching { repo.setFavoriteBusiness(business, adding) }.getOrElse { it.message.orEmpty() }
        if (error != null) _ids.value = if (adding) _ids.value.orEmpty() - business else _ids.value.orEmpty() + business
        return adding to error
    }
}

/** The same heart for a business — Go's, where a buyer follows many. */
@Composable
fun FavoriteBusinessButton(
    businessId: Id,
    name: String,
    /**
     * Beside a profile header's mark, after its demo or test mode tag: a soft round in the tag's
     * accent tint, the heart in the accent's text colour — outlined at rest, filled once
     * favourited. The web's `.ProfileMarkActions .FavoriteHeart`, iOS's `.profile` style.
     */
    onProfile: Boolean = false,
) {
    val container = Deps.current
    val repo = container.bookingManagement
    val phase by container.session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    val ids by FavoriteBusinesses.ids.collectAsState()
    val on = businessId in ids.orEmpty()
    val brand = LocalBrandTheme.current
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    val added = stringResource(R.string.favorites_added, name)
    val removed = stringResource(R.string.favorites_removed, name)
    val generic = stringResource(R.string.manage_error_generic)
    LaunchedEffect(signedIn) { if (signedIn) FavoriteBusinesses.load(repo, force = true) }

    val toggle: () -> Unit = {
        scope.launch {
            val (adding, error) = FavoriteBusinesses.toggle(repo, businessId)
            if (error != null) toasts.show(error.ifBlank { generic }, tone = Toast.Tone.Critical) else toasts.show(if (adding) added else removed)
        }
    }
    val onClick: () -> Unit = {
        if (signedIn) toggle() else container.session.requestSignIn(SignInIntent.Browse) {
            scope.launch {
                FavoriteBusinesses.load(repo, force = true)
                // Already a favourite (from another device): leave it on.
                if (businessId !in FavoriteBusinesses.ids.value.orEmpty()) toggle()
            }
        }
    }
    val icon = if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
    val description = stringResource(if (on) R.string.favorites_remove else R.string.favorites_add)
    if (onProfile) {
        ProfileHeart(on, description, onClick)
        return
    }
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = description, tint = if (on) brand.accent else brand.surfacePrimaryTextSubdued)
    }
}
