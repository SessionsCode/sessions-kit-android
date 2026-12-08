package website.sessions.buyer.ui.registration

import website.sessions.core.design.SessionsModalBottomSheet
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import website.sessions.buyer.R
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.buyer.data.FormBlock
import website.sessions.buyer.data.RegistrationFormState
import website.sessions.buyer.ui.checkout.signatureDataUrl
import website.sessions.buyer.ui.home.blocks.MarkdownText

/**
 * Every registration block kind the web renders, in the operator's order,
 * filtered to the registration type — the Compose twin of the iOS
 * `RegistrationFormView`.
 */
@Composable
fun RegistrationBlocksForm(
    form: RegistrationFormState,
    businessName: String,
    onChange: (RegistrationFormState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    var reviewing by remember { mutableStateOf<FormBlock?>(null) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        form.visibleBlocks.forEach { block ->
            when (val kind = block.kind) {
                is FormBlock.Kind.SectionHeader -> Column(Modifier.padding(top = Spacing.sm)) {
                    Text(kind.title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                    kind.subtitle?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                }

                is FormBlock.Kind.Text -> OutlinedTextField(
                    value = form.answer(kind.key),
                    onValueChange = { onChange(form.withAnswer(kind.key, it)) },
                    shape = brandFieldShape(),
                    label = { Text(if (kind.required) "${kind.label} *" else kind.label) },
                    placeholder = kind.placeholder?.let { { Text(it) } },
                    supportingText = block.helperText?.let { { Text(it) } },
                    singleLine = kind.inputType != "textarea",
                    minLines = if (kind.inputType == "textarea") 3 else 1,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = when (kind.inputType) {
                            "email" -> KeyboardType.Email
                            "tel" -> KeyboardType.Phone
                            "number" -> KeyboardType.Number
                            else -> KeyboardType.Text
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                is FormBlock.Kind.Select -> SelectField(
                    label = if (kind.required) "${kind.label} *" else kind.label,
                    options = kind.options,
                    selected = form.answer(kind.key),
                    helper = block.helperText,
                    onSelect = { onChange(form.withAnswer(kind.key, it)) },
                )

                is FormBlock.Kind.Acknowledgement -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(kind.prompt, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = form.answer(kind.key) == "true",
                            onCheckedChange = { onChange(form.withAcknowledged(kind.key, it)) },
                            colors = CheckboxDefaults.colors(checkedColor = brand.accent),
                        )
                        Text(
                            if (kind.required) "${kind.label} *" else kind.label,
                            style = SessionsType.rowTitle,
                            color = brand.surfacePrimaryText,
                        )
                    }
                    block.helperText?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                }

                is FormBlock.Kind.Contract -> {
                    val accepted = block.index in form.acceptedContracts
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(brand.radii.md))
                            .background(brand.surfacePrimaryBackground)
                            .border(BorderStroke(0.5.dp, brand.surfacePrimaryBorder), RoundedCornerShape(brand.radii.md))
                            .clickable { reviewing = block }
                            .padding(Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (accepted) Icons.Filled.CheckCircle else Icons.Filled.Description,
                            contentDescription = null,
                            tint = if (accepted) brand.positive else brand.accent,
                        )
                        Spacer(Modifier.width(Spacing.md))
                        Column(Modifier.weight(1f)) {
                            Text(kind.title ?: stringResource(R.string.registration_contract_title), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                            Text(
                                when {
                                    accepted -> stringResource(R.string.registration_contract_signed)
                                    kind.signatureRequired -> stringResource(R.string.registration_contract_review_and_sign)
                                    else -> stringResource(R.string.registration_contract_review)
                                },
                                style = SessionsType.caption,
                                color = brand.surfacePrimaryTextSubdued,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                    }
                }

                is FormBlock.Kind.EmailMarketing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.registration_marketing_opt_in, businessName), style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                        kind.descriptor?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        }
                    }
                    Switch(
                        checked = form.emailMarketingConsent,
                        onCheckedChange = { onChange(form.copy(emailMarketingConsent = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = brand.accent),
                    )
                }
            }
        }
    }

    reviewing?.let { block ->
        val kind = block.kind as? FormBlock.Kind.Contract ?: return@let
        ContractSheet(
            kind = kind,
            onDismiss = { reviewing = null },
            onAgree = { signature ->
                onChange(form.withContractAccepted(block.index, signature))
                reviewing = null
            },
        )
    }
}

@Composable
private fun SelectField(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    helper: String?,
    onSelect: (String) -> Unit,
) {
    val brand = LocalBrandTheme.current
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(brand.radii.md))
                    .border(BorderStroke(1.dp, brand.surfacePrimaryBorder), RoundedCornerShape(brand.radii.md))
                    .clickable { expanded = true }
                    .padding(Spacing.md),
            ) {
                Text(
                    options.firstOrNull { it.first == selected }?.second ?: stringResource(R.string.registration_select_placeholder),
                    style = SessionsType.rowSubtitle,
                    color = if (selected.isEmpty()) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (value, optionLabel) ->
                    DropdownMenuItem(
                        text = { Text(optionLabel) },
                        onClick = {
                            onSelect(value)
                            expanded = false
                        },
                    )
                }
            }
        }
        helper?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
    }
}

/** The contract text, Agree, and a signature pad when the contract asks for one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContractSheet(
    kind: FormBlock.Kind.Contract,
    onDismiss: () -> Unit,
    onAgree: (signature: String?) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var padSize by remember { mutableStateOf(IntSize.Zero) }

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(kind.title ?: stringResource(R.string.registration_contract_title), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            // Markdown, as the web's contract review renders it.
            MarkdownText(kind.content)
            if (kind.signatureRequired) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.registration_contract_sign_below), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                    TextButton(onClick = { strokes.clear() }, enabled = strokes.isNotEmpty()) { Text(stringResource(R.string.registration_contract_clear)) }
                }
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(brand.radii.md))
                        .background(brand.surfaceSecondaryBackground)
                        .border(BorderStroke(1.dp, brand.surfacePrimaryBorder), RoundedCornerShape(brand.radii.md))
                        .onSizeChanged { padSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { strokes.add(listOf(it)) },
                                onDrag = { change, _ ->
                                    if (strokes.isNotEmpty()) {
                                        strokes[strokes.lastIndex] = strokes.last() + change.position
                                    }
                                },
                            )
                        },
                ) {
                    strokes.forEach { stroke ->
                        val path = Path()
                        stroke.firstOrNull()?.let { path.moveTo(it.x, it.y) }
                        stroke.drop(1).forEach { path.lineTo(it.x, it.y) }
                        drawPath(path, brand.surfacePrimaryText, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
            SessionsButton(
                text = stringResource(R.string.registration_contract_agree),
                onClick = { onAgree(if (kind.signatureRequired) signatureDataUrl(strokes, padSize) else null) },
                enabled = !kind.signatureRequired || strokes.isNotEmpty(),
                variant = ButtonVariant.Primary,
            )
        }
    }
}
