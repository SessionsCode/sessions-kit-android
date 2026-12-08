package website.sessions.buyer.ui.session

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.res.stringResource
import website.sessions.core.R as CoreR
import website.sessions.buyer.R
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationSheet
import website.sessions.core.design.InlineError
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.admissionAgeChipLabel
import website.sessions.core.design.admissionAgeConfirmLabel
import website.sessions.core.design.admissionAgePhotoIdLine
import website.sessions.core.design.admissionAgePrompt
import website.sessions.core.model.AdmissionAge

/**
 * The door age rule among a session's facts: a "19+" chip, and under it
 * the photo-ID line. Draws nothing for a session without a rule. [leading]
 * sets other chips (the picker's "Few left") in the same row ahead of the
 * age chip, wrapping only when the row runs out, the ID line under them all.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdmissionAgeFacts(
    age: AdmissionAge,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val chip = admissionAgeChipLabel(age)
    if (chip == null) {
        leading?.invoke()
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            leading?.let { Box(Modifier.align(Alignment.CenterVertically)) { it() } }
            // The accent-tinted pill with its ID glyph, as iOS draws the rule (`Pill`).
            Row(
                Modifier
                    .align(Alignment.CenterVertically)
                    .clip(brand.radii.roundShape)
                    .background(brand.accent.copy(alpha = 0.14f))
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Icon(Icons.Outlined.Badge, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(14.dp))
                Text(chip, style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold), color = brand.accentText)
            }
        }
        admissionAgePhotoIdLine(age)?.let {
            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

/**
 * Accepting an offered place on an 18+ / 19+ / 21+ session: joining the queue asked nothing, so the
 * buyer of the place confirms the rule here, in the shared confirmation: the heading is the act
 * ("Accept spot"), the body the rule and what accepting confirms.
 */
@Composable
internal fun AgeRuleOfferDialog(
    age: AdmissionAge.Minimum,
    tickets: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accept = stringResource(R.string.session_accept_offer)
    ConfirmationSheet(
        illustration = ConfirmIllustrationKind.Approve,
        title = accept,
        message = "${admissionAgePrompt(age)}\n${admissionAgeConfirmLabel(age, tickets)}",
        confirmLabel = accept,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/**
 * The checkout's door age rule: a checkbox row directly above Pay, worded for one ticket or a
 * party. Pay stays enabled; tapping it unticked (or a server refusal for `ageRuleAccepted`) marks
 * the row [invalid], and each new [nudge] scrolls it back into view.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AgeRuleConfirmRow(
    age: AdmissionAge.Minimum,
    tickets: Int,
    checked: Boolean,
    invalid: Boolean,
    nudge: Int,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val bringIntoView = remember { BringIntoViewRequester() }
    val message = if (invalid) stringResource(CoreR.string.admission_age_confirm_required) else null
    LaunchedEffect(nudge) {
        if (nudge > 0) runCatching { bringIntoView.bringIntoView() }
    }
    Column(
        modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        // The rule itself, above the box, as the web's checkout repeats it.
        Text(
            admissionAgePrompt(age),
            style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
            color = brand.surfacePrimaryText,
        )
        // The whole row is the 48dp target; the box draws flush with the error icon under it.
        Row(
            Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(brand.radii.mdShape)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
                .semantics { message?.let { error(it) } },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                // The row toggles; the box only draws.
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = brand.accent,
                    checkmarkColor = brand.accentOn,
                    uncheckedColor = if (invalid) brand.critical else brand.surfacePrimaryTextSubdued,
                ),
            )
            Text(
                admissionAgeConfirmLabel(age, tickets),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.weight(1f).padding(vertical = Spacing.sm),
            )
        }
        InlineError(message)
    }
}
