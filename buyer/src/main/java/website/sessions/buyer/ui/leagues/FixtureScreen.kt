package website.sessions.buyer.ui.leagues

import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.buyer.ui.LocalBusiness
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonRemove
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.ConfirmationHost
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.InlineError
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.util.DateFormatters
import website.sessions.buyer.data.FixtureCardCenter
import website.sessions.buyer.data.FixtureDetail
import website.sessions.buyer.data.FixtureLineup
import website.sessions.buyer.data.LineupPlayer
import website.sessions.buyer.data.FixtureOutcome
import website.sessions.buyer.data.ForfeitSide
import website.sessions.buyer.data.ScoreSheet
import website.sessions.buyer.data.ScoreSheetRules
import website.sessions.buyer.data.ScoreSheetShape
import website.sessions.buyer.data.ScoreSide
import website.sessions.buyer.data.SubstituteRoom
import website.sessions.core.model.Id
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel

/**
 * One fixture: the sides, when and where, the result, and reporting it for a
 * captain of either side — the web's account fixture page.
 */
@Composable
fun FixtureScreen(fixtureId: String, navController: NavController) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { FixtureViewModel(container.leagues) }
    val state by vm.state.collectAsState()
    var reporting by remember { mutableStateOf(false) }
    var disputing by remember { mutableStateOf(false) }
    var addingTo by remember { mutableStateOf<FixtureLineup?>(null) }
    var removing by remember { mutableStateOf<LineupPlayer?>(null) }
    // The side whose lineup sheet is up, by team: the sheet reads the side
    // from the loaded detail, so it follows every update.
    var showingLineupOf by remember { mutableStateOf<Id?>(null) }
    val confirm = rememberConfirmationState()
    val working by vm.working.collectAsState()
    val feedback by vm.feedback.collectAsState()
    val formatters = remember(chrome?.timezone) { DateFormatters(chrome?.timezone) }

    LaunchedEffect(fixtureId) { vm.load(fixtureId) }

    val loadedTitle = state.valueOrNull?.fixture?.let { fixtureTitle(it) }
    ScreenScaffold(title = loadedTitle ?: stringResource(R.string.leagues_fixture_untitled), onBack = { navController.popBackStack() }) { padding ->
        LoadStateContent(
            state,
            onRetry = { vm.load(fixtureId) },
            skeleton = { FixtureSkeleton() },
            modifier = Modifier.padding(padding),
        ) { detail ->
            val fixture = detail.fixture
            Column {
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    item {
                        // The match card, as this fixture's headline: home on
                        // the left, away on the right, the score (or the start
                        // time) between them, the set chips beneath. Each side
                        // the viewer may see the lineup of opens a menu from
                        // its badge and name (a small "…" on the badge says
                        // so): its team, and adding a substitute where they may.
                        FixtureMatchCard(
                            fixture,
                            formatters,
                            menus = teamMenus(
                                detail,
                                working,
                                onViewTeam = { showingLineupOf = it.teamId },
                                onAddSubstitute = {
                                    vm.clearActionError()
                                    addingTo = it
                                },
                            ),
                        )
                    }
                    // Where, and the league. The date too, unless the match
                    // card already says when it starts.
                    val showsDate = fixture.startAt != null && !FixtureCardCenter.of(fixture).showsStart
                    val where = LeagueFixtureLabel.where(fixture.locationName, fixture.name)
                    if (showsDate || where != null || detail.leagueName != null) item {
                        SessionsCard(Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                fixture.startAt?.takeIf { showsDate }?.let {
                                    Text(formatters.longDateTime(it, fixture.endAt), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
                                }
                                where?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
                                detail.locationAddress?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                                detail.leagueName?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                            }
                        }
                    }
                    // The set chips under the card already say each set's score;
                    // the table is for the scores they don't show (periods).
                    if (detail.rows.size > 1 && (fixture.outcome as? FixtureOutcome.Final)?.sets.isNullOrEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                SectionHeader(stringResource(R.string.leagues_fixture_breakdown))
                                SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                                    Column {
                                        detail.rows.forEachIndexed { index, (home, away) ->
                                            key(index) {
                                                if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                                                Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
                                                    Text(rowLabel(index, detail.rules), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
                                                    Text("$home – $away", style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (detail.isDisputed) {
                        item(key = "disputed") { DisputedNotice(detail.disputeReason) }
                    }
                    detail.lineups.firstNotNullOfOrNull { it.viewerPlayer }?.takeIf { it.canRespond }?.let { viewer ->
                        item(key = "answer") {
                            FixtureAnswerCard(viewer, working) { answer -> vm.respond(viewer, answer) }
                        }
                    }
                }
                if (detail.viewerCanReport || detail.canDispute) {
                    Column(
                        Modifier.background(brand.surfacePrimaryBackground).padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        if (detail.viewerCanReport) {
                            SessionsButton(
                                stringResource(if (detail.hasResult) R.string.leagues_report_update else R.string.leagues_report_title),
                                onClick = { reporting = true },
                                variant = if (detail.hasResult) ButtonVariant.Secondary else ButtonVariant.Primary,
                            )
                        }
                        if (detail.canDispute) {
                            SessionsButton(
                                stringResource(R.string.leagues_dispute_action),
                                onClick = {
                                    vm.clearActionError()
                                    disputing = true
                                },
                                variant = ButtonVariant.Secondary,
                            )
                        }
                    }
                }
            }
            if (reporting) {
                ReportResultSheet(vm, detail, onDismiss = { reporting = false })
            }
            if (disputing) {
                DisputeResultSheet(vm, detail, onDismiss = { disputing = false })
            }
            showingLineupOf?.let { teamId ->
                detail.lineups.firstOrNull { it.teamId == teamId }?.let { lineup ->
                    FixtureLineupSheet(
                        detail = detail,
                        lineup = lineup,
                        working = working,
                        onAnswer = { player, answer -> vm.respond(player, answer) },
                        onAddSubstitute = {
                            vm.clearActionError()
                            addingTo = lineup
                        },
                        onRemoveSubstitute = { removing = it },
                        onViewTeamPage = {
                            showingLineupOf = null
                            navController.navigate(LeagueRoutes.team(teamId))
                        },
                        onDismiss = { showingLineupOf = null },
                    )
                }
            }
            addingTo?.let { lineup ->
                AddSubstituteSheet(vm, detail, lineup, onDismiss = { addingTo = null })
            }
            // "Remove substitute" asks first through the shared confirmation,
            // which reports the outcome.
            removing?.let { player ->
                val request = ConfirmationRequest(
                    title = stringResource(R.string.leagues_substitute_remove_heading, player.name),
                    message = stringResource(R.string.leagues_substitute_remove_body),
                    confirmLabel = stringResource(R.string.leagues_substitute_remove),
                    successMessage = stringResource(R.string.leagues_substitute_removed, player.name),
                    failureMessage = stringResource(R.string.leagues_substitute_remove_failed),
                    illustration = ConfirmIllustrationKind.Remove,
                ) { vm.removeSubstitute(player) }
                LaunchedEffect(player) {
                    removing = null
                    confirm.request(request)
                }
            }
            ConfirmationHost(confirm)
            LeaguesToastHost(feedback, onDismiss = { vm.clearFeedback() })
        }
    }
}

/**
 * A menu for each side with a lineup the viewer may see: "View team" (the team
 * sheet) always, then "Add a substitute" where the lineup's own footer offers
 * it. A side without one stays plain.
 */
private fun teamMenus(
    detail: FixtureDetail,
    working: Boolean,
    onViewTeam: (FixtureLineup) -> Unit,
    onAddSubstitute: (FixtureLineup) -> Unit,
): Map<ScoreSide, FixtureTeamMenu> = ScoreSide.entries.mapNotNull { side ->
    val lineup = detail.lineupFor(side) ?: return@mapNotNull null
    val canAdd = lineup.viewerCanEdit && detail.substituteRoom(lineup) == SubstituteRoom.Open && !working
    side to FixtureTeamMenu(
        onViewTeam = { onViewTeam(lineup) },
        onAddSubstitute = if (canAdd) ({ onAddSubstitute(lineup) }) else null,
    )
}.toMap()

@Composable
private fun rowLabel(index: Int, rules: ScoreSheetRules): String {
    if (rules.shape == ScoreSheetShape.Single) return stringResource(R.string.leagues_score_row_final)
    val number = index + 1
    return when (rules.periodKind) {
        "quarter" -> stringResource(R.string.leagues_score_row_quarter, number)
        "half" -> stringResource(R.string.leagues_score_row_half, number)
        "period" -> stringResource(R.string.leagues_score_row_period, number)
        "round" -> stringResource(R.string.leagues_score_row_round, number)
        else -> stringResource(R.string.leagues_score_row_set, number)
    }
}

/** The fixture page's loading state: the match card and the where card, as placeholders. */
@Composable
private fun FixtureSkeleton() {
    Column(
        Modifier.fillMaxWidth().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        FixtureMatchCardSkeleton()
        SessionsCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SkeletonText(14, SessionsType.rowSubtitle)
                SkeletonText(20, SessionsType.caption)
                SkeletonText(12, SessionsType.caption)
            }
        }
    }
}

private enum class ReportChoice { Played, Forfeit, Postponed }

/** Played / forfeited / postponed, then the score grid — the web's report sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportResultSheet(vm: FixtureViewModel, detail: FixtureDetail, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val working by vm.working.collectAsState()
    val error by vm.actionError.collectAsState()
    var choice by remember { mutableStateOf(ReportChoice.Played) }
    var sheet by remember { mutableStateOf(ScoreSheet(detail.rules)) }
    var forfeit by remember { mutableStateOf<ForfeitSide?>(null) }
    val home = detail.fixture.homeName ?: stringResource(R.string.leagues_fixture_home)
    val away = detail.fixture.awayName ?: stringResource(R.string.leagues_fixture_away)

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
            // Headed by the button that opened it: Report result, or Update result once there is one.
            Text(
                stringResource(if (detail.hasResult) R.string.leagues_report_update else R.string.leagues_report_title),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
            )
            Column {
                RadioRow(stringResource(R.string.leagues_report_played), choice == ReportChoice.Played) { choice = ReportChoice.Played }
                RadioRow(stringResource(R.string.leagues_report_forfeit), choice == ReportChoice.Forfeit) { choice = ReportChoice.Forfeit }
                RadioRow(
                    stringResource(if (detail.isPostponed) R.string.leagues_report_unpostpone else R.string.leagues_report_postponed),
                    choice == ReportChoice.Postponed,
                ) {
                    choice = ReportChoice.Postponed
                }
            }

            AnimatedContent(targetState = choice, label = "report-choice") { shown ->
                when (shown) {
                    ReportChoice.Played -> ScoreGrid(sheet, detail.rules, home, away) { sheet = it }
                    ReportChoice.Forfeit -> Column {
                        Text(stringResource(R.string.leagues_report_who_forfeited), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                        RadioRow(stringResource(R.string.leagues_report_side_forfeited, home), forfeit == ForfeitSide.Home) { forfeit = ForfeitSide.Home }
                        RadioRow(stringResource(R.string.leagues_report_side_forfeited, away), forfeit == ForfeitSide.Away) { forfeit = ForfeitSide.Away }
                        RadioRow(stringResource(R.string.leagues_report_both_forfeited), forfeit == ForfeitSide.Both) { forfeit = ForfeitSide.Both }
                    }
                    ReportChoice.Postponed -> Text(
                        stringResource(if (detail.isPostponed) R.string.leagues_report_unpostpone_help else R.string.leagues_report_postponed_help),
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
            }

            InlineError(error?.resolve())

            SessionsButton(
                text = stringResource(R.string.leagues_report_save),
                loading = working,
                enabled = when (choice) {
                    ReportChoice.Played -> sheet.isReady
                    ReportChoice.Forfeit -> forfeit != null
                    ReportChoice.Postponed -> true
                },
                onClick = {
                    when (choice) {
                        ReportChoice.Played -> vm.reportScore(sheet, onDismiss)
                        ReportChoice.Forfeit -> forfeit?.let { vm.reportForfeit(it, onDismiss) }
                        ReportChoice.Postponed -> vm.setPostponed(!detail.isPostponed, onDismiss)
                    }
                },
            )
        }
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect).padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect, colors = RadioButtonDefaults.colors(selectedColor = brand.accent))
        Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
    }
}

/**
 * The rows a captain types a result into — one per set or period, a column per
 * side — shared by the report sheet and the dispute sheet. Seeded with a
 * recorded result (a dispute), a changed cell shows the recorded number struck
 * through under the new one, the web grid's diff.
 */
@Composable
internal fun ScoreGrid(sheet: ScoreSheet, rules: ScoreSheetRules, home: String, away: String, onChange: (ScoreSheet) -> Unit) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics {}) {
            Spacer(Modifier.weight(1f))
            listOf(home, away).forEach {
                Text(it, style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold), color = brand.surfacePrimaryTextSubdued,
                    maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.width(96.dp))
            }
        }
        sheet.rows.forEachIndexed { index, row ->
            key(index) {
                val label = rowLabel(index, rules)
                Row(verticalAlignment = Alignment.Top) {
                    Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f).padding(top = Spacing.md))
                    ScoreField(row.home, "$label, $home", sheet.recorded(index, ScoreSide.Home)) { onChange(sheet.update(index, ScoreSide.Home, it)) }
                    ScoreField(row.away, "$label, $away", sheet.recorded(index, ScoreSide.Away)) { onChange(sheet.update(index, ScoreSide.Away, it)) }
                }
            }
        }
        if (sheet.canChangeRowCount) {
            Row {
                TextButton(onClick = { onChange(sheet.addRow()) }) { Text(stringResource(R.string.leagues_score_add_row), color = brand.accentText) }
                if (sheet.rows.size > 1) {
                    TextButton(onClick = { onChange(sheet.removeRow(sheet.rows.lastIndex)) }) { Text(stringResource(R.string.leagues_score_remove_row), color = brand.critical) }
                }
            }
        }
        if (sheet.shape != ScoreSheetShape.Single) {
            val (h, a) = sheet.totals
            Text(stringResource(R.string.leagues_score_totals, h, a), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

@Composable
private fun ScoreField(value: String, label: String, recorded: String?, onChange: (String) -> Unit) {
    val brand = LocalBrandTheme.current
    val recordedLabel = recorded?.let { stringResource(R.string.community_dispute_recorded_value, it) }
    // A tapped cell selects its number, so typing replaces it (the web cell's
    // `select()`): correcting "25" to "23" must not give "2523".
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    Column(Modifier.width(96.dp).padding(horizontal = Spacing.xs), horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = field,
            onValueChange = {
                field = it
                if (it.text != value) onChange(it.text)
            },
            shape = brandFieldShape(),
            singleLine = true,
            textStyle = SessionsType.numberMedium.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = if (recorded != null) {
                OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = brand.accent.copy(alpha = 0.12f),
                    focusedContainerColor = brand.accent.copy(alpha = 0.12f),
                )
            } else OutlinedTextFieldDefaults.colors(),
            modifier = Modifier.fillMaxWidth().onFocusChanged { state ->
                if (state.isFocused) field = field.copy(selection = TextRange(0, field.text.length))
            }.semantics {
                contentDescription = label
                if (recordedLabel != null) stateDescription = recordedLabel
            },
        )
        if (recorded != null) {
            Text(
                recorded,
                style = SessionsType.caption.copy(textDecoration = TextDecoration.LineThrough),
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}
