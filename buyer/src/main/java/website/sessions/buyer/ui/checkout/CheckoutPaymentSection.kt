package website.sessions.buyer.ui.checkout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit

/**
 * The checkout's **Payment** section — the web's and iPhone's `CheckoutPaymentSection`, in the
 * same place: after the order's own fields, above the codes, add-ons and Pay.
 *
 * The heading carries a **Test mode** tag in test mode. With only a card to pay with it is one row
 * of the payment option list, **Pay with card**, its radio chosen, as the web draws it; a flow that
 * also offers passes or credits passes its own list as [options], whose first choice is the card.
 * With the card chosen ([cardSelected]): in test mode the **Test card** chooser, which stands in for
 * the card form; live, the line that says the card comes next, on Stripe's sheet. Both sit inside
 * the card's row ([CardPaymentDetails]); an [options] list that draws them itself sets
 * [cardFormInOptions].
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
    options: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val cardList = @Composable { tags: Boolean ->
        PayWithList(
            listOf(
                PayOption(
                    stringResource(R.string.checkout_payment_card),
                    selected = true,
                    tagsTestMode = tags,
                    details = { CardPaymentDetails(testMode, testCard, onTestCardChange, enabled) },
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
            // One heading for TalkBack — "Payment, Test mode" — read from the string as written,
            // not its all-caps drawing.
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

/** The caution "Test mode" pill beside the Payment heading, or after the card's name. */
@Composable
internal fun TestModeTag() {
    val brand = LocalBrandTheme.current
    Text(
        stringResource(R.string.checkout_payment_test_mode_tag),
        style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
        color = brand.warning,
        modifier = Modifier
            .clip(CircleShape)
            .background(brand.warning.copy(alpha = 0.14f))
            .padding(horizontal = Spacing.sm, vertical = 2.dp),
    )
}

/**
 * The web's `TestModeCardChooser`: a labelled field whose value leads with the outcome and carries
 * the card as subdued detail, opening a menu of the four outcomes; the help line under it.
 */
@Composable
fun TestCardChooser(selected: TestCard, onSelect: (TestCard) -> Unit, enabled: Boolean = true) {
    val brand = LocalBrandTheme.current
    var expanded by remember { mutableStateOf(false) }
    val label = stringResource(R.string.checkout_test_card_label)
    val outcome = stringResource(selected.outcome)
    val spokenCard = stringResource(R.string.checkout_test_card_spoken_card, selected.last4)
    Column(
        // Dimmed while Pay runs, so a locked chooser reads as locked rather than broken.
        Modifier.alpha(if (enabled) 1f else 0.5f),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Box {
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
                        Text(label, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        Text(outcome, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                        Text(selected.cardLine, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                    }
                    Icon(Icons.Filled.UnfoldMore, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                TestCard.entries.forEach { card ->
                    DropdownMenuItem(
                        modifier = Modifier.semantics { this.selected = card == selected },
                        text = {
                            Column {
                                Text(stringResource(card.outcome), style = SessionsType.rowTitle)
                                Text(card.cardLine, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                            }
                        },
                        leadingIcon = {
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
        Text(
            stringResource(R.string.checkout_test_card_help),
            style = SessionsType.caption,
            color = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.padding(horizontal = Spacing.xs),
        )
    }
}
