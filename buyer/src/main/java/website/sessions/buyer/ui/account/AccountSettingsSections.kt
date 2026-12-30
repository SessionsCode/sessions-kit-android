package website.sessions.buyer.ui.account

import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.initials
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import website.sessions.core.design.SessionsMarkTile
import website.sessions.core.design.SessionsLanesMark
import website.sessions.core.design.SessionsAccountCardTone
import website.sessions.core.design.LocalSessionsAccountCardTone
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.core.auth.PasskeyCreator
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Refresh
import website.sessions.core.design.Avatar
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.ConfirmationState
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import website.sessions.core.util.LoadStatus
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.graphql.fromResponseCache
import website.sessions.buyer.data.AccountPasskey
import website.sessions.buyer.data.AccountProfile
import website.sessions.buyer.data.ProfileDraft
import website.sessions.buyer.data.ProfileEdits
import website.sessions.buyer.ui.rememberViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The buyer account settings in the web's order: profile, the unheaded email
 * and language card, passkeys, connected apps, [paymentMethods] (the app's
 * saved cards), family, links, calendar, then one card of Communication (a row
 * to the marketing-email page), Your data and sign-ins, then [dangerZone].
 * Every other section is a heading, a card of rows and one footer below it. Push notifications live on
 * the Notifications page (`MyAlertsScreen`), beside the alerts they deliver.
 * The Android counterpart to `AccountSettingsSections` on iOS.
 */
@Composable
fun AccountSettingsSections(
    onSignIns: () -> Unit,
    onCommunication: () -> Unit,
    paymentMethods: @Composable () -> Unit,
    dangerZone: @Composable () -> Unit,
) {
    val container = Deps.current
    val context = LocalContext.current
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { AccountProfileViewModel(container, context.applicationContext, chrome?.id?.raw) }
    val status by vm.state.collectAsState()
    val notice by vm.notice.collectAsState()
    val confirm = rememberConfirmationState()

    LaunchedEffect(Unit) { vm.load() }
    // A card's "Add" that never reached the passkeys section (the settings
    // failed to load, or they left first) is dropped on the way out, so a
    // later visit doesn't start a passkey nobody asked for.
    DisposableEffect(Unit) { onDispose { PendingPasskey.requested.value = false } }

    Box {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            when (val s = status) {
                is LoadStatus.Idle, is LoadStatus.Loading -> SettingsSkeleton()
                is LoadStatus.Failed -> AccountErrorCard(onRetry = { vm.load() })
                is LoadStatus.Loaded -> {
                    val profile = s.value
                    ProfileHeader(profile, vm)
                    AccountGroupSection(profile, vm)
                    // Sessions Kit, inside a business's own app, can't make or use one.
                    if (Deps.current.build.passkeys) PasskeysSection(profile.passkeys, vm, confirm)
                    ConnectedAppsSection(confirm)
                    paymentMethods()
                    FamilySection()
                    MetadataSection(profile, vm)
                    CalendarSection(profile, vm, confirm)
                    // Communication, your data and sign-ins: one card of
                    // rows, as on iPhone and the web.
                    DataAndSignIns(onCommunication, onSignIns)
                    dangerZone()
                }
            }
        }
        AccountToast(notice, onShown = vm::clearNotice, modifier = Modifier.align(Alignment.TopCenter))
    }
    ConfirmationHost(confirm)
}

@Composable
private fun SettingsSkeleton() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SkeletonView(Modifier.size(88.dp), shape = LocalBrandTheme.current.radii.roundShape)
        Spacer(Modifier.height(Spacing.xs))
        SkeletonText(14, SessionsType.sectionTitle)
        SkeletonText(24, SessionsType.rowSubtitle)
        SkeletonText(12, SessionsType.rowSubtitle)
    }
    AccountSkeletonList(2)
    AccountSkeletonList(3)
}

// region Profile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileHeader(profile: AccountProfile, vm: AccountProfileViewModel) {
    val brand = LocalBrandTheme.current
    val uploading by vm.uploading.collectAsState()
    var editing by remember { mutableStateOf(false) }
    val update = stringResource(R.string.acct_settings_update_profile)
    // Centred, as a profile reads on iOS: the photo (which opens the same
    // editor), the name, then a small accent text button.
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.clearAndSetSemantics {}) {
            Box(
                Modifier
                    .clip(brand.radii.roundShape)
                    // A tap shortcut, kept out of TalkBack: Update profile below
                    // is the one named control.
                    .clickable { editing = true },
                contentAlignment = Alignment.Center,
            ) {
                Avatar(imageUrl = profile.avatarUrl, initials = initials(profile.name.ifBlank { profile.email }), diameter = 88.dp)
                if (uploading) CircularProgressIndicator(Modifier.size(28.dp), color = brand.accentText, strokeWidth = 2.dp)
            }
            // Whose account this is: Sessions, on a ring of the page's colour.
            // In Sessions' own apps its violet mark; inside a business's app
            // the same S in the page's ink, as the sign-in sheet badges it, so
            // Sessions' violet doesn't land on the business's colours. The
            // caption under the name says it for TalkBack.
            val badge = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
                .clip(CircleShape)
                .background(brand.surfaceSecondaryBackground)
                .padding(2.dp)
            if (LocalSessionsAccountCardTone.current == SessionsAccountCardTone.Brand) {
                Box(badge.size(26.dp).clip(CircleShape).background(brand.surfacePrimaryText), contentAlignment = Alignment.Center) {
                    SessionsLanesMark(24.dp, color = brand.surfacePrimaryBackground, animated = false)
                }
            } else {
                SessionsMarkTile(26.dp, badge)
            }
        }
        Spacer(Modifier.height(Spacing.md))
        Text(
            profile.name.ifBlank { profile.email },
            style = SessionsType.sectionTitle,
            color = brand.surfacePrimaryText,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.acct_settings_sessions_account),
            style = SessionsType.captionStrong,
            color = brand.surfacePrimaryTextSubdued,
            textAlign = TextAlign.Center,
        )
        // No email under the name: the Account card's Email row holds it.
        TextButton(onClick = { editing = true }) {
            Text(update, style = SessionsType.rowSubtitle, color = brand.accentText)
        }
    }
    if (editing) ProfileSheet(profile, vm, onDismiss = { editing = false })
}

/** The gender choices; the label of the one picked is what is stored, as on web. */
private val genderKeys = listOf(
    R.string.commerce_profile_gender_woman,
    R.string.commerce_profile_gender_man,
    R.string.commerce_profile_gender_nonBinary,
    R.string.commerce_profile_gender_preferNotToSay,
)

private val pronounKeys = listOf(
    R.string.acct_profile_pronouns_she_her,
    R.string.acct_profile_pronouns_he_him,
    R.string.acct_profile_pronouns_they_them,
    R.string.acct_profile_pronouns_she_they,
    R.string.acct_profile_pronouns_he_they,
    R.string.acct_profile_pronouns_any,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSheet(profile: AccountProfile, vm: AccountProfileViewModel, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    val uploading by vm.uploading.collectAsState()
    val latest by vm.state.collectAsState()
    val current = (latest as? LoadStatus.Loaded)?.value ?: profile
    val known = pronounKeys.map { stringResource(it) }
    var name by remember { mutableStateOf(profile.name) }
    var firstName by remember { mutableStateOf(profile.firstOverride) }
    var lastName by remember { mutableStateOf(profile.lastOverride) }
    var customizingName by remember { mutableStateOf(profile.firstOverride.isNotBlank() || profile.lastOverride.isNotBlank()) }
    val genders = genderKeys.map { stringResource(it) }
    var gender by remember { mutableStateOf(profile.gender) }
    var customGender by remember { mutableStateOf(profile.gender.isNotBlank() && genders.none { it.equals(profile.gender.trim(), true) }) }
    var genderMenu by remember { mutableStateOf(false) }
    var pronouns by remember { mutableStateOf(profile.pronouns) }
    var custom by remember { mutableStateOf(profile.pronouns.isNotBlank() && known.none { it.equals(profile.pronouns.trim(), true) }) }
    var phone by remember { mutableStateOf(profile.phone) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var pronounMenu by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let(vm::uploadPhoto)
    }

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
            Text(stringResource(R.string.acct_profile_heading), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(imageUrl = current.avatarUrl, initials = initials(current.name), diameter = 72.dp)
                Spacer(Modifier.width(Spacing.md))
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    SessionsButton(
                        stringResource(R.string.acct_profile_upload_photo),
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        variant = ButtonVariant.Secondary,
                        loading = uploading,
                        fullWidth = false,
                    )
                    if (current.avatarUrl != null) {
                        TextButton(onClick = vm::removePhoto, enabled = !uploading) {
                            Text(stringResource(R.string.acct_profile_remove_photo), color = brand.critical)
                        }
                    }
                }
            }
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(stringResource(R.string.acct_profile_name)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                // A text link under the field, as on iOS.
                if (!customizingName) {
                    TextButton(onClick = { customizingName = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.commerce_profile_customizeName), color = brand.accentText)
                    }
                }
            }
            // First and last name overrides; blank keeps the ones derived from the full name.
            AnimatedVisibility(customizingName) {
                val (derivedFirst, derivedLast) = ProfileEdits.derivedFirstLast(name)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OutlinedTextField(
                            value = firstName, onValueChange = { firstName = it },
                            label = { Text(stringResource(R.string.commerce_profile_firstName)) },
                            placeholder = { Text(derivedFirst) },
                            singleLine = true, modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = lastName, onValueChange = { lastName = it },
                            label = { Text(stringResource(R.string.commerce_profile_lastName)) },
                            placeholder = { Text(derivedLast) },
                            singleLine = true, modifier = Modifier.weight(1f),
                        )
                    }
                    Text(stringResource(R.string.commerce_profile_nameSplitHelp), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
            }
            Box {
                Row(
                    Modifier.fillMaxWidth().clickable { genderMenu = true }.padding(vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.commerce_profile_gender), style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                    Text(
                        when {
                            customGender -> stringResource(R.string.acct_common_other)
                            gender.isBlank() -> stringResource(R.string.acct_common_not_specified)
                            else -> gender
                        },
                        style = SessionsType.rowSubtitle, color = brand.accentText,
                    )
                }
                val notSpecified = stringResource(R.string.acct_common_not_specified)
                val other = stringResource(R.string.acct_common_other)
                DropdownMenu(expanded = genderMenu, onDismissRequest = { genderMenu = false }) {
                    DropdownMenuItem(text = { Text(notSpecified) }, onClick = { gender = ""; customGender = false; genderMenu = false })
                    genders.forEach { label ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { gender = label; customGender = false; genderMenu = false })
                    }
                    DropdownMenuItem(text = { Text(other) }, onClick = {
                        if (!customGender && genders.any { it == gender }) gender = ""
                        customGender = true
                        genderMenu = false
                    })
                }
            }
            AnimatedVisibility(customGender) {
                OutlinedTextField(
                    value = gender, onValueChange = { gender = it },
                    label = { Text(stringResource(R.string.commerce_profile_gender_custom)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
            Box {
                Row(
                    Modifier.fillMaxWidth().clickable { pronounMenu = true }.padding(vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.acct_profile_pronouns), style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                    Text(
                        when {
                            custom -> stringResource(R.string.acct_common_other)
                            pronouns.isBlank() -> stringResource(R.string.acct_common_not_specified)
                            else -> pronouns
                        },
                        style = SessionsType.rowSubtitle, color = brand.accentText,
                    )
                }
                val notSpecified = stringResource(R.string.acct_common_not_specified)
                val other = stringResource(R.string.acct_common_other)
                DropdownMenu(expanded = pronounMenu, onDismissRequest = { pronounMenu = false }) {
                    DropdownMenuItem(text = { Text(notSpecified) }, onClick = { pronouns = ""; custom = false; pronounMenu = false })
                    known.forEach { label ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { pronouns = label; custom = false; pronounMenu = false })
                    }
                    DropdownMenuItem(text = { Text(other) }, onClick = { custom = true; pronounMenu = false })
                }
            }
            AnimatedVisibility(custom) {
                OutlinedTextField(
                    value = pronouns, onValueChange = { pronouns = it },
                    label = { Text(stringResource(R.string.acct_profile_pronouns_custom)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(stringResource(R.string.acct_profile_visibility_note), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            OutlinedTextField(
                value = phone, onValueChange = { phone = it },
                label = { Text(stringResource(R.string.acct_profile_phone)) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                supportingText = { Text(stringResource(R.string.acct_profile_phone_help)) },
            )
            error?.let { Text(it, style = SessionsType.caption, color = brand.critical) }
            SessionsButton(
                stringResource(R.string.acct_common_save),
                loading = saving,
                enabled = !saving && !uploading,
                onClick = {
                    scope.launch {
                        saving = true
                        error = vm.saveProfile(
                            ProfileDraft(
                                name = name,
                                firstName = if (customizingName) firstName else profile.firstOverride,
                                lastName = if (customizingName) lastName else profile.lastOverride,
                                pronouns = pronouns,
                                gender = gender,
                                phone = phone,
                            ),
                        )
                        saving = false
                        if (error == null) onDismiss()
                    }
                },
            )
        }
    }
}

// endregion

// region Account: email and language

/**
 * The first card on Account, unheaded: Email (the address on the right, opening the change-email
 * sheet) and Language (the current one, a menu on the right), with the email
 * copy as the one footer.
 */
@Composable
private fun AccountGroupSection(profile: AccountProfile, vm: AccountProfileViewModel) {
    val localeError by vm.localeError.collectAsState()
    var changing by remember { mutableStateOf(false) }
    var languages by remember { mutableStateOf(false) }
    // No heading: the page is titled Account, so the card needs none.
    AccountSection(null, stringResource(R.string.acct_email_description)) {
        SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                AccountValueRow(stringResource(R.string.acct_email_label), profile.email) { changing = true }
                AccountRowDivider()
                Box {
                    AccountValueRow(
                        stringResource(R.string.acct_language_label),
                        vm.languageName(profile.locale),
                        chevron = false,
                        valueColor = LocalBrandTheme.current.accentText,
                    ) { languages = true }
                    DropdownMenu(expanded = languages, onDismissRequest = { languages = false }, modifier = Modifier.align(Alignment.TopEnd)) {
                        listOf("en", "fr", "es").forEach { locale ->
                            DropdownMenuItem(text = { Text(vm.languageName(locale)) }, onClick = { languages = false; vm.setLocale(locale) })
                        }
                    }
                }
            }
        }
        localeError?.let { AccountFooter(it, critical = true) }
    }
    if (changing) EmailChangeSheet(profile.email, vm, onDismiss = { changing = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmailChangeSheet(current: String, vm: AccountProfileViewModel, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(current) }
    var code by remember { mutableStateOf("") }
    var awaitingCode by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cooldown by remember { mutableIntStateOf(0) }

    LaunchedEffect(cooldown) { if (cooldown > 0) { delay(1000); cooldown -= 1 } }

    fun send() = scope.launch {
        working = true
        error = vm.requestEmailChange(email)
        working = false
        if (error == null) { code = ""; awaitingCode = true; cooldown = 5 }
    }
    fun confirm() = scope.launch {
        if (code.trim().length != 6 || working) return@launch
        working = true
        error = vm.confirmEmailChange(email, code)
        working = false
        if (error == null) onDismiss()
    }

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(stringResource(R.string.acct_email_sheet_heading), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            if (!awaitingCode) {
                OutlinedTextField(
                    value = email, onValueChange = { email = it },
                    label = { Text(stringResource(R.string.acct_email_label)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    supportingText = { Text(stringResource(R.string.acct_email_sheet_description)) },
                )
                error?.let { Text(it, style = SessionsType.caption, color = brand.critical) }
                SessionsButton(stringResource(R.string.acct_email_sheet_send), loading = working, enabled = !working, onClick = { send() })
            } else {
                Text(stringResource(R.string.acct_email_sheet_code_heading), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                OutlinedTextField(
                    value = code,
                    onValueChange = { value ->
                        code = value.filter(Char::isDigit).take(6)
                        if (code.length == 6) confirm()
                    },
                    label = { Text(stringResource(R.string.acct_email_sheet_code_label)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    supportingText = { Text(stringResource(R.string.acct_email_sheet_code_sent, email.trim())) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TextButton(onClick = { send() }, enabled = !working && cooldown == 0) {
                        Text(stringResource(R.string.acct_email_sheet_resend))
                    }
                    TextButton(onClick = { awaitingCode = false; code = ""; error = null }, enabled = !working) {
                        Text(stringResource(R.string.acct_email_sheet_change_email))
                    }
                }
                error?.let { Text(it, style = SessionsType.caption, color = brand.critical) }
                SessionsButton(
                    stringResource(R.string.acct_email_sheet_confirm),
                    loading = working,
                    enabled = !working && code.length == 6,
                    onClick = { confirm() },
                )
            }
        }
    }
}

// endregion

// region Passkeys

/**
 * Set by an account card's "Add" (Go's Account tab, the white label's
 * Account) just before it opens Account settings: the passkeys section starts
 * adding one as soon as it loads, once, and clears the flag. iPhone's
 * `accountSettingsStartsPasskey`.
 */
object PendingPasskey {
    val requested = kotlinx.coroutines.flow.MutableStateFlow(false)
}

/**
 * Whether the signed-in person has no passkey yet — an account card offers
 * one only then. False while unknown (signed out, or nothing kept and still
 * reading), so the offer never flashes up for someone who has one. The answer
 * kept from the last read draws at once, so coming back to the page doesn't
 * drop the offer and pop it in again; the fresh read follows each time the
 * caller comes back into composition, so adding one in Account settings puts
 * the offer away.
 */
@Composable
fun rememberNeedsPasskey(): Boolean {
    val container = Deps.current
    val phase by container.session.phase.collectAsState()
    val user = (phase as? AppPhase.SignedIn)?.user
    var needs by remember(user?.id) {
        mutableStateOf(user != null && fromResponseCache { container.account.profile() }?.passkeys?.isEmpty() == true)
    }
    LaunchedEffect(user?.id) {
        needs = if (user == null) {
            false
        } else {
            // A failed read keeps what was shown rather than hiding the offer.
            runCatching { cachingResponses { container.account.profile() } }
                .getOrNull()?.passkeys?.isEmpty() ?: needs
        }
    }
    return needs
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PasskeysSection(
    passkeys: List<AccountPasskey>,
    vm: AccountProfileViewModel,
    confirm: ConfirmationState,
) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val creating by vm.creatingPasskey.collectAsState()
    var naming by remember { mutableStateOf<PasskeyNaming?>(null) }
    val today = remember { LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) }
    val defaultName = stringResource(R.string.acct_passkeys_default_name_with_date, today)
    val nameHeading = stringResource(R.string.acct_passkeys_name_heading)
    val nameBody = stringResource(R.string.acct_passkeys_name_body)
    val renameHeading = stringResource(R.string.acct_passkeys_rename_heading)
    val renameBody = stringResource(R.string.acct_passkeys_rename_body)
    val removeBody = stringResource(R.string.acct_passkeys_remove_body)
    val removeAction = stringResource(R.string.acct_passkeys_remove)
    val removeConfirm = stringResource(R.string.acct_passkeys_remove_confirm)

    val startPasskey: () -> Unit = {
        scope.launch {
            val ceremony: PasskeyCreator.Ceremony = vm.beginPasskey(context) ?: return@launch
            naming = PasskeyNaming(defaultName, nameHeading, nameBody) { vm.finishPasskey(ceremony, it) }
        }
    }
    // Arrived from the account card's "Add": start the ceremony once, now
    // that the settings have loaded.
    val pending by PendingPasskey.requested.collectAsState()
    LaunchedEffect(pending) {
        if (pending) {
            PendingPasskey.requested.value = false
            startPasskey()
        }
    }

    AccountSection(stringResource(R.string.acct_passkeys_heading), stringResource(R.string.acct_passkeys_description)) {
        Box(Modifier.animateContentSize()) {
            AccountCardList(
                passkeys,
                key = { it.id.raw },
                last = {
                    AccountActionRow(
                        stringResource(R.string.acct_passkeys_add),
                        icon = Icons.Default.Add,
                        tone = AccountRowTone.Accent,
                        loading = creating,
                        onClick = startPasskey,
                    )
                },
            ) { passkey ->
                var menu by remember { mutableStateOf(false) }
                val name = vm.displayName(passkey)
                val removeHeading = stringResource(R.string.acct_passkeys_remove_heading, name)
                val removed = stringResource(R.string.acct_passkeys_removed, name)
                val removeFailed = stringResource(R.string.acct_passkeys_remove_failed, name)
                Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = brand.accentText)
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                        passkey.deviceLabel?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                        AccountDates.parse(passkey.createdAt)?.let {
                            Text(
                                stringResource(R.string.acct_passkeys_added, AccountDates.relativeDate(it)),
                                style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued,
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.acct_common_actions_for, name), tint = brand.surfacePrimaryTextSubdued)
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.acct_passkeys_rename)) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    naming = PasskeyNaming(passkey.name.orEmpty(), renameHeading, renameBody) { vm.rename(passkey, it) }
                                },
                            )
                            // The way out, last and set apart.
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text(removeAction, color = brand.critical) }, onClick = {
                                menu = false
                                confirm.request(
                                    ConfirmationRequest(
                                        title = removeHeading,
                                        message = removeBody,
                                        confirmLabel = removeConfirm,
                                        successMessage = removed,
                                        failureMessage = removeFailed,
                                        illustration = ConfirmIllustrationKind.Remove,
                                    ) { vm.delete(passkey) },
                                )
                            })
                        }
                    }
                }
            }
        }
    }
    naming?.let { shown -> PasskeyNameSheet(shown, onDismiss = { naming = null }) }
}

private class PasskeyNaming(val initial: String, val heading: String, val message: String, val commit: (String) -> Unit)

/** Names a new passkey or renames one; saving and dismissing both commit, as on web. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PasskeyNameSheet(naming: PasskeyNaming, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    var name by remember { mutableStateOf(naming.initial) }
    var committed by remember { mutableStateOf(false) }
    fun finish() {
        if (!committed) { committed = true; naming.commit(name) }
        onDismiss()
    }
    SessionsModalBottomSheet(
        onDismissRequest = { finish() },
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(naming.heading, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            Text(naming.message, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text(stringResource(R.string.acct_passkeys_name_field)) },
                placeholder = { Text(stringResource(R.string.acct_passkeys_default_name)) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            SessionsButton(stringResource(R.string.acct_common_save), onClick = { finish() })
        }
    }
}

// endregion

// region Calendar, data

@Composable
private fun CalendarSection(profile: AccountProfile, vm: AccountProfileViewModel, confirm: ConfirmationState) {
    val url = profile.calendarUrl
    val google = profile.googleCalendarUrl
    if (url == null && google == null) return
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val heading = stringResource(R.string.acct_calendar_reset_heading)
    val body = stringResource(R.string.acct_calendar_reset_body)
    val action = stringResource(R.string.acct_calendar_reset)
    val resetDone = stringResource(R.string.acct_calendar_reset_done)
    val resetFailed = stringResource(R.string.acct_calendar_reset_failed)
    fun open(link: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
    AccountSection(stringResource(R.string.acct_calendar_heading), stringResource(R.string.acct_calendar_description)) {
        SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                google?.let {
                    AccountLinkRow(stringResource(R.string.acct_calendar_google), Icons.Default.CalendarMonth) { open(it) }
                    AccountRowDivider()
                }
                url?.let {
                    AccountLinkRow(stringResource(R.string.acct_calendar_download), Icons.Default.Download) { open(it) }
                    AccountRowDivider()
                }
                Row(
                    Modifier.fillMaxWidth().clickable {
                        confirm.request(
                            ConfirmationRequest(
                                title = heading,
                                message = body,
                                confirmLabel = action,
                                successMessage = resetDone,
                                failureMessage = resetFailed,
                                illustration = ConfirmIllustrationKind.Link,
                            ) { vm.resetCalendar() },
                        )
                    }.padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = brand.critical)
                    Spacer(Modifier.width(Spacing.md))
                    Text(action, style = SessionsType.rowTitle, color = brand.critical)
                }
            }
        }
    }
}

@Composable
private fun DataAndSignIns(onCommunication: () -> Unit, onSignIns: () -> Unit) {
    var exporting by remember { mutableStateOf(false) }
    SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
        Column {
            AccountLinkRow(stringResource(R.string.acct_settings_communication), Icons.Outlined.Email, onClick = onCommunication)
            AccountRowDivider()
            // Your data opens the export sheet, which says what it holds.
            AccountLinkRow(stringResource(R.string.acct_export_heading), Icons.Default.Download) { exporting = true }
            AccountRowDivider()
            AccountLinkRow(stringResource(R.string.acct_settings_view_sign_ins), Icons.Default.Computer, onClick = onSignIns)
        }
    }
    if (exporting) ExportSheet(onDismiss = { exporting = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportSheet(onDismiss: () -> Unit) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var export by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val fallback = stringResource(R.string.acct_export_error)
    SessionsModalBottomSheet(onDismissRequest = onDismiss, containerColor = brand.surfacePrimaryBackground, shape = brandSheetShape()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(stringResource(R.string.acct_export_sheet_heading), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            Text(stringResource(R.string.acct_export_sheet_body), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            Text(stringResource(R.string.acct_export_all_rows), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            export?.let { (url, rows) ->
                SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.md) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("account.csv", style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                            Text(pluralStringResource(R.plurals.acct_export_rows, rows, rows), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        }
                        TextButton(onClick = {
                            val absolute = if (url.startsWith("/")) container.origin + url else url
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(absolute))) }
                        }) { Text(stringResource(R.string.acct_export_share), color = brand.accentText) }
                    }
                }
            }
            error?.let { Text(it, style = SessionsType.caption, color = brand.critical) }
            SessionsButton(
                stringResource(R.string.acct_export_generate),
                variant = if (export == null) ButtonVariant.Primary else ButtonVariant.Secondary,
                loading = working,
                enabled = !working,
                onClick = {
                    scope.launch {
                        working = true
                        error = null
                        runCatching { container.account.generateExport() }
                            .onSuccess { export = it }
                            .onFailure { error = it.accountMessage(fallback) }
                        working = false
                    }
                },
            )
        }
    }
}

// endregion
