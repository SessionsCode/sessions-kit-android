package website.sessions.buyer.ui.account

import androidx.compose.material3.HorizontalDivider
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.util.rethrowIfCancellation
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.InlineError
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.Pill
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.Spacing
import website.sessions.core.design.Toast
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.core.design.sessionsUserMessage
import website.sessions.buyer.data.PaymentMethod
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.rememberViewModel

@Composable
fun AccountSettingsScreen(navController: NavController) {
    val container = Deps.current
    val session = container.session
    val chrome = LocalBusiness.current.chrome
    val toasts = LocalToastCenter.current

    val vm = rememberViewModel { AccountSettingsViewModel(container.repository) }
    val status by vm.state.collectAsState()
    val working by vm.working.collectAsState()
    val error by vm.error.collectAsState()
    val removingIds by vm.removingIds.collectAsState()

    val checkout = rememberStripeCheckout()
    val scope = rememberCoroutineScope()
    val confirm = rememberConfirmationState()

    LaunchedEffect(Unit) { vm.load() }

    val merchantName = chrome?.name ?: stringResource(R.string.merchant_name_fallback)
    val cardAdded = stringResource(R.string.settings_card_added)
    val deleteRequest = ConfirmationRequest(
        title = stringResource(R.string.settings_delete_account),
        message = stringResource(R.string.settings_delete_account_message),
        confirmLabel = stringResource(R.string.settings_delete_account),
        successMessage = stringResource(R.string.settings_delete_account_success),
        failureMessage = stringResource(R.string.settings_delete_account_failure),
        illustration = ConfirmIllustrationKind.Delete,
        tone = ConfirmationRequest.Tone.Destructive,
    ) {
        vm.deleteAccount()
        // Only a delete that went through signs out; a failure throws above
        // and leaves the person signed in with the failure toast.
        session.signOut()
    }

    ScreenScaffold(
        title = stringResource(R.string.settings_account_title),
        onBack = { navController.popBackStack() },
    ) { padding ->
        LoadStateContent(
            status = status,
            onRetry = { vm.load() },
            skeleton = { AccountSettingsSkeleton(padding) },
        ) { (_, cards) ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = Spacing.lg,
                        end = Spacing.lg,
                        top = padding.calculateTopPadding() + Spacing.lg,
                        bottom = padding.calculateBottomPadding() + Spacing.lg,
                    ),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                // The shared settings (profile, email, language, push, passkeys,
                // family, preferences, data) with this screen's saved cards and
                // way out slotted into the web's order.
                AccountSettingsSections(
                    onSignIns = { navController.navigate(AccountRoutes.SIGN_INS) },
                    onCommunication = { navController.navigate(AccountRoutes.COMMUNICATION) },
                    paymentMethods = {
                        // Saved cards in one card, "Add a card" its last row.
                        AccountSection(stringResource(R.string.settings_payment_methods)) {
                            Box(Modifier.animateContentSize()) {
                                AccountCardList(
                                    cards,
                                    key = { it.id.raw },
                                    last = {
                                        AccountActionRow(
                                            stringResource(R.string.settings_add_card),
                                            icon = Icons.Default.Add,
                                            tone = AccountRowTone.Accent,
                                            enabled = !working,
                                            onClick = onAddCard@{
                                                val pk = chrome?.platformStripePublishableKey ?: session.platformStripeKey.value ?: return@onAddCard
                                                scope.launch {
                                                    val clientSecret = vm.beginAddCard() ?: return@launch
                                                    checkout.present(
                                                        clientSecret = clientSecret,
                                                        publishableKey = pk,
                                                        merchantName = merchantName,
                                                        isSetupIntent = true,
                                                    ) { outcome ->
                                                        // TODO: PaymentSheet doesn't surface the attached payment
                                                        //  method id, so we can't call recordPaymentMethodAttached
                                                        //  here. Just reload to pick up the new card server-side.
                                                        if (outcome is CheckoutOutcome.Completed) {
                                                            vm.load()
                                                            toasts.show(cardAdded, tone = Toast.Tone.Positive)
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                    },
                                ) { card ->
                                    val label = cardLabel(card)
                                    val removeRequest = ConfirmationRequest(
                                        title = stringResource(R.string.settings_remove_card_title, label),
                                        message = stringResource(R.string.settings_remove_card_message),
                                        confirmLabel = stringResource(R.string.settings_remove_card_button),
                                        successMessage = stringResource(R.string.settings_remove_card_success, label),
                                        failureMessage = stringResource(R.string.settings_remove_card_failure, label),
                                        illustration = ConfirmIllustrationKind.Remove,
                                        tone = ConfirmationRequest.Tone.Destructive,
                                    ) {
                                        vm.remove(card.id.raw)
                                    }
                                    val defaultSuccess = stringResource(R.string.settings_make_default_success, label)
                                    val defaultFailure = stringResource(R.string.settings_make_default_failure, label)
                                    // The row collapses out once the removal is
                                    // confirmed; the refetch waits for it.
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = card.id.raw !in removingIds,
                                        enter = sessionsEnter(),
                                        exit = sessionsExit(),
                                    ) {
                                        PaymentMethodRow(
                                            card = card,
                                            label = label,
                                            enabled = !working,
                                            onMakeDefault = {
                                                scope.launch {
                                                    try {
                                                        vm.setDefault(card.id.raw)
                                                        toasts.show(defaultSuccess, tone = Toast.Tone.Positive)
                                                    } catch (e: CancellationException) {
                                                        throw e
                                                    } catch (e: Exception) {
                                                        e.rethrowIfCancellation()
                                                        toasts.show(
                                                            defaultFailure,
                                                            detail = e.sessionsUserMessage(),
                                                            tone = Toast.Tone.Critical,
                                                        )
                                                    }
                                                }
                                            },
                                            onRemove = { confirm.request(removeRequest) },
                                        )
                                    }
                                }
                            }
                            InlineError(error?.resolve())
                        }
                    },
                    dangerZone = {
                        // The way out: plain rows in one card, the destructive one last.
                        SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
                            Column {
                                AccountActionRow(
                                    stringResource(R.string.settings_sign_out),
                                    icon = Icons.AutoMirrored.Filled.Logout,
                                    enabled = !working,
                                    onClick = { session.signOut() },
                                )
                                AccountRowDivider()
                                AccountActionRow(
                                    stringResource(R.string.settings_delete_account),
                                    icon = Icons.Outlined.Delete,
                                    tone = AccountRowTone.Critical,
                                    enabled = !working,
                                    onClick = { confirm.request(deleteRequest) },
                                )
                            }
                        }
                    },
                )
            }
        }
    }

    ConfirmationHost(confirm)
}

/** "Visa •••• 4242", as the card row shows it. */
@Composable
private fun cardLabel(card: PaymentMethod): String =
    stringResource(
        R.string.settings_card_display,
        card.brand.replaceFirstChar { it.uppercase() },
        card.last4,
    )

/**
 * Account settings' loading footprint: the Account card's two rows, two
 * saved-card rows, and the buttons, in the loaded screen's paddings.
 */
@Composable
private fun AccountSettingsSkeleton(padding: PaddingValues) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(
                start = Spacing.lg,
                end = Spacing.lg,
                top = padding.calculateTopPadding() + Spacing.lg,
                bottom = padding.calculateBottomPadding() + Spacing.lg,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        SessionsCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                repeat(2) { index ->
                    key(index) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SkeletonText(5, SessionsType.rowSubtitle)
                            SkeletonText(16, SessionsType.rowTitle)
                        }
                    }
                }
            }
        }

        SectionHeader(stringResource(R.string.settings_payment_methods))
        SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                repeat(2) { index ->
                    key(index) {
                        Row(Modifier.padding(start = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                SkeletonText(14, SessionsType.rowTitleStrong)
                                SkeletonText(10, SessionsType.caption)
                            }
                            // The ⋮ button's 48dp touch target.
                            Box(Modifier.size(48.dp))
                        }
                    }
                }
                Box(Modifier.padding(Spacing.md)) { SkeletonText(10, SessionsType.rowTitle) }
            }
        }
    }
}

/** One saved card, a row in the payment methods card, its actions behind ⋮. */
@Composable
private fun PaymentMethodRow(
    card: PaymentMethod,
    label: String,
    enabled: Boolean,
    onMakeDefault: () -> Unit,
    onRemove: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    var menuOpen by remember { mutableStateOf(false) }
    // A press and hold opens the ⋮'s own menu: Make default, then Remove, which asks first.
    Box(
        Modifier
            .fillMaxWidth()
            .holdOpensMenu(enabled) { menuOpen = true }
            .padding(start = Spacing.md, top = Spacing.sm, bottom = Spacing.sm, end = Spacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CreditCard, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        style = SessionsType.rowTitleStrong,
                        color = brand.surfacePrimaryText,
                    )
                    if (card.isDefault) {
                        Spacer(Modifier.width(Spacing.sm))
                        Pill(stringResource(R.string.settings_default), brand.accent)
                    }
                }
                Text(
                    stringResource(R.string.settings_card_expiry, card.expiryMonth, card.expiryYear),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = enabled) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.common_more_actions),
                        tint = brand.surfacePrimaryTextSubdued,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (!card.isDefault) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.settings_make_default)) },
                            leadingIcon = { Icon(Icons.Outlined.StarOutline, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onMakeDefault()
                            },
                        )
                    }
                    // Destructive last; it confirms before anything is removed.
                    if (!card.isDefault) HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings_remove), color = brand.critical) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = brand.critical) },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}
