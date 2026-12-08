package website.sessions.buyer.ui.challenges

import website.sessions.core.design.SessionsModalBottomSheet
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import website.sessions.core.design.InlineError
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.vocabulary.vocabularyText
import website.sessions.buyer.R
import website.sessions.buyer.data.ChallengeDetail
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Joining a challenge, confirmed — the web's `ChallengeJoinSheet`. Restates
 * what the challenge asks for (its description, goal and how many have signed
 * up), says how the member will appear on its board, and on an alias board asks
 * for the alias, with "Anonymous" — what the board lists a blank alias as — as
 * its placeholder. The twin of iOS `ChallengeJoinSheet`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChallengeJoinSheet(
    challenge: ChallengeDetail,
    timezone: String?,
    joining: Boolean,
    error: String?,
    onJoin: (alias: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val text = vocabularyText()
    var alias by rememberSaveable { mutableStateOf("") }
    val nameNote = challengeNameNote(challenge.showsLeaderboard, challenge.leaderboardNameDisplay)?.let { stringResource(it) }
    val submit = { if (!joining) onJoin(alias.trim().takeIf { it.isNotEmpty() }) }

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        // A join in flight holds the sheet: a swipe would hide it while it still answers.
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || !joining },
        ),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            // Headed by the button that opened it, with the challenge under it.
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.challenges_join_title),
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                Text(challenge.name, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
                shortWindow(challenge, timezone)?.let {
                    Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
            }
            challenge.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                Stat("${challenge.sessionCount}", text.challengeStatCaption)
                if (challenge.registrationCount > 0) {
                    Stat("${challenge.registrationCount}", stringResource(R.string.challenges_stat_participants))
                }
            }
            if (challenge.asksForAlias) {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text(stringResource(R.string.community_challenge_alias_label)) },
                    // What the board lists a blank alias as, in place of a note under the field (the web's).
                    placeholder = { Text(stringResource(R.string.challenges_leaderboard_anonymous)) },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = brandFieldShape(),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (nameNote != null) {
                Text(nameNote, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
            InlineError(error)
            SessionsButton(
                text = stringResource(R.string.community_challenge_join),
                loading = joining,
                onClick = submit,
            )
        }
    }
}

/**
 * How the member will be listed on the board — the web's `nameNoteFirst` /
 * `nameNoteFull`. None without a board, and none on an alias board: there the
 * alias field's "Anonymous" placeholder says how a blank alias is listed.
 */
@StringRes
internal fun challengeNameNote(showsLeaderboard: Boolean, leaderboardNameDisplay: String): Int? = when {
    !showsLeaderboard -> null
    leaderboardNameDisplay == "FULL_NAME" -> R.string.community_challenge_name_note_full
    leaderboardNameDisplay == "ALIAS" -> null
    else -> R.string.community_challenge_name_note_first
}

@Composable
private fun Stat(value: String, caption: String) {
    val brand = LocalBrandTheme.current
    Column(Modifier.clearAndSetSemantics { contentDescription = "$value $caption" }) {
        Text(value, style = SessionsType.numberMedium, color = brand.surfacePrimaryText)
        Text(caption, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
    }
}

/** "Oct 1 – Oct 31", the web sheet's subheading, in the business's zone. */
@Composable
private fun shortWindow(challenge: ChallengeDetail, timezone: String?): String? {
    val start = challenge.startAt ?: return null
    val end = challenge.endAt ?: return null
    val zone = timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val format = DateTimeFormatter.ofPattern("MMM d", locale)
    return "${format.format(start.atZone(zone))} – ${format.format(end.atZone(zone))}"
}
