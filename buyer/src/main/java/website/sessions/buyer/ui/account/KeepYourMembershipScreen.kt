package website.sessions.buyer.ui.account

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Loyalty
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.app.SignInPurpose
import website.sessions.buyer.data.KeepYourMembership
import website.sessions.buyer.data.TestCard
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.LocalOpenBusinessPage
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.StripeCheckout
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.EmptyState
import website.sessions.core.design.ErrorState
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.PaymentCardLabel
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsIconTile
import website.sessions.core.design.SessionsIconTileSize
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonScreen
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.Toast
import website.sessions.core.design.cardBrandLabel
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.Money
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * A Keep your membership link (`/@handle/keep-your-membership`) the app was opened with: the
 * business's handle, until the root opens its screen and clears it.
 */
object PendingKeepYourMembership {
    val handle = MutableStateFlow<String?>(null)
}

/**
 * `/@<handle>/keep-your-membership` — where a member of a studio leaving Mindbody or Mariana Tek
 * confirms the card that pays for their membership on Sessions: the web's `KeepYourMembershipPage`,
 * state for state and word for word. The memberships that move and when Sessions first charges
 * each, then the card step, led by what the card needs: keep it, update a declined one, or add
 * one. Keep this card sends nothing; a different card runs Stripe's sheet against a SetupIntent on
 * the studio's own account (the success test card under a test key), then puts it on file.
 * Signed out, it asks to sign in first and loads once someone is.
 *
 * The business is [LocalBusiness]'s: Go pushes this inside the business ([Routes.KEEP_YOUR_MEMBERSHIP]
 * with its handle), the white label is pinned to its own.
 */
@Composable
fun KeepYourMembershipScreen(navController: NavController) {
    val container = Deps.current
    val session = container.session
    val business = LocalBusiness.current
    val handle = business.requireHandle
    val chrome = business.chrome
    val phase by session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    val vm = rememberViewModel(key = "keep-your-membership-$handle") {
        KeepYourMembershipViewModel(container.keepYourMembership) { forHandle ->
            container.chromes.load(forHandle)
            container.chromes.flow(forHandle).value?.id ?: error("Business not found")
        }
    }
    val status by vm.status.collectAsState()

    val businessName = chrome?.name?.takeIf { it.isNotBlank() }
    // What the copy names before the studio's name has loaded: its handle, as iPhone's, never "".
    val studioLabel = businessName ?: handle
    val signInPurpose = SignInPurpose.custom(
        R.string.keep_your_membership_signed_out_message,
        R.string.keep_your_membership_signed_out_description,
        businessName.orEmpty(),
    )
    LaunchedEffect(phase) {
        when {
            phase is AppPhase.Launching -> Unit
            signedIn -> vm.load(handle, chrome?.id)
            else -> vm.reset()
        }
    }
    // Opened signed out (a migration email on a phone that isn't signed in): sign in first, once,
    // as soon as the studio's name is known, so the sheet's reason names it.
    var askedToSignIn by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(phase, businessName) {
        if (phase is AppPhase.Launching || signedIn || businessName == null || askedToSignIn) return@LaunchedEffect
        askedToSignIn = true
        session.requestSignIn(SignInIntent.Purpose(signInPurpose))
    }

    // Stripe's sheet is presented from here, above the card step's transitions, and what its
    // completion reports (the ViewModel puts the card on file) is toasted here, once.
    val checkout = rememberStripeCheckout()
    val toasts = LocalToastCenter.current
    val notice by vm.notice.collectAsState()
    val savedToast = stringResource(R.string.keep_your_membership_saved_toast)
    val saveFailed = stringResource(R.string.keep_your_membership_save_failed)
    LaunchedEffect(notice) {
        when (val shown = notice ?: return@LaunchedEffect) {
            KeepYourMembershipViewModel.Notice.Saved -> toasts.show(savedToast, tone = Toast.Tone.Positive)
            is KeepYourMembershipViewModel.Notice.SaveFailed -> toasts.show(shown.serverMessage ?: saveFailed, tone = Toast.Tone.Critical)
        }
        vm.noticeShown()
    }

    ScreenScaffold(title = stringResource(R.string.keep_your_membership_title), onBack = { navController.popBackStack() }) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        when {
            phase is AppPhase.Launching -> SkeletonScreen(modifier) { KeepSkeleton() }
            !signedIn -> Column(modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                BusinessSignInPrompt(
                    onSignIn = { session.requestSignIn(SignInIntent.Purpose(signInPurpose)) },
                    title = stringResource(R.string.keep_your_membership_signed_out_message),
                    message = stringResource(R.string.keep_your_membership_signed_out_description, studioLabel),
                    showsPerks = false,
                )
            }
            else -> when (val current = status) {
                is LoadStatus.Idle, is LoadStatus.Loading -> SkeletonScreen(modifier) { KeepSkeleton() }
                is LoadStatus.Failed -> ErrorState(onRetry = { vm.load(handle, chrome?.id, force = true) }, modifier = modifier)
                is LoadStatus.Loaded -> {
                    val membership = current.value
                    if (membership == null) {
                        val openBusinessPage = LocalOpenBusinessPage.current
                        EmptyState(
                            title = stringResource(R.string.keep_your_membership_not_found_heading),
                            icon = Icons.Outlined.Loyalty,
                            message = stringResource(R.string.keep_your_membership_not_found_body, studioLabel),
                            modifier = modifier,
                        ) {
                            SessionsButton(
                                stringResource(R.string.keep_your_membership_not_found_action),
                                onClick = {
                                    navController.popBackStack()
                                    // Go opens the business's page; the white label is the
                                    // business's own, so its Home.
                                    if (openBusinessPage != null) {
                                        openBusinessPage(handle)
                                    } else {
                                        navController.navigate(Routes.HOME) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                // An empty state's way out is a default button, as on the web and iPhone.
                                variant = ButtonVariant.Secondary,
                                fullWidth = false,
                            )
                        }
                    } else {
                        KeepYourMembershipContent(membership, vm, checkout, chrome?.name, chrome?.timezone, modifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun KeepYourMembershipContent(
    membership: KeepYourMembership,
    vm: KeepYourMembershipViewModel,
    checkout: StripeCheckout,
    businessName: String?,
    timezone: String?,
    modifier: Modifier,
) {
    val brand = LocalBrandTheme.current
    val studio = membership.businessName.ifBlank { businessName.orEmpty() }
    val zone = remember(timezone) { timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault() }
    val day = remember(zone) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.getDefault()).withZone(zone) }
    val platform = when (membership.sourcePlatform) {
        KeepYourMembership.SourcePlatform.Mindbody -> stringResource(R.string.keep_your_membership_platform_mindbody)
        KeepYourMembership.SourcePlatform.MarianaTek -> stringResource(R.string.keep_your_membership_platform_marianatek)
        KeepYourMembership.SourcePlatform.Other -> null
    }
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        Text(
            if (platform != null) {
                stringResource(R.string.keep_your_membership_subheading, platform)
            } else {
                stringResource(R.string.keep_your_membership_subheading_fallback, studio)
            },
            style = SessionsType.rowSubtitle,
            color = brand.surfacePrimaryTextSubdued,
        )

        AccountSection(title = stringResource(R.string.keep_your_membership_memberships_heading)) {
            AccountCardList(membership.memberships, key = { it.id.raw }) { row ->
                MembershipRow(row.name, membershipDetail(row, day))
            }
        }

        CardSection(membership, vm, checkout, studio, day)
    }
}

/** One membership's line under its name, as the web's rows read. */
@Composable
private fun membershipDetail(row: KeepYourMembership.Membership, day: DateTimeFormatter): String {
    val first = row.firstChargeAt
    return when {
        row.onSessions -> stringResource(R.string.keep_your_membership_billing_on_sessions)
        first == null -> stringResource(R.string.keep_your_membership_first_charge_unknown)
        row.amount == null -> stringResource(R.string.keep_your_membership_first_charge_date, day.format(first))
        else -> stringResource(
            R.string.keep_your_membership_first_charge,
            day.format(first),
            Money.format(row.amount, row.currency ?: website.sessions.buyer.ui.util.businessCurrency()),
        )
    }
}

@Composable
private fun MembershipRow(name: String, detail: String) {
    val brand = LocalBrandTheme.current
    // One TalkBack stop: the name, then its line; the tile is decorative.
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SessionsIconTile(Icons.Outlined.Loyalty, size = SessionsIconTileSize.Compact)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            Text(detail, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

/** The card step: its heading and line by what the card needs, then review or done. */
@Composable
private fun CardSection(
    membership: KeepYourMembership,
    vm: KeepYourMembershipViewModel,
    checkout: StripeCheckout,
    studio: String,
    day: DateTimeFormatter,
) {
    val step by vm.step.collectAsState()
    val lead = membership.lead
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(
            title = stringResource(
                when (lead) {
                    KeepYourMembership.Lead.Add -> R.string.keep_your_membership_add_heading
                    KeepYourMembership.Lead.Update -> R.string.keep_your_membership_update_heading
                    KeepYourMembership.Lead.Keep -> R.string.keep_your_membership_keep_heading
                },
            ),
            subtitle = when (lead) {
                KeepYourMembership.Lead.Add -> stringResource(R.string.keep_your_membership_add_description)
                KeepYourMembership.Lead.Update -> stringResource(R.string.keep_your_membership_update_description)
                KeepYourMembership.Lead.Keep -> stringResource(R.string.keep_your_membership_keep_description, studio)
            },
        )
        AnimatedContent(targetState = step, label = "keep-card-step", modifier = Modifier.animateContentSize()) { shown ->
            when (shown) {
                KeepYourMembershipViewModel.Step.Review -> CardReview(membership, vm, checkout, studio)
                KeepYourMembershipViewModel.Step.Kept, KeepYourMembershipViewModel.Step.Saved -> {
                    val first = membership.firstCharge
                    EmptyState(
                        title = stringResource(
                            if (shown == KeepYourMembershipViewModel.Step.Saved) {
                                R.string.keep_your_membership_saved_heading
                            } else {
                                R.string.keep_your_membership_kept_heading
                            },
                        ),
                        icon = Icons.Filled.Check,
                        message = if (first == null) {
                            stringResource(R.string.keep_your_membership_done_body_no_date, studio)
                        } else {
                            stringResource(R.string.keep_your_membership_done_body, studio, day.format(first))
                        },
                        compact = true,
                        // The button that was focused is gone: say where things stand.
                        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}

@Composable
private fun CardReview(membership: KeepYourMembership, vm: KeepYourMembershipViewModel, checkout: StripeCheckout, studio: String) {
    val brand = LocalBrandTheme.current
    val preparing by vm.preparing.collectAsState()
    val saving by vm.saving.collectAsState()
    val scope = rememberCoroutineScope()
    val toasts = LocalToastCenter.current
    val prepareFailed = stringResource(R.string.keep_your_membership_prepare_failed)
    val saveFailed = stringResource(R.string.keep_your_membership_save_failed)
    val busy = preparing || saving

    // A different card: a SetupIntent on the studio's account, Stripe's sheet, then on file.
    // Backing out of the sheet leaves the review as it was.
    val useDifferentCard: () -> Unit = {
        scope.launch {
            val intent = vm.prepareCard().getOrElse { error ->
                val message = (error as? KeepYourMembershipViewModel.FailureException)?.failure?.serverMessage
                toasts.show(message ?: prepareFailed, tone = Toast.Tone.Critical)
                return@launch
            }
            checkout.present(
                clientSecret = intent.clientSecret,
                publishableKey = intent.publishableKey,
                merchantName = studio,
                stripeAccountId = intent.stripeAccountId,
                isSetupIntent = true,
                // A demo business saves the success test card, never a typed one.
                testCard = TestCard.Success,
            ) { outcome ->
                when (outcome) {
                    // Put on file by the ViewModel, which toasts the result through its notice.
                    is CheckoutOutcome.Completed -> vm.onCheckoutCompleted()
                    is CheckoutOutcome.Canceled -> vm.onCheckoutEnded()
                    is CheckoutOutcome.Failed -> {
                        vm.onCheckoutEnded()
                        toasts.show(outcome.message ?: saveFailed, tone = Toast.Tone.Critical)
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        membership.card?.let { card ->
            SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        val last4 = card.last4
                        if (last4 != null) {
                            PaymentCardLabel(card.brand, last4, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, colored = true)
                        } else {
                            Text(cardBrandLabel(card.brand.orEmpty()), style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                        }
                        when {
                            card.refused -> StatusBadge(stringResource(R.string.keep_your_membership_refused_tag), StatusTone.Critical)
                            card.verified -> StatusBadge(stringResource(R.string.keep_your_membership_verified_tag), StatusTone.Positive)
                        }
                    }
                    val month = card.expMonth
                    val year = card.expYear
                    if (month != null && year != null) {
                        Text(
                            stringResource(
                                R.string.keep_your_membership_card_expiry,
                                month.toString().padStart(2, '0'),
                                (year % 100).toString().padStart(2, '0'),
                            ),
                            style = SessionsType.caption,
                            color = brand.surfacePrimaryTextSubdued,
                        )
                    }
                }
            }
        }
        if (membership.lead == KeepYourMembership.Lead.Keep) {
            SessionsButton(
                stringResource(R.string.keep_your_membership_keep_button),
                onClick = { vm.keepCard() },
                icon = Icons.Filled.Check,
                enabled = !busy,
            )
            SessionsButton(
                stringResource(R.string.keep_your_membership_different_button),
                onClick = useDifferentCard,
                variant = ButtonVariant.Secondary,
                icon = Icons.Outlined.CreditCard,
                loading = busy,
            )
        } else {
            SessionsButton(
                stringResource(
                    if (membership.lead == KeepYourMembership.Lead.Add) {
                        R.string.keep_your_membership_add_button
                    } else {
                        R.string.keep_your_membership_update_button
                    },
                ),
                onClick = useDifferentCard,
                icon = Icons.Outlined.CreditCard,
                loading = busy,
            )
        }
    }
}

/** The loaded page's shape: the subheading, one membership row, the card step. */
@Composable
private fun KeepSkeleton() {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxWidth().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        SkeletonText(30, SessionsType.rowSubtitle)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SkeletonText(16, SessionsType.sectionTitle)
            SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    SessionsIconTile(Icons.Outlined.Loyalty, size = SessionsIconTileSize.Compact)
                    Spacer(Modifier.width(Spacing.md))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SkeletonText(18, SessionsType.rowTitle)
                        SkeletonText(30, SessionsType.caption)
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SkeletonText(14, SessionsType.sectionTitle)
            SkeletonText(40, SessionsType.caption)
            SkeletonView(Modifier.fillMaxWidth().height(50.dp), shape = brand.radii.buttonShape)
        }
    }
}
