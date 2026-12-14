package website.sessions.buyer.ui.checkout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import website.sessions.buyer.R
import website.sessions.buyer.data.TestCard
import website.sessions.buyer.ui.sessions.PayOption
import website.sessions.buyer.ui.sessions.PayWithList
import website.sessions.core.design.CardBrandTile
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.PaymentCardLabel
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.cardBrandLabel
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit

/**
 * The checkout's **Payment** section — the web's and iPhone's `CheckoutPaymentSection`, in the
 * same place: after the order's own fields, above the codes, add-ons and Pay.
 *
 * The heading carries a **Test mode** tag in test mode. With only a card to pay with it is one row
 * of the payment option list, **Pay with card**, its radio chosen, as the web draws it; a flow that
 * also offers passes or credits passes its own list as [options], whose first choice is the card.
 * With the card chosen ([cardSelected]): in test mode the test card chooser, which stands in for
 * the card form; live, the line that says the card comes next, on Stripe's sheet. Both sit inside
 * the card's row ([CardPaymentDetails]); an [options] list that draws them itself sets
 * [cardFormInOptions]. [cardExtra] closes the card's row, under its form: the discount and
 * gift-card codes, which only ever take money off what the card pays (an [options] list puts them
 * in its own card row).
 */
@Composable
fun CheckoutPaymentSection(
    testMode: Boolean,
    testCard: TestCard,
    onTestCardChange: (TestCard) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cardSelected: Boolean = true,
    /** The product checkout's form: no heading, the Test mode tag on the card's own row. */
    tagsCardRow: Boolean = false,
    /** [options] holds the card's form inside the card's row, so it isn't drawn under the list. */
    cardFormInOptions: Boolean = false,
    /** Last in the card's row, under its form (the codes). */
    cardExtra: (@Composable () -> Unit)? = null,
    options: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val cardList = @Composable { tags: Boolean ->
        PayWithList(
            listOf(
                PayOption(
                    stringResource(R.string.checkout_payment_card),
                    selected = true,
                    cardBrand = if (testMode) testCard.brand else null,
                    tagsTestMode = tags,
                    details = {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            CardPaymentDetails(testMode, testCard, onTestCardChange, enabled)
                            cardExtra?.invoke()
                        }
                    },
                ) {},
            ),
        )
    }
    if (tagsCardRow && options == null) {
        Box(modifier.fillMaxWidth()) { cardList(testMode) }
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        val heading = stringResource(R.string.checkout_payment_heading)
        Row(
            // "Payment", read from the string as written, not its all-caps drawing; the Test mode tag
            // beside it is a button of its own, read after it.
            Modifier.padding(start = Spacing.xs).semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                heading.uppercase(),
                style = SessionsType.caption.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.semantics { contentDescription = heading },
            )
            // Only while Pay charges the card: a pass or credit charges nothing, test mode or not.
            if (testMode && cardSelected) TestModeTag()
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (options == null) {
                cardList(false)
            } else {
                options()
                val below = !cardFormInOptions
                AnimatedVisibility(visible = below && cardSelected && testMode, enter = sessionsEnter(), exit = sessionsExit()) {
                    TestCardChooser(testCard, onTestCardChange, enabled)
                }
                AnimatedVisibility(visible = below && cardSelected && !testMode, enter = sessionsEnter(), exit = sessionsExit()) {
                    Text(
                        stringResource(R.string.checkout_payment_card_next),
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        modifier = Modifier.padding(horizontal = Spacing.xs),
                    )
                }
            }
        }
    }
}

/**
 * What the card's row holds once chosen: in test mode the test card chooser, which stands in for
 * the card form; live, the line that says the card is entered next, on Stripe's sheet.
 */
@Composable
fun CardPaymentDetails(testMode: Boolean, testCard: TestCard, onTestCardChange: (TestCard) -> Unit, enabled: Boolean = true) {
    val brand = LocalBrandTheme.current
    if (testMode) {
        TestCardChooser(testCard, onTestCardChange, enabled)
    } else {
        Text(stringResource(R.string.checkout_payment_card_next), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
    }
}

/**
 * The caution "Test mode" tag beside the Payment heading, or after the card's name: a flask and the
 * words, the same flask the web and iPhone draw. Tapping it opens [TestModeExplainer], which says
 * what test mode means.
 */
@Composable
internal fun TestModeTag() {
    val brand = LocalBrandTheme.current
    var explaining by remember { mutableStateOf(false) }
    val description = stringResource(R.string.checkout_test_mode_help_a11y)
    Row(
        Modifier
            // Compose widens a small clickable's touch area to 48dp in hit testing, so the chip keeps
            // its size and the heading it sits in doesn't grow.
            .clip(CircleShape)
            .clickable(role = Role.Button) { explaining = true }
            .semantics(mergeDescendants = true) { contentDescription = description }
            .background(brand.warning.copy(alpha = 0.14f))
            .padding(start = 6.dp, end = Spacing.sm, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Outlined.Science, contentDescription = null, tint = brand.warning, modifier = Modifier.size(14.dp))
        Text(
            stringResource(R.string.checkout_payment_test_mode_tag),
            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = brand.warning,
        )
    }
    if (explaining) TestModeExplainer(onDismiss = { explaining = false })
}

/**
 * What test mode means, opened from its tag: nothing real is charged (the business hasn't finished
 * connecting payments, or is previewing), how the test cards work, and that nothing is kept on a
 * real card. The web's and iPhone's sheet, in the same words.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TestModeExplainer(onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsModalBottomSheet(onDismissRequest = onDismiss, containerColor = brand.surfacePrimaryBackground, shape = brandSheetShape()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                stringResource(R.string.checkout_test_mode_help_title),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            TestModeIllustration()
            listOf(
                Icons.Outlined.CreditCard to R.string.checkout_test_mode_help_no_charge,
                Icons.Outlined.Science to R.string.checkout_test_mode_help_test_cards,
                Icons.Outlined.Lock to R.string.checkout_test_mode_help_nothing_saved,
            ).forEach { (icon, text) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    // Each point's icon on a soft accent tile, as the web's and iPhone's sheets set it.
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(brand.radii.nested.smShape)
                            .background(brand.accent.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(22.dp))
                    }
                    Text(stringResource(text), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * The explainer's picture: the test cards fanned out in their brands' own colours, with the Test
 * mode tag's flask on them, on the tag's caution wash. The web's and iPhone's sheets draw the same
 * picture. Decorative.
 */
@Composable
private fun TestModeIllustration() {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(128.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(brand.warning.copy(alpha = 0.12f))
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        listOf(Triple("amex", -12f, -72), Triple("mastercard", 12f, 72), Triple("visa", 0f, 0)).forEach { (card, angle, x) ->
            Box(Modifier.offset(x = x.dp).rotate(angle).shadow(2.dp, brand.radii.nested.xsShape)) {
                CardBrandTile(card, width = 84.dp, height = 54.dp)
            }
        }
        Box(
            Modifier
                .offset(y = 40.dp)
                .size(40.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(brand.surfacePrimaryBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Science, contentDescription = null, tint = brand.warning, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * The web's `TestModeCardChooser`: a field whose value leads with the outcome and carries the card —
 * its brand's mark and "•••• 4242" — as subdued detail, opening a menu of the test cards. What test
 * mode means is behind the Test mode tag ([TestModeExplainer]), not under the field.
 */
@Composable
fun TestCardChooser(selected: TestCard, onSelect: (TestCard) -> Unit, enabled: Boolean = true) {
    val brand = LocalBrandTheme.current
    var expanded by remember { mutableStateOf(false) }
    val label = stringResource(R.string.checkout_test_card_label)
    val outcome = stringResource(selected.outcome)
    val spokenCard = stringResource(R.string.checkout_test_card_spoken_card, cardBrandLabel(selected.brand), selected.last4)
    Box(
        // Dimmed while Pay runs, so a locked chooser reads as locked rather than broken.
        Modifier.alpha(if (enabled) 1f else 0.5f),
    ) {
        SessionsCard(
            Modifier
                .fillMaxWidth()
                .clip(brand.radii.cardShape)
                .clickable(enabled = enabled, role = Role.DropdownList) { expanded = true }
                .semantics(mergeDescendants = true) {
                    contentDescription = label
                    stateDescription = "$outcome, $spokenCard"
                },
            padding = Spacing.md,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(outcome, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                    PaymentCardLabel(selected.brand, selected.last4, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, colored = true)
                }
                Icon(Icons.Filled.UnfoldMore, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
            }
        }
        // On the theme's own surface, in its own shape, rather than Material's tinted gray.
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = brand.surfacePrimaryBackground,
            shape = brand.radii.cardShape,
        ) {
            TestCard.entries.forEach { card ->
                val cardOutcome = stringResource(card.outcome)
                val cardSpoken = stringResource(R.string.checkout_test_card_spoken_card, cardBrandLabel(card.brand), card.last4)
                DropdownMenuItem(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        this.selected = card == selected
                        contentDescription = "$cardOutcome, $cardSpoken"
                    },
                    text = {
                        Column {
                            Text(cardOutcome, style = SessionsType.rowTitle)
                            PaymentCardLabel(card.brand, card.last4, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, colored = true)
                        }
                    },
                    // The chosen card's checkmark at the row's trailing edge, as the web's select draws it.
                    trailingIcon = {
                        Box(Modifier.size(24.dp)) {
                            if (card == selected) Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentText)
                        }
                    },
                    onClick = {
                        onSelect(card)
                        expanded = false
                    },
                )
            }
        }
    }
}

/**
 * A checkout's bar under a [website.sessions.core.design.SummaryTrayScaffold] — the session
 * checkout's: what it comes to (a [website.sessions.core.design.SummaryToggleRow], which raises the
 * order summary) over the full-width action, under a hairline that goes while the summary stands on
 * the bar (the two are one surface) or while the tray's progress line runs along its edge.
 */
@Composable
internal fun CheckoutTrayBar(open: Boolean, busy: Boolean, surface: Color, content: @Composable ColumnScope.() -> Unit) {
    val brand = LocalBrandTheme.current
    Box(Modifier.fillMaxWidth().background(surface)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.md, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            content = content,
        )
        // Fades as the tray settles on it, as the tray's own bar's does.
        val hairline by animateFloatAsState(if (open || busy) 0f else 1f, tween(160), label = "hairline")
        HorizontalDivider(Modifier.align(Alignment.TopStart).alpha(hairline), color = brand.surfacePrimaryBorder)
    }
}
