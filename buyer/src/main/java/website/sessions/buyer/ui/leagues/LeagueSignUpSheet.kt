package website.sessions.buyer.ui.leagues

import java.time.ZoneId
import website.sessions.buyer.data.NextStep
import website.sessions.buyer.ui.session.WhatHappensNextTimeline
import website.sessions.buyer.ui.session.BookedHeadline
import androidx.compose.runtime.saveable.rememberSaveable
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.buyer.ui.LocalBusiness
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.alpha
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.InlineError
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SummaryToggleRow
import website.sessions.core.design.SummaryTrayScaffold
import website.sessions.buyer.ui.checkout.CheckoutTrayBar
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.buyer.data.LeagueDetail
import website.sessions.buyer.data.LeagueRegistrationState
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.checkout.CheckoutPaymentSection
import website.sessions.buyer.ui.sessions.PayOption
import website.sessions.buyer.ui.sessions.PayWithList
import website.sessions.buyer.ui.sessions.heldGiftCardLine
import website.sessions.buyer.ui.util.businessCurrency
import androidx.compose.material3.HorizontalDivider
import website.sessions.buyer.data.TestCard
import website.sessions.buyer.ui.registration.RegistrationBlocksForm
import website.sessions.buyer.ui.rememberViewModel

/**
 * Enters a team or a free agent into a division — the web's
 * `PublicLeagueSheet`: division, how you're joining, the team, the league's
 * registration blocks, then `checkout` (and Stripe when money is owed).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueSignUpSheet(detail: LeagueDetail, onDismiss: () -> Unit, onFinished: () -> Unit) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val chrome = LocalBusiness.current.chrome
    val checkout = rememberStripeCheckout()
    val vm = rememberViewModel {
        LeagueSignUpViewModel(container.leagues, detail, container::uploadTeamIcon)
    }
    val state by vm.state.collectAsState()
    val noPaymentsMessage = stringResource(R.string.checkout_no_payments)
    // The test card Pay uses at a business in test mode (every demo business).
    var testCard by rememberSaveable { mutableStateOf(TestCard.Success) }
    LaunchedEffect(Unit) { vm.loadHeldGiftCards() }

    SessionsModalBottomSheet(
        onDismissRequest = { if (!state.submitting) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        if (state.completed) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.xl)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                Text(detail.name, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                SignUpConfirmation(
                    divisionName = vm.division(state)?.name,
                    teamId = state.completedTeamId,
                    onDone = onFinished,
                )
            }
            return@SessionsModalBottomSheet
        }
        val price = vm.price(state)
        val amountDue = vm.amountDue(state)
        var showsSummary by remember { mutableStateOf(false) }
        // A refusal is said in the sheet under the summary: put it away so the buyer reads it.
        LaunchedEffect(state.error) { if (state.error != null) showsSummary = false }
        // Signing up: the progress line runs — never while Stripe's own sheet stands over it.
        val busy = state.submitting && !checkout.isPresentingPayment
        // Every checkout's bar: the total on one line over a full-width Pay, the total raising what
        // is being bought as a tray out of it.
        // What is being signed up for: the division and how, under the league's name.
        val registrationLine = listOfNotNull(
            vm.division(state)?.name,
            stringResource(
                if (state.mode == LeagueSignUpViewModel.Mode.Team) R.string.leagues_signup_mode_team
                else R.string.leagues_signup_mode_individual,
            ),
        ).joinToString(" · ")
        SummaryTrayScaffold(
            open = showsSummary,
            onOpenChange = { showsSummary = it },
            trayLabel = stringResource(R.string.session_booking_order_summary),
            enabled = price != null,
            busy = busy,
            surface = brand.surfacePrimaryBackground,
            // No size animation of its own: the bar growing into the summary is already eased.
            modifier = Modifier.fillMaxWidth(),
            tray = {
                LeagueOrderSummary(
                    name = detail.name,
                    line = registrationLine,
                    price = price?.let { money(it) }.orEmpty(),
                    giftCardCredit = vm.giftCardSplit(state)?.covered?.takeIf { it > 0 },
                )
            },
            bar = {
                CheckoutTrayBar(open = showsSummary, busy = busy, surface = brand.surfacePrimaryBackground) {
                    // The league, growing the bar into what is being bought; the amount is Pay's.
                    if (amountDue != null) {
                        SummaryToggleRow(
                            label = detail.name,
                            detail = registrationLine.takeIf { it.isNotEmpty() },
                            open = showsSummary,
                            onToggle = { showsSummary = !showsSummary },
                            onClickLabel = stringResource(R.string.session_booking_order_summary),
                        )
                    }
                    // The summary stays up while it is paid for, the progress line running along
                    // its top. "Pay | $120.00", or "Sign up" when nothing is due.
                    val pays = (amountDue ?: 0) > 0
                    SessionsButton(
                        text = stringResource(if (pays) R.string.product_card_checkout_pay else R.string.leagues_sign_up),
                        trailing = amountDue?.takeIf { pays }?.let { money(it) },
                        onClick = {
                            vm.submit { clientSecret, stripeAccountId ->
                                // The key carried on the league, never the platform
                                // key: a direct charge in the business's Stripe mode.
                                val key = detail.stripePublishableKey
                                if (key.isNullOrBlank()) CheckoutOutcome.Failed(noPaymentsMessage)
                                else checkout.awaitPayment(clientSecret, key, chrome?.name ?: detail.name, stripeAccountId, testCard)
                            }
                        },
                        enabled = vm.canSubmit(state),
                        loading = state.submitting,
                    )
                }
            },
        ) {
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Text(detail.name, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)

            if (vm.showsDivisionPicker(state)) {
                Section(stringResource(R.string.leagues_signup_division)) {
                    // Every division, as on the web: one that can't take this entry stays in
                    // place, disabled and tagged.
                    vm.pickerDivisions(state).forEach { division ->
                        val unavailability = vm.unavailability(division, state)
                        ChoiceRow(
                            division.name,
                            teamCount(division.teamIds.size),
                            selected = unavailability == null && state.divisionId == division.id,
                            unavailability = unavailability,
                        ) {
                            vm.selectDivision(division.id)
                        }
                    }
                }
            }

            val division = vm.division(state)
            if (division != null && division.availability.acceptsTeams && division.availability.acceptsIndividuals) {
                Section(stringResource(R.string.leagues_signup_joining_as)) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        LeagueSignUpViewModel.Mode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = state.mode == mode,
                                onClick = { vm.selectMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, 2),
                                // The checkmark took a label's width and broke "As a free agent"
                                // over two lines; the selected fill says which is chosen.
                                icon = {},
                            ) {
                                Text(
                                    stringResource(
                                        if (mode == LeagueSignUpViewModel.Mode.Team) R.string.leagues_signup_mode_team
                                        else R.string.leagues_signup_mode_individual,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = state.mode == LeagueSignUpViewModel.Mode.Individual,
                        enter = sessionsEnter(),
                        exit = sessionsExit(),
                    ) {
                        Text(
                            stringResource(R.string.leagues_signup_individual_help),
                            style = SessionsType.caption,
                            color = brand.surfacePrimaryTextSubdued,
                        )
                    }
                }
            }

            if (state.mode == LeagueSignUpViewModel.Mode.Team) {
                Section(stringResource(R.string.leagues_signup_team)) {
                    vm.teamOptions(state).forEach { team ->
                        ChoiceRow(team.name, playerCount(team.playerCount), state.teamChoice == LeagueSignUpViewModel.TeamChoice.Existing(team.id)) {
                            vm.selectTeam(LeagueSignUpViewModel.TeamChoice.Existing(team.id))
                        }
                    }
                    ChoiceRow(stringResource(R.string.leagues_signup_new_team), null, state.teamChoice == LeagueSignUpViewModel.TeamChoice.New) {
                        vm.selectTeam(LeagueSignUpViewModel.TeamChoice.New)
                    }
                    AnimatedVisibility(
                        visible = state.teamChoice == LeagueSignUpViewModel.TeamChoice.New,
                        enter = sessionsEnter(),
                        exit = sessionsExit(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            OutlinedTextField(
                                value = state.newTeamName,
                                onValueChange = vm::setNewTeamName,
                                shape = brandFieldShape(),
                                label = { Text(stringResource(R.string.leagues_signup_team_name)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TeamIconWell(
                                iconUrl = state.newTeamIcon?.url,
                                name = state.newTeamName.trim().ifEmpty { stringResource(R.string.leagues_signup_new_team) },
                                uploading = state.uploadingIcon,
                                enabled = !state.submitting,
                                onPicked = vm::uploadNewTeamIcon,
                                onRemove = vm::removeNewTeamIcon,
                            )
                        }
                    }
                }
            }

            if (state.form.visibleBlocks.isNotEmpty()) {
                Section(stringResource(R.string.leagues_signup_details)) {
                    RegistrationBlocksForm(
                        form = state.form,
                        businessName = detail.businessName.orEmpty(),
                        onChange = vm::updateForm,
                    )
                }
            }

            val heldGiftCard = vm.heldGiftCard(state)
            val testMode = TestCard.isTestMode(detail.stripePublishableKey)
            if (heldGiftCard != null) {
                // A gift card the buyer holds here leads, as on a product's checkout: chosen until the
                // buyer picks the card. Short of the price, it pays what it can and the card the rest.
                val paysWithGiftCard = vm.paysWithGiftCard(state)
                CheckoutPaymentSection(
                    testMode = testMode,
                    testCard = testCard,
                    onTestCardChange = { testCard = it },
                    enabled = !state.submitting,
                    cardSelected = (amountDue ?: 0) > 0,
                ) {
                    PayWithList(
                        listOf(
                            PayOption(
                                stringResource(R.string.checkout_gift_card),
                                selected = paysWithGiftCard,
                                secondary = heldGiftCardLine(heldGiftCard, heldGiftCard.split(price ?: 0), businessCurrency()),
                                passOf = detail.businessName ?: chrome?.name,
                                passIconUrl = chrome?.iconUrl,
                                passGiftCard = true,
                            ) { vm.choosePayment(giftCard = true) },
                            PayOption(
                                stringResource(R.string.checkout_payment_card),
                                selected = !paysWithGiftCard,
                                cardBrand = if (testMode) testCard.brand else null,
                            ) { vm.choosePayment(giftCard = false) },
                        ),
                    )
                }
            } else if ((price ?: 0) > 0) {
                CheckoutPaymentSection(
                    testMode = testMode,
                    testCard = testCard,
                    onTestCardChange = { testCard = it },
                    enabled = !state.submitting,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                InlineError(state.error?.resolve())
                // The division was full or closed and another can take the entry: the web
                // sheet's inline link, read in the brand's accent as ink.
                if (vm.offersOtherDivision(state)) {
                    Text(
                        stringResource(R.string.leagues_signup_pick_different_division),
                        style = SessionsType.rowSubtitle,
                        fontWeight = FontWeight.SemiBold,
                        color = brand.accentText,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(role = Role.Button) {
                                vm.pickDifferentDivision()
                                // The division picker is at the top of the form.
                                scope.launch { scroll.animateScrollTo(0) }
                            },
                    )
                }
            }
        }
        }
    }
}

/**
 * What is being bought: the league, the division and how they join, at its price, on one tinted
 * card. The total is the bar's, right under it.
 */
@Composable
private fun LeagueOrderSummary(name: String, line: String, price: String, giftCardCredit: Int? = null) {
    val brand = LocalBrandTheme.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(brand.radii.cardShape)
            .background(brand.surfacePrimaryText.copy(alpha = 0.05f))
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                if (line.isNotEmpty()) Text(line, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
            Spacer(Modifier.width(Spacing.sm))
            Text(price, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        }
        // What the held gift card takes off, while it pays; the total is the bar's.
        giftCardCredit?.let { covered ->
            HorizontalDivider(color = brand.surfacePrimaryBorder)
            Row {
                Text(stringResource(R.string.checkout_gift_card), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
                Text(money(-covered), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(title, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        content()
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    detail: String?,
    selected: Boolean,
    unavailability: LeagueRegistrationState? = null,
    onClick: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val enabled = unavailability == null
    Row(
        Modifier
            .fillMaxWidth()
            .clip(brand.radii.mdShape)
            .background(brand.surfacePrimaryBackground)
            .border(
                BorderStroke(if (selected) 1.5.dp else 0.5.dp, if (selected) brand.accent else brand.surfacePrimaryBorder),
                brand.radii.mdShape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.6f)) {
            Text(title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            detail?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
        }
        if (unavailability != null) {
            // "Full" / "Closed" in place of the radio, drawn with the league page's badge: the web
            // sheet's disabled, tagged row.
            LeagueStateBadge(unavailability)
        } else {
            Icon(
                if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                contentDescription = null,
                tint = if (selected) brand.accent else brand.surfacePrimaryTextSubdued,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** The entry landed; a team gets its invite link straight away, as on the web. */
@Composable
private fun SignUpConfirmation(divisionName: String?, teamId: website.sessions.core.model.Id?, onDone: () -> Unit) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val team = teamId?.let { rememberViewModel { TeamViewModel(container.leagues) } }
    val inviteUrl = team?.inviteUrl?.collectAsState()?.value
    val creating = team?.creatingInvite?.collectAsState()?.value ?: false
    val inviteError = team?.error?.collectAsState()?.value

    // The class booking's booked view: the entry's headline, then what happens next — the
    // confirmation, and (for a team) inviting it, the one step left to a captain.
    BookedHeadline(title = stringResource(R.string.leagues_signup_done_title), paymentLine = divisionName)
    WhatHappensNextTimeline(listOf(NextStep.ConfirmationSent()), remember { ZoneId.systemDefault() })
    if (team != null && teamId != null) {
        val shareMessage = inviteUrl?.let { stringResource(R.string.leagues_team_invite_message, it) }
        SessionsCard(Modifier.fillMaxWidth().animateContentSize()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(R.string.leagues_team_invite_title), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                Text(stringResource(R.string.leagues_team_invite_help), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                if (shareMessage == null) {
                    SessionsButton(
                        stringResource(R.string.leagues_team_invite_create),
                        onClick = { team.createInvite(teamId) },
                        variant = ButtonVariant.Secondary,
                        loading = creating,
                    )
                } else {
                    SessionsButton(stringResource(R.string.leagues_team_invite_share), variant = ButtonVariant.Secondary, onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareMessage)
                        }
                        context.startActivity(Intent.createChooser(send, null))
                    })
                }
                InlineError(inviteError?.resolve())
            }
        }
    }
    // Done is a way out, not the next step: subdued.
    SessionsButton(stringResource(R.string.common_done), onClick = onDone, variant = ButtonVariant.Secondary)
}
