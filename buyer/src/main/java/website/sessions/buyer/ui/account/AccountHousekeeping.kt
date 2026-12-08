package website.sessions.buyer.ui.account

import website.sessions.core.design.initials
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.LinkOff
import website.sessions.core.design.Avatar
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.ConfirmationState
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Pill
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.suspendRunCatching
import website.sessions.buyer.data.AccountRepository
import website.sessions.buyer.data.OAuthGrantDto
import website.sessions.buyer.data.UserSessionDto
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel

/** Apps the viewer let into their account. Renders nothing when there are none. */
@Composable
fun ConnectedAppsSection(confirm: ConfirmationState) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    // Which apps hold access to the account is never kept on disk.
    var grants by remember { mutableStateOf(emptyList<OAuthGrantDto>()) }
    LaunchedEffect(Unit) { runCatching { container.account.connectedApps() }.onSuccess { grants = it } }
    if (grants.isEmpty()) return
    val disconnect = stringResource(R.string.acct_apps_disconnect)
    val disconnectConfirm = stringResource(R.string.acct_apps_disconnect_confirm)
    val body = stringResource(R.string.acct_apps_disconnect_body)

    AccountSection(stringResource(R.string.acct_apps_heading), stringResource(R.string.acct_apps_description)) {
        Box(Modifier.animateContentSize()) {
            AccountCardList(grants, key = { it.id.raw }) { grant ->
                var menu by remember { mutableStateOf(false) }
                val connected = AccountDates.parse(grant.createdAt)?.let {
                    stringResource(R.string.acct_apps_connected_on, AccountDates.mediumDate(it))
                }
                val heading = stringResource(R.string.acct_apps_disconnect_heading, grant.app.name)
                val disconnected = stringResource(R.string.acct_apps_disconnected, grant.app.name)
                val disconnectFailed = stringResource(R.string.acct_apps_disconnect_failed, grant.app.name)
                Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(imageUrl = grant.app.logoUrl, initials = initials(grant.app.name), diameter = 36.dp)
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(grant.app.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                        grant.app.description?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 2)
                        }
                        connected?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.acct_common_actions_for, grant.app.name), tint = brand.surfacePrimaryTextSubdued)
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            // Connecting again undoes it, so it isn't drawn red.
                            DropdownMenuItem(text = { Text(disconnect) }, onClick = {
                                menu = false
                                confirm.request(
                                    ConfirmationRequest(
                                        title = heading,
                                        message = body,
                                        confirmLabel = disconnectConfirm,
                                        successMessage = disconnected,
                                        failureMessage = disconnectFailed,
                                        illustration = ConfirmIllustrationKind.SignOut,
                                        tone = ConfirmationRequest.Tone.Neutral,
                                    ) {
                                        userFacing { container.account.revokeApp(grant.id) }
                                        grants = grants.filterNot { it.id == grant.id }
                                    },
                                )
                            })
                        }
                    }
                }
            }
        }
    }
}

// region Where you're signed in

class SignInsViewModel(private val repo: AccountRepository, private val appContext: Context) : ViewModel() {
    private val _state = MutableStateFlow<LoadStatus<List<UserSessionDto>>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<List<UserSessionDto>>> = _state.asStateFlow()
    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy.asStateFlow()
    private val _notice = MutableStateFlow<AccountNotice?>(null)
    val notice: StateFlow<AccountNotice?> = _notice.asStateFlow()

    fun clearNotice() { _notice.value = null }

    fun load() {
        // Never kept on disk (where and when this account signed in): the
        // list always loads afresh, keeping what's on screen while it does.
        if (_state.value !is LoadStatus.Loaded) _state.value = LoadStatus.Loading
        viewModelScope.launch {
            suspendRunCatching { repo.signIns() }
                .onSuccess { _state.value = LoadStatus.Loaded(it) }
                .onFailure { if (_state.value !is LoadStatus.Loaded) _state.value = LoadStatus.Failed(it.message ?: "") }
        }
    }

    /** Behind the shared confirmation, which reports the outcome; throws on failure. */
    suspend fun revoke(session: UserSessionDto) {
        _busy.value = session.id.raw
        try {
            userFacing { repo.revokeSession(session.id) }
            (_state.value as? LoadStatus.Loaded)?.let { s -> _state.value = LoadStatus.Loaded(s.value.filterNot { it.id == session.id }) }
        } finally {
            _busy.value = null
        }
    }

    suspend fun signOutOthers() {
        _busy.value = "others"
        try {
            userFacing { repo.revokeOtherSessions() }
            (_state.value as? LoadStatus.Loaded)?.let { s -> _state.value = LoadStatus.Loaded(s.value.filter { it.current }) }
        } finally {
            _busy.value = null
        }
    }
}

/** The viewer's active sign-ins, with a sign-out on each but this device and on all the others. */
@Composable
fun SignInsScreen(navController: NavController) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val vm = rememberViewModel { SignInsViewModel(container.account, context.applicationContext) }
    val status by vm.state.collectAsState()
    val busy by vm.busy.collectAsState()
    val notice by vm.notice.collectAsState()
    val confirm = rememberConfirmationState()
    LaunchedEffect(Unit) { vm.load() }

    val othersHeading = stringResource(R.string.acct_sign_ins_sign_out_others_heading)
    val othersBody = stringResource(R.string.acct_sign_ins_sign_out_others_body)
    val othersAction = stringResource(R.string.acct_sign_ins_sign_out_others)
    val othersConfirm = stringResource(R.string.acct_sign_ins_sign_out_others_confirm)
    val revokeConfirm = stringResource(R.string.acct_sign_ins_revoke_confirm)
    val revokeBody = stringResource(R.string.acct_sign_ins_revoke_body)
    val revokeAction = stringResource(R.string.acct_sign_ins_revoke)
    val unknown = stringResource(R.string.acct_sign_ins_unknown_device)
    val othersDone = stringResource(R.string.acct_sign_ins_sign_out_others_done)
    val othersFailed = stringResource(R.string.acct_sign_ins_sign_out_others_failed)
    val revoked = stringResource(R.string.acct_sign_ins_revoked)
    val revokeFailed = stringResource(R.string.acct_sign_ins_revoke_failed)
    val sessions = (status as? LoadStatus.Loaded)?.value.orEmpty()
    val askOthers = {
        confirm.request(
            ConfirmationRequest(
                title = othersHeading,
                message = othersBody,
                confirmLabel = othersConfirm,
                successMessage = othersDone,
                failureMessage = othersFailed,
                illustration = ConfirmIllustrationKind.SignOut,
                // Signing in again undoes it: the quieter tone.
                tone = ConfirmationRequest.Tone.Neutral,
            ) { vm.signOutOthers() },
        )
    }

    ScreenScaffold(
        title = stringResource(R.string.acct_sign_ins_heading),
        onBack = { navController.popBackStack() },
        actions = {
            if (sessions.any { !it.current }) {
                TextButton(onClick = askOthers, enabled = busy == null) { Text(othersAction, color = brand.accentText) }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg).animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                Text(stringResource(R.string.acct_sign_ins_description), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                when (val s = status) {
                    is LoadStatus.Idle, is LoadStatus.Loading -> AccountSkeletonList(3)
                    is LoadStatus.Failed -> AccountErrorCard(onRetry = { vm.load() })
                    is LoadStatus.Loaded -> if (s.value.isEmpty()) {
                        AccountEmptyCard(Icons.Default.Computer, stringResource(R.string.acct_sign_ins_empty), stringResource(R.string.acct_sign_ins_empty_subheading))
                    } else {
                        AccountCardList(s.value, key = { it.id.raw }) { session ->
                            val device = session.deviceLabel ?: unknown
                            val heading = stringResource(R.string.acct_sign_ins_revoke_heading, device)
                            Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(device, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                                        if (session.current) {
                                            Spacer(Modifier.width(Spacing.sm))
                                            Pill(stringResource(R.string.acct_sign_ins_this_device), brand.accent)
                                        }
                                    }
                                    session.business?.let { business ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Avatar(
                                                imageUrl = business.brand?.icon?.url,
                                                initials = initials(business.name),
                                                // The line beside it names the business.
                                                modifier = Modifier.clearAndSetSemantics {},
                                                diameter = 16.dp,
                                                rounded = true,
                                            )
                                            Spacer(Modifier.width(Spacing.xs))
                                            Text(
                                                stringResource(R.string.acct_sign_ins_on_business_site, business.name),
                                                style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued,
                                            )
                                        }
                                    }
                                    AccountDates.parse(session.lastUsedAt)?.let {
                                        Text(
                                            stringResource(R.string.acct_sign_ins_last_active, AccountDates.relativeDateTime(it)),
                                            style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued,
                                        )
                                    }
                                    session.ipAddress?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                                }
                                if (!session.current) {
                                    if (busy == session.id.raw) {
                                        CircularProgressIndicator(Modifier.size(20.dp), color = brand.accentText, strokeWidth = 2.dp)
                                    } else {
                                        IconButton(onClick = {
                                            confirm.request(
                                                ConfirmationRequest(
                                                    title = heading,
                                                    message = revokeBody,
                                                    confirmLabel = revokeConfirm,
                                                    successMessage = revoked,
                                                    failureMessage = revokeFailed,
                                                    illustration = ConfirmIllustrationKind.SignOut,
                                                    tone = ConfirmationRequest.Tone.Neutral,
                                                ) { vm.revoke(session) },
                                            )
                                        }) {
                                            Icon(Icons.Default.Cancel, contentDescription = revokeAction, tint = brand.surfacePrimaryTextSubdued)
                                        }
                                    }
                                }
                            }
                        }
                        if (s.value.any { !it.current }) {
                            SessionsButton(othersAction, onClick = askOthers, variant = ButtonVariant.Secondary, loading = busy == "others")
                        }
                    }
                }
            }
            AccountToast(notice, onShown = vm::clearNotice, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
    ConfirmationHost(confirm)
}

// endregion
