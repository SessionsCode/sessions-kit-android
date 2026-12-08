package website.sessions.buyer.ui.products

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.buyer.data.MEMBERSHIP_BILLING_CONSENT_KEY
import website.sessions.buyer.data.MEMBERSHIP_CONTRACT_KEY
import website.sessions.buyer.ui.home.blocks.MarkdownText
import website.sessions.buyer.data.PurchaseBlock
import website.sessions.buyer.data.PurchaseBlockAnswers
import website.sessions.buyer.data.PurchaseBlockConfig
import website.sessions.buyer.data.PurchaseBlockKind
import website.sessions.buyer.ui.checkout.SignaturePad

/**
 * The product's blocks in order, their default copy resolved from this app's strings.
 * [minimumTerm] is a membership's minimum commitment ("4 months"), or null for none: the
 * default contract and billing consent then name it rather than promising "cancel anytime".
 */
@Composable
fun rememberPurchaseBlockAnswers(configs: List<PurchaseBlockConfig>, minimumTerm: String? = null): PurchaseBlockAnswers {
    val contract = if (minimumTerm == null) {
        stringResource(R.string.purchase_block_membership_contract_default)
    } else {
        stringResource(R.string.purchase_block_membership_contract_default_with_minimum, minimumTerm)
    }
    val billingConsent = membershipBillingConsentDefault(minimumTerm)
    return remember(configs, contract, billingConsent) {
        PurchaseBlockAnswers.of(configs) { key ->
            when (key) {
                MEMBERSHIP_CONTRACT_KEY -> contract
                MEMBERSHIP_BILLING_CONSENT_KEY -> billingConsent
                else -> null
            }
        }
    }
}

/**
 * The default renewal consent: "I authorize recurring charges … I can cancel anytime", or —
 * with a minimum commitment — "… I commit to at least 4 months, then can cancel anytime".
 */
@Composable
fun membershipBillingConsentDefault(minimumTerm: String?): String =
    if (minimumTerm == null) {
        stringResource(R.string.purchase_block_membership_billing_consent_default)
    } else {
        stringResource(R.string.purchase_block_membership_billing_consent_default_with_minimum, minimumTerm)
    }

/**
 * A product's purchase-page blocks, as the web's `PurchaseBlocks` renders
 * them: rich text, a contract with an "I have read and agree" switch, a
 * signature pad, an acknowledgement checkbox, and a form field (a dropdown
 * when it has choices).
 *
 * A required block shows a visual " *"; TalkBack hears "required" instead.
 */
@Composable
fun PurchaseBlocksForm(
    answers: PurchaseBlockAnswers,
    onChange: (PurchaseBlockAnswers) -> Unit,
    modifier: Modifier = Modifier,
    /** For the email opt-in's "Email me news and offers from {business}". */
    businessName: String = "",
) {
    val brand = LocalBrandTheme.current
    val contractAccept = stringResource(R.string.purchase_block_contract_accept)
    val acknowledgeFallback = stringResource(R.string.purchase_block_acknowledge_fallback)
    val fieldFallback = stringResource(R.string.purchase_block_form_field_fallback)
    val choose = stringResource(R.string.purchase_block_form_field_choose)
    val signatureFallback = stringResource(R.string.purchase_block_signature_label)
    val clear = stringResource(R.string.purchase_block_signature_clear)
    val requiredState = stringResource(R.string.purchase_block_required)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        answers.rendered.forEach { block ->
            val required = if (block.required) requiredState else null
            when (block.kind) {
                PurchaseBlockKind.RichText -> MarkdownText(block.body)

                PurchaseBlockKind.Contract -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    MarkdownText(block.body)
                    SwitchRow(
                        label = contractAccept,
                        required = required,
                        checked = answers.isChecked(block),
                        onCheckedChange = { onChange(answers.withChecked(block, it)) },
                    )
                }

                PurchaseBlockKind.Acknowledgement -> Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = answers.isChecked(block),
                            role = Role.Checkbox,
                            onValueChange = { onChange(answers.withChecked(block, it)) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = answers.isChecked(block),
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = brand.accent, checkmarkColor = brand.accentOn),
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    RequiredLabel(
                        block.label.ifEmpty { acknowledgeFallback },
                        required,
                        SessionsType.rowSubtitle,
                        brand.surfacePrimaryText,
                        Modifier.weight(1f),
                    )
                }

                PurchaseBlockKind.Signature -> SignaturePad(
                    label = block.label.ifEmpty { signatureFallback },
                    required = required,
                    clearLabel = clear,
                    onChange = { onChange(answers.withSignature(block, it)) },
                )

                PurchaseBlockKind.FormField -> {
                    val label = block.label.ifEmpty { fieldFallback }
                    if (block.options.isNotEmpty()) {
                        ChoiceField(label, required, block, answers.text(block), choose) { onChange(answers.withText(block, it)) }
                    } else {
                        OutlinedTextField(
                            value = answers.text(block),
                            onValueChange = { onChange(answers.withText(block, it)) },
                            shape = brandFieldShape(),
                            label = { RequiredLabel(label, required, null, Color.Unspecified) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { if (required != null) stateDescription = required },
                        )
                    }
                }

                // The opt-in, as iPhone draws it: the line and what is sent, beside a switch.
                PurchaseBlockKind.EmailMarketing -> Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = answers.isChecked(block),
                            role = Role.Switch,
                            onValueChange = { onChange(answers.withChecked(block, it)) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.registration_marketing_opt_in, businessName),
                            style = SessionsType.rowTitle,
                            color = brand.surfacePrimaryText,
                        )
                        if (block.descriptor.isNotEmpty()) {
                            Text(block.descriptor, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        }
                    }
                    Spacer(Modifier.width(Spacing.md))
                    Switch(
                        checked = answers.isChecked(block),
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(checkedThumbColor = brand.accentOn, checkedTrackColor = brand.accent),
                    )
                }

                else -> Unit
            }
        }
    }
}

/**
 * A block's label with the visual " *" for a required block. TalkBack reads
 * the label and then "required" in place of the asterisk; inside a merged row
 * (switch, checkbox) the row keeps its own on/off state, so "required" rides
 * on the label rather than replacing that state.
 */
@Composable
internal fun RequiredLabel(
    label: String,
    required: String?,
    style: TextStyle?,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val text = if (required != null) "$label *" else label
    val described = modifier.clearAndSetSemantics {
        contentDescription = if (required != null) "$label, $required" else label
    }
    if (style != null) Text(text, style = style, color = color, modifier = described)
    else Text(text, modifier = described)
}

@Composable
private fun SwitchRow(label: String, required: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RequiredLabel(label, required, SessionsType.rowSubtitle, brand.surfacePrimaryText, Modifier.weight(1f))
        Spacer(Modifier.width(Spacing.md))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedThumbColor = brand.accentOn, checkedTrackColor = brand.accent),
        )
    }
}

@Composable
private fun ChoiceField(
    label: String,
    required: String?,
    block: PurchaseBlock,
    selected: String,
    placeholder: String,
    onSelect: (String) -> Unit,
) {
    val brand = LocalBrandTheme.current
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(brand.radii.md)
    val selectedLabel = block.options.firstOrNull { it.value == selected }?.label
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // The dropdown row below announces the label itself.
        Text(
            if (required != null) "$label *" else label,
            style = SessionsType.rowSubtitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .border(BorderStroke(1.dp, brand.surfacePrimaryBorder), shape)
                    .clickable { expanded = true }
                    .semantics(mergeDescendants = true) {
                        role = Role.DropdownList
                        contentDescription = label
                        if (required != null) stateDescription = required
                    }
                    .padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selectedLabel ?: placeholder,
                    style = SessionsType.rowSubtitle,
                    color = if (selectedLabel == null) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                block.options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onSelect(option.value)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
