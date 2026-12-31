package website.sessions.buyer.ui.alerts

import androidx.compose.foundation.ExperimentalFoundationApi
import website.sessions.buyer.ui.account.holdOpensMenu
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.HorizontalDivider
import website.sessions.core.util.loadCachedThenFresh
import website.sessions.buyer.ui.LocalBusiness
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import website.sessions.core.util.localizedFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.core.design.Avatar
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.EmptyState
import website.sessions.core.design.ErrorState
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.Toast
import website.sessions.core.design.UserFacingException
import website.sessions.core.design.initials
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.vocabulary.vocabularyText
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.data.AlertContext
import website.sessions.buyer.data.AlertKinds
import website.sessions.buyer.data.AlertViewer
import website.sessions.buyer.data.AlertWords
import website.sessions.buyer.data.AvailabilityAlert
import website.sessions.buyer.data.BookingManagementRepository
import website.sessions.buyer.data.MyAlert
import website.sessions.buyer.data.describeAlert
import website.sessions.buyer.data.weekdayHabit
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.booking.AvailabilityAlertSheet
import website.sessions.buyer.ui.leagues.LeagueRoutes
import website.sessions.buyer.ui.rememberViewModel
import java.time.LocalTime
import java.util.Locale

/** Navigation for the alerts list. */
object AlertRoutes {
    const val MY_ALERTS = "my_alerts"
}

/**
 * The viewer's availability alerts at this business, with Update, Pause or
 * Resume, and Delete — the web's `AccountAlertsPage`. The account-wide list
 * has no business filter, so the white label keeps its own business's; Go (no business) lists every one.
 */
class MyAlertsViewModel(
    private val repository: BookingManagementRepository,
    private val handle: String?,
    private val businessId: Id?,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadStatus<List<MyAlert>>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<List<MyAlert>>> = _state.asStateFlow()

    /** Loads, keeping the list on screen during a refetch. */
    fun load() {
        // The alerts kept from the last visit draw at once and refresh in place.
        _state.loadCachedThenFresh(viewModelScope) { repository.myAlerts(handle, businessId) }
    }

    private fun rows() = _state.value.valueOrNull.orEmpty()

    private fun replace(id: Id, transform: (MyAlert) -> MyAlert) {
        _state.value = LoadStatus.Loaded(rows().map { if (it.id == id) transform(it) else it })
    }

    /** An alert the sheet saved, in its row. */
    fun saved(alert: AvailabilityAlert) = replace(alert.id) { it.copy(alert = alert) }

    /**
     * Pauses or resumes at once, and puts it back if the server refuses.
     * Returns null on success, else the reason (blank for the generic one).
     */
    suspend fun setPaused(alert: MyAlert, paused: Boolean): String? {
        val before = alert.alert.status
        replace(alert.id) { it.copy(alert = it.alert.copy(status = if (paused) "paused" else "active")) }
        val error = try {
            repository.setAlertPaused(alert.id, paused)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            ""
        }
        if (error != null) replace(alert.id) { it.copy(alert = it.alert.copy(status = before)) }
        return error
    }

    /** Removes the row (the list animates it out) and deletes it; puts it back if refused. */
    suspend fun delete(alert: MyAlert, failed: String): String? {
        val rows = rows()
        val index = rows.indexOfFirst { it.id == alert.id }.takeIf { it >= 0 } ?: return null
        _state.value = LoadStatus.Loaded(rows.filter { it.id != alert.id })
        val error = try {
            repository.deleteAlert(alert.id)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            ""
        }
        if (error != null) {
            val current = rows()
            if (current.none { it.id == alert.id }) {
                _state.value = LoadStatus.Loaded(current.toMutableList().apply { add(index.coerceAtMost(size), alert) })
            }
            return error.ifBlank { failed }
        }
        return null
    }
}

/**
 * "Notifications", pushed from the account area's Notifications row: whether
 * this install gets push notifications, then the buyer's availability alerts.
 */
@Composable
fun MyAlertsScreen(navController: NavController) {
    val container = Deps.current
    val handle = LocalBusiness.current.handle
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { MyAlertsViewModel(container.bookingManagement, handle, chrome?.id) }
    val status by vm.state.collectAsState()
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    val confirm = rememberConfirmationState()
    val words = rememberAlertWords()
    val generic = stringResource(R.string.manage_error_generic)
    val deleteHeading = stringResource(R.string.my_alerts_delete_heading)
    val deleteBody = stringResource(R.string.my_alerts_delete_body)
    val deleteConfirm = stringResource(R.string.my_alerts_delete_confirm)
    val deleted = stringResource(R.string.my_alerts_deleted_toast)
    val deleteFailed = stringResource(R.string.alerts_delete_failed)
    val pausedToast = stringResource(R.string.my_alerts_paused_toast)
    val resumedToast = stringResource(R.string.my_alerts_resumed_toast)
    var updating by remember { mutableStateOf<MyAlert?>(null) }

    LaunchedEffect(Unit) { vm.load() }

    ScreenScaffold(title = stringResource(R.string.acct_notifications_heading), onBack = { navController.popBackStack() }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val current = status) {
                // Push doesn't wait on the alerts: it shows (and works) while
                // they load and when they fail.
                is LoadStatus.Idle, is LoadStatus.Loading -> Column(Modifier.fillMaxSize()) {
                    PushNotificationsSection(Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.lg))
                    MyAlertsSkeleton()
                }
                is LoadStatus.Failed -> Column(Modifier.fillMaxSize()) {
                    PushNotificationsSection(Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.lg))
                    ErrorState(onRetry = { vm.load() }, modifier = Modifier.weight(1f).fillMaxWidth())
                }
                is LoadStatus.Loaded -> Column(Modifier.fillMaxSize()) {
                    // Push first, then the alerts it delivers; both headings stay
                    // above the list and the empty state alike.
                    PushNotificationsSection(Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.lg))
                    Column(
                        Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(
                            stringResource(R.string.my_alerts_heading),
                            style = SessionsType.sectionTitle,
                            color = LocalBrandTheme.current.surfacePrimaryText,
                        )
                        Text(
                            stringResource(R.string.my_alerts_description),
                            style = SessionsType.caption,
                            color = LocalBrandTheme.current.surfacePrimaryTextSubdued,
                        )
                    }
                    AnimatedContent(targetState = current.value.isEmpty(), label = "alerts-empty", modifier = Modifier.weight(1f)) { empty ->
                    if (empty) {
                    EmptyState(
                        title = stringResource(R.string.my_alerts_empty_heading),
                        message = stringResource(R.string.my_alerts_empty_body),
                        icon = Icons.Filled.Notifications,
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        items(current.value, key = { it.id.raw }) { alert ->
                            MyAlertRow(
                                alert = alert,
                                words = words,
                                onViewActivity = if (alert.isLeague && alert.alert.activityId != null) {
                                    { navController.navigate(LeagueRoutes.league(alert.alert.activityId)) }
                                } else null,
                                onUpdate = { updating = alert },
                                onPause = { paused ->
                                    scope.launch {
                                        val error = vm.setPaused(alert, paused)
                                        if (error != null) toasts.show(error.ifBlank { generic }, tone = Toast.Tone.Critical)
                                        else toasts.show(if (paused) pausedToast else resumedToast)
                                    }
                                },
                                onDelete = { title ->
                                    confirm.request(
                                        ConfirmationRequest(
                                            title = deleteHeading,
                                            // Names the alert first, so it's clear which one goes.
                                            message = "$title\n$deleteBody",
                                            confirmLabel = deleteConfirm,
                                            successMessage = deleted,
                                            failureMessage = deleteFailed,
                                            illustration = ConfirmIllustrationKind.Delete,
                                        ) { vm.delete(alert, deleteFailed)?.let { throw UserFacingException(it) } },
                                    )
                                },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
                    }
                }
            }
        }
    }

    updating?.let { alert -> UpdateAlertSheet(alert, vm, confirm, onClose = { updating = null }) }
    ConfirmationHost(confirm)
}

/** The alert sheet in edit mode: sign-ups mode for a sign-ups alert, the whole form otherwise. */
@Composable
private fun UpdateAlertSheet(alert: MyAlert, vm: MyAlertsViewModel, confirm: website.sessions.core.design.ConfirmationState, onClose: () -> Unit) {
    val container = Deps.current
    val repo = container.bookingManagement
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    var viewer by remember { mutableStateOf<AlertViewer?>(null) }
    var staff by remember { mutableStateOf<List<website.sessions.buyer.data.AlertStaff>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    // The activity and who leads it; a staff-wide alert is read from the business alone.
    suspend fun load() {
        failed = false
        val activity = alert.alert.activityId
        val loaded = runCatching { repo.alertEditor(activity, if (activity == null) alert.businessId else null) }.getOrNull()
        viewer = loaded?.first
        staff = loaded?.second.orEmpty()
        failed = loaded == null
    }
    LaunchedEffect(alert.id) { load() }
    AvailabilityAlertSheet(
        repo = repo,
        context = AlertContext(
            eligible = true,
            activityId = alert.alert.activityId,
            activityName = alert.alert.activityName.orEmpty(),
            businessName = alert.businessName.orEmpty(),
            staff = emptyList(),
            seedStaff = null,
        ),
        viewer = viewer,
        existing = alert.alert,
        confirm = confirm,
        onSaved = { message, saved ->
            message?.let { toasts.show(it) }
            if (saved != null) vm.saved(saved) else vm.load()
            onClose()
        },
        onDismiss = onClose,
        signUps = alert.alert.kind == AlertKinds.SIGN_UPS,
        viewerFailed = failed,
        onRetryViewer = { scope.launch { load() } },
        staff = staff,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MyAlertRow(
    alert: MyAlert,
    words: AlertWords,
    onViewActivity: (() -> Unit)?,
    onUpdate: () -> Unit,
    onPause: (Boolean) -> Unit,
    onDelete: (title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val a = alert.alert
    var menuOpen by remember { mutableStateOf(false) }
    val staff = a.staff
    val title = when {
        a.activityName != null -> a.activityName
        staff != null -> stringResource(R.string.my_alerts_staff_wide_title, vocabularyText().sessionsName, staff.name)
        else -> stringResource(R.string.my_alerts_removed_activity)
    }
    // A league row opens its league, as View activity does. A press and hold opens the ⋮'s own
    // menu, Delete last and still asking first.
    val tappable = if (onViewActivity != null) {
        Modifier.combinedClickable(onClick = onViewActivity, onLongClick = { menuOpen = true })
    } else {
        Modifier.holdOpensMenu { menuOpen = true }
    }
    SessionsCard(modifier = modifier.fillMaxWidth().clip(brand.radii.cardShape).then(tappable), padding = Spacing.md) {
        Row(verticalAlignment = Alignment.Top) {
            if (staff != null) {
                Avatar(imageUrl = staff.imageUrl, initials = initials(staff.name), diameter = 44.dp)
            } else {
                Box(
                    Modifier.size(44.dp).clip(brand.radii.cardShape).background(brand.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (alert.isPaused) Icons.Outlined.NotificationsOff else Icons.Filled.Notifications,
                        contentDescription = null,
                        tint = brand.accentText,
                    )
                }
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(title, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f, fill = false))
                    when {
                        alert.isPaused -> StatusBadge(stringResource(R.string.my_alerts_status_paused), StatusTone.Neutral)
                        alert.isSent -> StatusBadge(stringResource(R.string.my_alerts_status_sent), StatusTone.Neutral)
                    }
                }
                Text(describeAlert(a, words), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                channelNames(a.channels).takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.my_alerts_options), tint = brand.surfacePrimaryTextSubdued)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = brand.surfacePrimaryBackground) {
                    onViewActivity?.let { view ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.my_alerts_view_activity), color = brand.surfacePrimaryText) },
                            // Another page in the app: the up-right arrow, not the leave-the-app mark.
                            leadingIcon = { Icon(Icons.Filled.NorthEast, contentDescription = null, tint = brand.surfacePrimaryText) },
                            onClick = { menuOpen = false; view() },
                        )
                    }
                    if (alert.canUpdate) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.my_alerts_update), color = brand.surfacePrimaryText) },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = brand.surfacePrimaryText) },
                            onClick = { menuOpen = false; onUpdate() },
                        )
                    }
                    if (!alert.isSent) {
                        DropdownMenuItem(
                            text = { Text(stringResource(if (alert.isPaused) R.string.my_alerts_resume else R.string.my_alerts_pause), color = brand.surfacePrimaryText) },
                            leadingIcon = {
                                Icon(if (alert.isPaused) Icons.Filled.Notifications else Icons.Outlined.NotificationsOff, contentDescription = null, tint = brand.surfacePrimaryText)
                            },
                            onClick = { menuOpen = false; onPause(!alert.isPaused) },
                        )
                    }
                    if (onViewActivity != null || alert.canUpdate || !alert.isSent) HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.my_alerts_delete), color = brand.critical) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = brand.critical) },
                        onClick = { menuOpen = false; onDelete(title) },
                    )
                }
            }
        }
    }
}

/** "Email, App and Text". */
@Composable
private fun channelNames(channels: List<String>): String {
    val names = channels.mapNotNull {
        when (it) {
            "email" -> stringResource(R.string.my_alerts_channel_email)
            "push" -> stringResource(R.string.my_alerts_channel_push)
            "sms" -> stringResource(R.string.my_alerts_channel_text)
            else -> null
        }
    }
    return joinList(names, stringResource(R.string.alerts_list_and))
}

/** "A", "A and B", "A, B and C" — with the app's own "%1$s and %2$s". */
private fun joinList(items: List<String>, andTemplate: String): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> andTemplate.format(items.dropLast(1).joinToString(", "), items.last())
}

/** The words [describeAlert] reads, in the viewer's language. */
@Composable
private fun rememberAlertWords(): AlertWords {
    val locale: Locale = LocalConfiguration.current.locales[0]
    val signUps = stringResource(R.string.my_alerts_describe_sign_ups)
    val sessions = stringResource(R.string.my_alerts_describe_sessions)
    val sessionsOn = stringResource(R.string.my_alerts_describe_sessions_on)
    val morning = stringResource(R.string.alerts_time_morning)
    val afternoon = stringResource(R.string.alerts_time_afternoon)
    val evening = stringResource(R.string.alerts_time_evening)
    val between = stringResource(R.string.my_alerts_describe_time_between)
    val after = stringResource(R.string.my_alerts_describe_time_after)
    val before = stringResource(R.string.my_alerts_describe_time_before)
    val withStaff = stringResource(R.string.my_alerts_describe_with_staff)
    val and = stringResource(R.string.alerts_list_and)
    return remember(locale, signUps, sessions, and) {
        val clock = localizedFormatter("jmm", locale)
        AlertWords(
            signUps = signUps,
            sessions = sessions,
            sessionsOn = { sessionsOn.format(it) },
            morning = morning,
            afternoon = afternoon,
            evening = evening,
            between = { from, until -> between.format(from, until) },
            after = { after.format(it) },
            before = { before.format(it) },
            withStaff = { withStaff.format(it) },
            weekday = { weekdayHabit(it, locale) },
            list = { joinList(it, and) },
            clock = { minutes -> LocalTime.of((minutes / 60) % 24, minutes % 60).format(clock) },
        )
    }
}

/** Mirrors [MyAlertRow]'s box: the leading tile, the title, what it waits for, the channels. */
@Composable
private fun MyAlertsSkeleton() {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxSize().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SkeletonText(characters = 48, style = SessionsType.rowSubtitle)
        repeat(3) {
            SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.md) {
                Row {
                    SkeletonView(Modifier.size(44.dp), shape = brand.radii.cardShape)
                    Spacer(Modifier.width(Spacing.md))
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SkeletonText(characters = 20, style = SessionsType.rowTitleStrong)
                        SkeletonText(characters = 30, style = SessionsType.rowSubtitle)
                        SkeletonText(characters = 14, style = SessionsType.caption)
                    }
                }
            }
        }
    }
}
