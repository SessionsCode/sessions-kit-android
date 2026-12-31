package website.sessions.buyer.ui.account

import androidx.compose.material3.HorizontalDivider
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.design.initials
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonRemove
import website.sessions.core.design.Avatar
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.brandSheetShape
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.AccountRepository
import website.sessions.buyer.data.ChildDraft
import website.sessions.buyer.data.FamilyInviteDto
import website.sessions.buyer.data.FamilyInvitePreviewDto
import website.sessions.buyer.data.FamilyMemberInfo
import website.sessions.buyer.data.FamilySummary
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The family section's state and mutations — `FamilyModel` on iOS. */
class FamilyViewModel(private val repo: AccountRepository, private val appContext: Context) : ViewModel() {
    private val _state = MutableStateFlow<LoadStatus<FamilySummary>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<FamilySummary>> = _state.asStateFlow()
    private val _notice = MutableStateFlow<AccountNotice?>(null)
    val notice: StateFlow<AccountNotice?> = _notice.asStateFlow()

    private fun s(id: Int, vararg args: Any) = appContext.getString(id, *args)
    private fun failure(e: Throwable) = e.accountMessage(s(R.string.acct_common_generic_error))

    fun clearNotice() { _notice.value = null }
    val summary get() = (_state.value as? LoadStatus.Loaded)?.value

    fun load() {
        // Never kept on disk: a family holds children's health notes and
        // emergency contacts, so it always loads afresh.
        if (_state.value !is LoadStatus.Loaded) _state.value = LoadStatus.Loading
        viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        suspendRunCatching { repo.families() }
            .onSuccess { _state.value = LoadStatus.Loaded(it) }
            .onFailure { if (_state.value !is LoadStatus.Loaded) _state.value = LoadStatus.Failed(it.message ?: "") }
    }

    /** The family to add to, creating the viewer's first one when they have none. */
    private suspend fun familyId(): Id {
        summary?.familyId?.let { return it }
        return repo.createFamily().also { reload() }
    }

    private fun report(success: String, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                _notice.value = AccountNotice(success)
                reload()
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _notice.value = AccountNotice(failure(e), critical = true)
            }
        }
    }

    /** Behind the shared confirmation, which reports the outcome; throws on failure. */
    suspend fun remove(member: FamilyMemberInfo) {
        userFacing { repo.removeMember(member.id) }
        reload()
    }

    suspend fun revoke(invite: FamilyInviteDto) {
        userFacing { repo.revokeInvite(invite.id) }
        reload()
    }
    fun resendConsent(member: FamilyMemberInfo) = report(s(R.string.acct_family_consent_sent)) { repo.resendConsent(member.id) }

    /** Runs a sheet's mutation; returns the error to show in it, or null when done. */
    private suspend fun sheet(success: String?, action: suspend () -> Unit): String? = try {
        action()
        success?.let { _notice.value = AccountNotice(it) }
        reload()
        null
    } catch (e: Exception) {
        e.rethrowIfCancellation()
        failure(e)
    }

    suspend fun addChild(draft: ChildDraft): String? {
        if (draft.name.isBlank()) return s(R.string.acct_profile_name_required)
        if (!draft.acknowledged) return s(R.string.acct_family_sheet_consent_required)
        return sheet(null) { repo.addChild(familyId(), draft) }
    }

    suspend fun updateChild(member: FamilyMemberInfo, draft: ChildDraft): String? {
        if (draft.name.isBlank()) return s(R.string.acct_profile_name_required)
        return sheet(null) { repo.updateChild(member.id, draft) }
    }

    suspend fun giveConsent(member: FamilyMemberInfo) = sheet(s(R.string.acct_family_consent_sent)) { repo.giveConsent(member.id) }

    suspend fun graduate(member: FamilyMemberInfo, email: String): String? {
        if (email.isBlank()) return s(R.string.acct_email_sheet_required)
        return sheet(null) { repo.graduate(member.id, email) }
    }

    suspend fun invite(email: String): String? {
        if (email.isBlank()) return s(R.string.acct_email_sheet_required)
        return sheet(s(R.string.acct_family_invite_sent, email.trim())) { repo.inviteGuardian(familyId(), email) }
    }
}

private sealed interface FamilySheet {
    data object Add : FamilySheet
    data class Update(val member: FamilyMemberInfo) : FamilySheet
    data class Consent(val member: FamilyMemberInfo) : FamilySheet
    data class Graduate(val member: FamilyMemberInfo) : FamilySheet
    data object Invite : FamilySheet
}

/** Children, the other adults and pending invites; hidden when the viewer has no family and can't start one. */
@Composable
fun FamilySection() {
    val container = Deps.current
    val context = LocalContext.current
    val vm = rememberViewModel { FamilyViewModel(container.account, context.applicationContext) }
    val status by vm.state.collectAsState()
    val notice by vm.notice.collectAsState()
    var sheet by remember { mutableStateOf<FamilySheet?>(null) }
    val confirm = rememberConfirmationState()
    LaunchedEffect(Unit) { vm.load() }

    val removeBody = stringResource(R.string.acct_family_remove_body)
    val removeAction = stringResource(R.string.acct_family_remove_confirm)
    val revokeBody = stringResource(R.string.acct_family_revoke_body)
    val revokeAction = stringResource(R.string.acct_family_revoke_confirm)

    // Nothing at all while it loads or when family accounts are off — not an
    // empty box, which still takes a gap in the settings column.
    val shown = when (val s = status) {
        is LoadStatus.Failed -> true
        is LoadStatus.Loaded -> s.value.isEnabled
        else -> false
    }
    if (!shown) return

    Box {
        when (val s = status) {
            is LoadStatus.Idle, is LoadStatus.Loading -> Unit
            is LoadStatus.Failed -> AccountSection(stringResource(R.string.acct_family_heading), stringResource(R.string.acct_family_description)) {
                AccountErrorCard(onRetry = { vm.load() })
            }
            is LoadStatus.Loaded -> if (s.value.isEnabled) {
                val summary = s.value
                AccountSection(stringResource(R.string.acct_family_heading), stringResource(R.string.acct_family_description)) {
                    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        if (summary.isEmpty) {
                            AccountEmptyCard(Icons.Default.Groups, stringResource(R.string.acct_family_empty), stringResource(R.string.acct_family_empty_subheading))
                        } else {
                            val rows: List<Any> = summary.children + summary.adults + summary.invites
                            AccountCardList(rows, key = { (it as? FamilyMemberInfo)?.id?.raw ?: (it as FamilyInviteDto).id.raw }) { row ->
                                when (row) {
                                    is FamilyMemberInfo -> MemberRow(
                                        row,
                                        onSheet = { sheet = it },
                                        onResend = { vm.resendConsent(row) },
                                        onRemove = { heading ->
                                            confirm.request(
                                                ConfirmationRequest(
                                                    title = heading,
                                                    message = removeBody,
                                                    confirmLabel = removeAction,
                                                    successMessage = context.getString(R.string.acct_family_removed, row.name),
                                                    failureMessage = context.getString(R.string.acct_family_remove_failed, row.name),
                                                    illustration = ConfirmIllustrationKind.Remove,
                                                ) { vm.remove(row) },
                                            )
                                        },
                                    )
                                    is FamilyInviteDto -> InviteRow(row) { heading ->
                                        confirm.request(
                                            ConfirmationRequest(
                                                title = heading,
                                                message = revokeBody,
                                                confirmLabel = revokeAction,
                                                successMessage = context.getString(R.string.acct_family_revoked, row.email),
                                                failureMessage = context.getString(R.string.acct_family_revoke_failed, row.email),
                                                illustration = ConfirmIllustrationKind.Lock,
                                            ) { vm.revoke(row) },
                                        )
                                    }
                                }
                            }
                        }
                        if (summary.canGrow) {
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                SessionsButton(stringResource(R.string.acct_family_add_child), onClick = { sheet = FamilySheet.Add }, variant = ButtonVariant.Secondary, modifier = Modifier.weight(1f))
                                SessionsButton(stringResource(R.string.acct_family_invite), onClick = { sheet = FamilySheet.Invite }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        AccountToast(notice, onShown = vm::clearNotice, modifier = Modifier.align(Alignment.TopCenter))
    }

    when (val shown = sheet) {
        null -> Unit
        FamilySheet.Add -> ChildSheet(vm, null) { sheet = null }
        is FamilySheet.Update -> ChildSheet(vm, shown.member) { sheet = null }
        is FamilySheet.Consent -> GiveConsentSheet(vm, shown.member) { sheet = null }
        is FamilySheet.Graduate -> EmailSheet(
            stringResource(R.string.acct_family_graduate_heading),
            stringResource(R.string.acct_family_graduate_description),
            stringResource(R.string.acct_family_graduate_action),
            submit = { vm.graduate(shown.member, it) },
        ) { sheet = null }
        FamilySheet.Invite -> EmailSheet(
            stringResource(R.string.acct_family_invite_heading),
            stringResource(R.string.acct_family_invite_description),
            stringResource(R.string.acct_family_invite_action),
            submit = { vm.invite(it) },
        ) { sheet = null }
    }
    ConfirmationHost(confirm)
}

@Composable
private fun MemberRow(
    member: FamilyMemberInfo,
    onSheet: (FamilySheet) -> Unit,
    onResend: () -> Unit,
    onRemove: (String) -> Unit,
) {
    val brand = LocalBrandTheme.current
    var menu by remember { mutableStateOf(false) }
    val subtitle = when (member.role) {
        "child" -> member.age?.let {
            "${stringResource(R.string.acct_family_role_child)} · ${stringResource(R.string.acct_family_age_years, it.toString())}"
        } ?: stringResource(R.string.acct_family_role_child)
        "manager" -> stringResource(R.string.acct_family_role_manager)
        else -> stringResource(R.string.acct_family_role_guardian)
    }
    val removeHeading = stringResource(R.string.acct_family_remove_heading, member.name)
    // A press and hold opens the ⋮'s own menu, Remove still last and still asking first.
    Row(Modifier.fillMaxWidth().holdOpensMenu { menu = true }.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Avatar(imageUrl = member.avatarUrl, initials = initials(member.name), diameter = 36.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(member.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            Text(subtitle, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            if (member.consentPending || member.consentMissing || member.hasAllergies) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (member.consentPending) StatusBadge(stringResource(R.string.acct_family_consent_pending), StatusTone.Warning)
                    if (member.consentMissing) StatusBadge(stringResource(R.string.acct_family_consent_missing), StatusTone.Warning)
                    if (member.hasAllergies) StatusBadge(stringResource(R.string.acct_family_allergies), StatusTone.Critical)
                }
            }
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.acct_common_actions_for, member.name), tint = brand.surfacePrimaryTextSubdued)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (member.isChild) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.acct_common_update)) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = { menu = false; onSheet(FamilySheet.Update(member)) },
                    )
                }
                if (member.consentPending) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.acct_family_resend_consent)) }, onClick = { menu = false; onResend() })
                }
                if (member.consentMissing) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.acct_family_give_consent)) }, onClick = { menu = false; onSheet(FamilySheet.Consent(member)) })
                }
                if (member.canGraduate) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.acct_family_graduate)) }, onClick = { menu = false; onSheet(FamilySheet.Graduate(member)) })
                }
                if (member.isChild || member.consentPending || member.consentMissing || member.canGraduate) HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.acct_common_remove), color = brand.critical) },
                    onClick = { menu = false; onRemove(removeHeading) },
                )
            }
        }
    }
}

@Composable
private fun InviteRow(invite: FamilyInviteDto, onRevoke: (String) -> Unit) {
    val brand = LocalBrandTheme.current
    var menu by remember { mutableStateOf(false) }
    val role = stringResource(if (invite.role == "manager") R.string.acct_family_role_manager else R.string.acct_family_role_guardian)
    val heading = stringResource(R.string.acct_family_revoke_heading, invite.email)
    Row(Modifier.fillMaxWidth().holdOpensMenu { menu = true }.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Avatar(imageUrl = null, initials = invite.email.take(2), diameter = 36.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(invite.email, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            Text("$role · ${stringResource(R.string.acct_family_invite_pending)}", style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.acct_common_actions_for, invite.email), tint = brand.surfacePrimaryTextSubdued)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.acct_family_revoke_invite), color = brand.critical) },
                    onClick = { menu = false; onRevoke(heading) },
                )
            }
        }
    }
}

// region Sheets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FamilySheetFrame(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            content()
        }
    }
}

@Composable
private fun SheetSubheading(title: String, description: String?) {
    val brand = LocalBrandTheme.current
    Spacer(Modifier.height(Spacing.xs))
    Text(title, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
    description?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChildSheet(vm: FamilyViewModel, member: FamilyMemberInfo?, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(member?.let(ChildDraft::from) ?: ChildDraft()) }
    var error by remember { mutableStateOf<String?>(null) }
    var ackError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    var nextKey by remember { mutableLongStateOf(1_000L) }
    val viewerName = vm.summary?.viewerName?.takeIf { it.isNotBlank() }
    val title = member?.let { stringResource(R.string.acct_family_sheet_edit_heading, it.name) } ?: stringResource(R.string.acct_family_sheet_add_heading)

    FamilySheetFrame(title, onDismiss) {
        error?.let {
            Text(
                it, style = SessionsType.rowSubtitle, color = brand.critical,
                modifier = Modifier.fillMaxWidth().background(brand.critical.copy(alpha = 0.12f), brand.radii.cardShape).padding(Spacing.md),
            )
        }
        OutlinedTextField(draft.name, { draft = draft.copy(name = it) }, label = { Text(stringResource(R.string.acct_profile_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.md) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.acct_family_sheet_date_of_birth), style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                TextButton(onClick = { pickingDate = true }) {
                    Text(
                        draft.dateOfBirth?.let { runCatching { AccountDates.mediumDate(LocalDate.parse(it).atStartOfDay().toInstant(ZoneOffset.UTC)) }.getOrNull() }
                            ?: stringResource(R.string.acct_common_not_specified),
                        color = brand.accentText,
                    )
                }
            }
        }
        SheetSubheading(stringResource(R.string.acct_family_sheet_health_heading), stringResource(R.string.acct_family_sheet_health_description))
        listOf(
            R.string.acct_family_sheet_allergies to draft.allergies,
            R.string.acct_family_sheet_conditions to draft.conditions,
            R.string.acct_family_sheet_medications to draft.medications,
            R.string.acct_family_sheet_dietary to draft.dietary,
            R.string.acct_family_sheet_notes to draft.notes,
        ).forEach { (label, value) ->
            OutlinedTextField(
                value, { v ->
                    draft = when (label) {
                        R.string.acct_family_sheet_allergies -> draft.copy(allergies = v)
                        R.string.acct_family_sheet_conditions -> draft.copy(conditions = v)
                        R.string.acct_family_sheet_medications -> draft.copy(medications = v)
                        R.string.acct_family_sheet_dietary -> draft.copy(dietary = v)
                        else -> draft.copy(notes = v)
                    }
                },
                label = { Text(stringResource(label)) }, maxLines = 4, modifier = Modifier.fillMaxWidth(),
            )
        }
        SheetSubheading(stringResource(R.string.acct_family_sheet_consents_heading), stringResource(R.string.acct_family_sheet_consents_description))
        mapOf(
            "photoMedia" to R.string.acct_family_consent_photo_media,
            "pickupAuthorization" to R.string.acct_family_consent_pickup_authorization,
            "medicalTreatment" to R.string.acct_family_consent_medical_treatment,
            "selfSignout" to R.string.acct_family_consent_self_signout,
        ).forEach { (type, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(label), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                Switch(
                    checked = draft.consents[type] == true,
                    onCheckedChange = { draft = draft.copy(consents = draft.consents + (type to it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = brand.accent, checkedThumbColor = brand.accentOn),
                )
            }
        }
        SheetSubheading(stringResource(R.string.acct_family_sheet_emergency_heading), stringResource(R.string.acct_family_sheet_emergency_description))
        if (draft.contacts.isEmpty()) {
            Text(stringResource(R.string.acct_family_sheet_no_contacts), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        }
        draft.contacts.forEach { contact ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    OutlinedTextField(
                        contact.name, { v -> draft = draft.copy(contacts = draft.contacts.map { if (it.key == contact.key) it.copy(name = v) else it }) },
                        label = { Text(stringResource(R.string.acct_family_sheet_contact_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        contact.phone, { v -> draft = draft.copy(contacts = draft.contacts.map { if (it.key == contact.key) it.copy(phone = v) else it }) },
                        label = { Text(stringResource(R.string.acct_family_sheet_contact_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                }
                IconButton(onClick = { draft = draft.copy(contacts = draft.contacts.filterNot { it.key == contact.key }) }) {
                    Icon(Icons.Default.RemoveCircle, contentDescription = stringResource(R.string.acct_common_remove), tint = brand.critical)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            TextButton(onClick = { draft = draft.copy(contacts = draft.contacts + ChildDraft.ContactDraft(nextKey++)) }) {
                Text(stringResource(R.string.acct_family_sheet_add_contact), color = brand.accentText)
            }
            if (viewerName != null && draft.contacts.none { it.name.trim().equals(viewerName, true) }) {
                TextButton(onClick = { draft = draft.copy(contacts = draft.contacts + ChildDraft.ContactDraft(nextKey++, name = viewerName)) }) {
                    Text(stringResource(R.string.acct_family_sheet_add_me), color = brand.accentText)
                }
            }
        }
        if (member == null) {
            SheetSubheading(stringResource(R.string.acct_family_sheet_notice_heading), null)
            ConsentNotice(
                stringResource(R.string.acct_family_sheet_notice_body),
                draft.acknowledged,
                ackError,
            ) { draft = draft.copy(acknowledged = it); if (it) ackError = false }
        }
        SessionsButton(
            stringResource(if (member == null) R.string.acct_family_sheet_add else R.string.acct_common_save),
            loading = saving,
            enabled = !saving,
            onClick = {
                if (member == null && !draft.acknowledged) { ackError = true; return@SessionsButton }
                scope.launch {
                    saving = true
                    error = if (member == null) vm.addChild(draft) else vm.updateChild(member, draft)
                    saving = false
                    if (error == null) onDismiss()
                }
            },
        )
    }

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = draft.dateOfBirth?.let { runCatching { LocalDate.parse(it).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull() },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        draft = draft.copy(dateOfBirth = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    pickingDate = false
                }) { Text(stringResource(R.string.acct_common_done)) }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.acct_common_cancel)) } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun ConsentNotice(body: String, acknowledged: Boolean, showError: Boolean, onChange: (Boolean) -> Unit) {
    val brand = LocalBrandTheme.current
    Text(body, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
    SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.acct_family_sheet_acknowledge), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(Spacing.sm))
            Switch(acknowledged, onChange, colors = SwitchDefaults.colors(checkedTrackColor = brand.accent, checkedThumbColor = brand.accentOn))
        }
    }
    AnimatedVisibility(showError) {
        Text(stringResource(R.string.acct_family_sheet_consent_required), style = SessionsType.caption, color = brand.critical)
    }
}

@Composable
private fun GiveConsentSheet(vm: FamilyViewModel, member: FamilyMemberInfo, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    var acknowledged by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    FamilySheetFrame(stringResource(R.string.acct_family_give_consent_heading, member.name), onDismiss) {
        error?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.critical) }
        SheetSubheading(stringResource(R.string.acct_family_sheet_notice_heading), null)
        ConsentNotice(stringResource(R.string.acct_family_give_consent_body, member.name), acknowledged, showError) {
            acknowledged = it
            if (it) showError = false
        }
        Text(stringResource(R.string.acct_family_give_consent_note), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        SessionsButton(stringResource(R.string.acct_family_give_consent), loading = saving, enabled = !saving, onClick = {
            if (!acknowledged) { showError = true; return@SessionsButton }
            scope.launch {
                saving = true
                error = vm.giveConsent(member)
                saving = false
                if (error == null) onDismiss()
            }
        })
    }
}

@Composable
private fun EmailSheet(title: String, description: String, action: String, submit: suspend (String) -> String?, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    FamilySheetFrame(title, onDismiss) {
        Text(description, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        OutlinedTextField(
            email, { email = it }, label = { Text(stringResource(R.string.acct_email_label)) }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        error?.let { Text(it, style = SessionsType.caption, color = brand.critical) }
        SessionsButton(action, loading = saving, enabled = !saving, onClick = {
            scope.launch {
                saving = true
                error = submit(email)
                saving = false
                if (error == null) onDismiss()
            }
        })
    }
}

// endregion

// region Accepting an invite

object FamilyInviteRoutes {
    const val ACCEPT = "family_invite/{token}"
    fun accept(token: String) = "family_invite/${android.net.Uri.encode(token)}"
}

/** The page a co-guardian lands on from their invite email: who invited them, and the way in. */
@Composable
fun FamilyInviteScreen(token: String, navController: NavController) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<LoadStatus<FamilyInvitePreviewDto?>>(LoadStatus.Loading) }
    var accepting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<AccountNotice?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        status = LoadStatus.Loading
        status = runCatching { container.account.invitePreview(token) }
            .fold({ LoadStatus.Loaded(it) }, { LoadStatus.Failed(it.message ?: "") })
    }
    val done = { navController.popBackStack(); Unit }

    ScreenScaffold(title = stringResource(R.string.acct_family_accept_heading), onBack = done) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg)) {
                when (val s = status) {
                    is LoadStatus.Idle, is LoadStatus.Loading -> SessionsCard(modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.fillMaxWidth()) {
                            SkeletonView(Modifier.size(56.dp), shape = brand.radii.roundShape)
                            SkeletonText(28, SessionsType.rowTitleStrong)
                            SkeletonView(Modifier.fillMaxWidth().height(44.dp), shape = brand.radii.buttonShape)
                        }
                    }
                    is LoadStatus.Failed -> AccountErrorCard(onRetry = { attempt++ })
                    is LoadStatus.Loaded -> {
                        val invite = s.value
                        if (invite == null) {
                            AccountEmptyCard(Icons.Default.Groups, stringResource(R.string.acct_family_accept_invalid_heading), stringResource(R.string.acct_family_accept_invalid_body))
                        } else {
                            val inviter = invite.invitedBy?.name?.full?.takeIf { it.isNotBlank() } ?: stringResource(R.string.acct_family_accept_someone)
                            val family = invite.familyName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.acct_family_accept_their_family)
                            SessionsCard(modifier = Modifier.fillMaxWidth()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.fillMaxWidth()) {
                                    Avatar(
                                        imageUrl = invite.invitedBy?.avatar?.url?.let { if (it.startsWith("/")) container.origin + it else it },
                                        initials = initials(inviter), diameter = 56.dp,
                                    )
                                    Text(stringResource(R.string.acct_family_accept_invited_by, inviter, family), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, textAlign = TextAlign.Center)
                                    error?.let { Text(it, style = SessionsType.caption, color = brand.critical, textAlign = TextAlign.Center) }
                                    Text(stringResource(R.string.acct_family_accept_explainer), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, textAlign = TextAlign.Center)
                                    SessionsButton(stringResource(R.string.acct_family_accept_confirm), loading = accepting, enabled = !accepting, onClick = {
                                        scope.launch {
                                            accepting = true
                                            error = null
                                            runCatching { container.account.acceptInvite(token) }
                                                .onSuccess {
                                                    notice = AccountNotice(context.getString(R.string.acct_family_accept_joined, family))
                                                    delay(1000)
                                                    done()
                                                }
                                                .onFailure { error = it.accountMessage(context.getString(R.string.acct_common_generic_error)) }
                                            accepting = false
                                        }
                                    })
                                    SessionsButton(stringResource(R.string.acct_family_accept_decline), onClick = done, variant = ButtonVariant.Secondary, enabled = !accepting)
                                }
                            }
                        }
                    }
                }
            }
            AccountToast(notice, onShown = { notice = null }, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
}

// endregion
