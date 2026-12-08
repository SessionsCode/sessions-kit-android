package website.sessions.buyer.ui.leagues

import website.sessions.core.design.SessionsModalBottomSheet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.key
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import website.sessions.buyer.data.ScoreSheet
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.EmptyState
import website.sessions.core.design.InlineError
import website.sessions.core.design.Avatar
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Pill
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.buyer.data.AnswerGroup
import website.sessions.buyer.data.AttendanceKind
import website.sessions.buyer.data.FixtureAnswer
import website.sessions.buyer.data.FixtureDetail
import website.sessions.buyer.data.FixtureLineup
import website.sessions.buyer.data.LineupPlayer
import website.sessions.buyer.data.SubstitutePolicy
import website.sessions.buyer.data.SubstituteRoom
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/*
 * The fixture's lineup — the viewer's own answer, each side and what it has
 * said, a captain answering for teammates and managing substitutes — and the
 * captain's dispute. The Kotlin twin of the iOS `FixtureLineupViews.swift`.
 */

/** "Your answer for this game": playing / absent / unsure. Intent only. */
@Composable
internal fun FixtureAnswerCard(player: LineupPlayer, working: Boolean, onAnswer: (FixtureAnswer) -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(stringResource(R.string.leagues_answer_question), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            // Equal-height chips: a longer French or Spanish label wraps
            // rather than clipping, and every chip keeps a 48dp target.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FixtureAnswer.entries.forEach { answer ->
                    val selected = player.answer == answer
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .semantics { this.selected = selected }
                            .background(
                                if (selected) brand.accent else brand.accent.copy(alpha = 0.1f),
                                brand.radii.buttonShape,
                            )
                            .clickable(enabled = !working && !selected, role = Role.RadioButton) { onAnswer(answer) }
                            .padding(horizontal = Spacing.xs, vertical = Spacing.sm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(answer.labelRes()),
                            style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) brand.accentOn else brand.accent,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (player.relayed) {
                Text(stringResource(R.string.leagues_answer_relayed), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
        }
    }
}

/**
 * One side: each player and what they said, and a captain's controls. Where
 * the viewer may read the answers (their own side, or staff) the players are
 * grouped under Playing, Unsure, Not playing and No answer, each with its
 * count, and the groups stand in for the attendance line; a side whose
 * answers stay private is a plain list under that line.
 */
@Composable
internal fun FixtureLineupSection(
    detail: FixtureDetail,
    lineup: FixtureLineup,
    working: Boolean,
    onAnswer: (LineupPlayer, FixtureAnswer) -> Unit,
    onAddSubstitute: () -> Unit,
    onRemoveSubstitute: (LineupPlayer) -> Unit,
    /** "Lineup · <Team>" over the counts. Off in the team sheet, whose title is the team. */
    showsHeading: Boolean = true,
) {
    val brand = LocalBrandTheme.current
    val grouped = lineup.showsAnswers && lineup.players.isNotEmpty()
    val summary = if (grouped) null else lineupSummary(lineup)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (showsHeading || summary != null) {
            Column {
                if (showsHeading) {
                    Text(stringResource(R.string.leagues_lineup_heading, lineup.teamName), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                }
                summary?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
            }
        }
        if (lineup.players.isEmpty()) {
            // A designed empty state: what fills the lineup, and — for a
            // captain — the way to add someone, under it.
            if (lineup.viewerIsMember) {
                EmptyState(
                    title = stringResource(R.string.leagues_lineup_empty_title),
                    icon = Icons.Outlined.Groups,
                    message = stringResource(R.string.leagues_lineup_empty_message),
                    compact = true,
                )
                if (lineup.viewerCanEdit) SubstituteFooter(detail, lineup, working, onAddSubstitute)
            } else {
                EmptyState(
                    title = stringResource(R.string.leagues_lineup_other_team),
                    icon = Icons.Outlined.Lock,
                    compact = true,
                )
            }
            return@Column
        }
        if (grouped) {
            AnswerGroups(detail, lineup, working, onAnswer, onAddSubstitute, onRemoveSubstitute)
            return@Column
        }
        SessionsCard(Modifier.fillMaxWidth().animateContentSize(), padding = 0.dp) {
            Column {
                lineup.players.forEachIndexed { index, player ->
                    if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                    LineupRow(lineup, player, working, onAnswer, onRemoveSubstitute)
                }
                if (lineup.viewerCanEdit) {
                    HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                    SubstituteFooter(detail, lineup, working, onAddSubstitute)
                }
            }
        }
    }
}

/**
 * The answer groups in order, each a small header with its count over its own
 * card; a captain's footer in a card of its own under them.
 */
@Composable
private fun AnswerGroups(
    detail: FixtureDetail,
    lineup: FixtureLineup,
    working: Boolean,
    onAnswer: (LineupPlayer, FixtureAnswer) -> Unit,
    onAddSubstitute: () -> Unit,
    onRemoveSubstitute: (LineupPlayer) -> Unit,
) {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        lineup.answerGroups.forEach { (group, players) ->
            key(group) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Row(
                        Modifier
                            .padding(horizontal = Spacing.xs)
                            .semantics(mergeDescendants = true) { heading() },
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(
                            stringResource(group.titleRes()),
                            style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                            color = brand.surfacePrimaryText,
                        )
                        Text("${players.size}", style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                    }
                    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                        Column {
                            players.forEachIndexed { index, player ->
                                key(player.bookingId) {
                                    if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                                    LineupRow(lineup, player, working, onAnswer, onRemoveSubstitute, showsAnswer = false)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (lineup.viewerCanEdit) {
            SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                SubstituteFooter(detail, lineup, working, onAddSubstitute)
            }
        }
    }
}

private fun AnswerGroup.titleRes(): Int = when (this) {
    AnswerGroup.Playing -> R.string.leagues_answer_playing
    AnswerGroup.Unsure -> R.string.leagues_answer_unsure
    AnswerGroup.NotPlaying -> R.string.leagues_lineup_group_not_playing
    AnswerGroup.NoAnswer -> R.string.leagues_answer_awaiting
}

/** "Add a substitute" for a captain where the rules leave room, else the rule that stops it. */
@Composable
private fun SubstituteFooter(detail: FixtureDetail, lineup: FixtureLineup, working: Boolean, onAddSubstitute: () -> Unit) {
    val brand = LocalBrandTheme.current
    when (val room = detail.substituteRoom(lineup)) {
        SubstituteRoom.Open -> TextButton(
            onClick = onAddSubstitute,
            enabled = !working,
            modifier = Modifier.padding(horizontal = Spacing.xs),
        ) { Text(stringResource(R.string.leagues_substitute_add), color = brand.accentText, style = SessionsType.rowTitle) }
        else -> Text(
            substituteRuleText(room),
            style = SessionsType.caption,
            color = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.padding(Spacing.md),
        )
    }
}

@Composable
private fun substituteRuleText(room: SubstituteRoom): String = when (room) {
    SubstituteRoom.NotAllowed -> stringResource(R.string.leagues_substitute_rule_not_allowed)
    is SubstituteRoom.PerGame -> stringResource(R.string.leagues_substitute_rule_per_game, room.max)
    SubstituteRoom.Open -> ""
}

/** The rules in one line under the add sheet's fields. */
@Composable
private fun substituteRules(policy: SubstitutePolicy?): String? {
    if (policy == null || !policy.allowed) return null
    val parts = listOfNotNull(
        policy.maxPerGame?.let { stringResource(R.string.leagues_substitute_rule_per_game, it) },
        policy.maxGamesPerPerson?.let { stringResource(R.string.leagues_substitute_rule_per_person, it) },
        if (!policy.allowOtherRosters) stringResource(R.string.leagues_substitute_rule_own_team_only) else null,
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun LineupRow(
    lineup: FixtureLineup,
    player: LineupPlayer,
    working: Boolean,
    onAnswer: (LineupPlayer, FixtureAnswer) -> Unit,
    onRemove: (LineupPlayer) -> Unit,
    /** Off in a grouped list, whose header says the answer. */
    showsAnswer: Boolean = true,
) {
    val brand = LocalBrandTheme.current
    val canRemove = lineup.viewerCanEdit && player.isSubstitute
    val answersForTeammate = player.canRespond && !player.isViewer
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (player.isSubdued) 0.6f else 1f)
            .padding(start = Spacing.md, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(imageUrl = player.photoUrl, initials = leagueInitials(player.name), diameter = 32.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(player.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (player.isViewer) Pill(stringResource(R.string.leagues_you), brand.surfacePrimaryTextSubdued)
                if (player.isSubstitute) Pill(stringResource(R.string.leagues_role_substitute), brand.surfacePrimaryTextSubdued)
                // The web's `info` absence tone: apart from the captain's tag, never an alarm.
                if (player.isOut) Pill(stringResource(absenceTagRes(player.absenceReason)), absenceTint())
            }
            player.expectedReturn?.let {
                Text(stringResource(R.string.leagues_availability_back_on, shortDate(it)), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
            if (!showsAnswer && player.relayed && player.answer != null) {
                Text(stringResource(R.string.leagues_answer_relayed), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
        }
        if (showsAnswer) AnswerBadge(player.answer)
        if (answersForTeammate || canRemove) {
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = !working) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.leagues_lineup_actions, player.name),
                        tint = brand.surfacePrimaryTextSubdued,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (answersForTeammate) {
                        FixtureAnswer.entries.forEach { answer ->
                            val current = player.answer == answer
                            // The current answer is marked by a check (and
                            // announced as selected), not by weight alone.
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(answer.labelRes()),
                                        fontWeight = if (current) FontWeight.SemiBold else null,
                                    )
                                },
                                trailingIcon = if (current) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentText) }
                                } else {
                                    null
                                },
                                modifier = Modifier.semantics { selected = current },
                                onClick = {
                                    menuOpen = false
                                    onAnswer(player, answer)
                                },
                            )
                        }
                    }
                    // The way out trails.
                    if (canRemove) {
                        if (answersForTeammate) HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.leagues_substitute_remove), color = brand.critical) },
                            onClick = {
                                menuOpen = false
                                onRemove(player)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnswerBadge(answer: FixtureAnswer?) {
    val tone = when (answer) {
        FixtureAnswer.Playing -> StatusTone.Positive
        FixtureAnswer.NotPlaying -> StatusTone.Critical
        FixtureAnswer.Unsure -> StatusTone.Warning
        null -> StatusTone.Neutral
    }
    StatusBadge(stringResource(answer?.labelRes() ?: R.string.leagues_answer_awaiting), tone)
}

/**
 * One side's team for this game in a sheet, from its "View team" on the
 * fixture's match card: the team's name as the title, its players with what
 * each has said (grouped by answer where the viewer may read them), a
 * captain's "Add a substitute" footer and each player's actions, and a link
 * through to the full team page. [lineup] is read from the screen's state on
 * every update, so an answer or a substitute shows at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FixtureLineupSheet(
    detail: FixtureDetail,
    lineup: FixtureLineup,
    working: Boolean,
    onAnswer: (LineupPlayer, FixtureAnswer) -> Unit,
    onAddSubstitute: () -> Unit,
    onRemoveSubstitute: (LineupPlayer) -> Unit,
    /** Leaves the sheet for the team's own page. */
    onViewTeamPage: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                lineup.teamName,
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            FixtureLineupSection(
                detail = detail,
                lineup = lineup,
                working = working,
                onAnswer = onAnswer,
                onAddSubstitute = onAddSubstitute,
                onRemoveSubstitute = onRemoveSubstitute,
                showsHeading = false,
            )
            onViewTeamPage?.let { TeamPageLink(it) }
        }
    }
}

/** "Team page", a quiet row at the sheet's foot through to the team's own page. */
@Composable
private fun TeamPageLink(onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Icon(Icons.Outlined.Groups, contentDescription = null, tint = brand.accentText)
            Text(stringResource(R.string.leagues_fixture_team_page), style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
        }
    }
}

/** A captain recording someone filling in: a name, and an optional email. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddSubstituteSheet(vm: FixtureViewModel, detail: FixtureDetail, lineup: FixtureLineup, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val working by vm.working.collectAsState()
    val error by vm.actionError.collectAsState()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column {
                Text(stringResource(R.string.leagues_substitute_add), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                Text(lineup.teamName, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.leagues_substitute_name)) },
                placeholder = { Text(stringResource(R.string.leagues_substitute_name_placeholder)) },
                singleLine = true,
                shape = brandFieldShape(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.leagues_substitute_email)) },
                supportingText = { Text(stringResource(R.string.leagues_substitute_email_help)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = brandFieldShape(),
                modifier = Modifier.fillMaxWidth(),
            )
            substituteRules(detail.substitutePolicy)?.let {
                Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
            InlineError(error?.resolve())
            SessionsButton(
                text = stringResource(R.string.leagues_substitute_submit),
                loading = working,
                enabled = name.isNotBlank(),
                onClick = { vm.addSubstitute(lineup, name, email, onDismiss) },
            )
        }
    }
}

/** Which kind of complaint a captain picked in [DisputeResultSheet]. */
private enum class DisputeChoice { Score, Other }

/** The server's free-text cap on `reason` (the web's `DISPUTE_REASON_MAX`). */
private const val DISPUTE_REASON_MAX = 5_000

/**
 * A captain contesting the recorded result, in the two shapes a complaint
 * takes — the web's `DisputeResultSheet`. "The score is wrong" leads and opens
 * the score grid prefilled with the result on the board; the corrected line
 * travels as `sets` and an optional note as `reason`. "Something else" is the
 * free-text path, and needs its reason. The sheet is the confirmation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DisputeResultSheet(vm: FixtureViewModel, detail: FixtureDetail, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val working by vm.working.collectAsState()
    val error by vm.actionError.collectAsState()
    var choice by remember { mutableStateOf<DisputeChoice?>(null) }
    var sheet by remember { mutableStateOf(ScoreSheet.seeded(detail.rules, detail.rows)) }
    var note by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val home = detail.fixture.homeName ?: stringResource(R.string.leagues_fixture_home)
    val away = detail.fixture.awayName ?: stringResource(R.string.leagues_fixture_away)
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                stringResource(R.string.leagues_dispute_heading),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            // Name the fixture: contesting a result is consequential enough to say which one.
            Text(stringResource(R.string.leagues_fixture_versus, home, away), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            Text(stringResource(R.string.leagues_dispute_body), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            Column(Modifier.selectableGroup()) {
                DisputeOption(
                    icon = Icons.Outlined.EmojiEvents,
                    title = stringResource(R.string.community_dispute_option_score),
                    detail = stringResource(
                        if (detail.rows.isEmpty()) R.string.community_dispute_detail_score_blank else R.string.community_dispute_detail_score,
                    ),
                    selected = choice == DisputeChoice.Score,
                ) {
                    choice = DisputeChoice.Score
                    vm.clearActionError()
                }
                DisputeOption(
                    icon = Icons.Outlined.Flag,
                    title = stringResource(R.string.community_dispute_option_other),
                    detail = stringResource(R.string.community_dispute_detail_other),
                    selected = choice == DisputeChoice.Other,
                ) {
                    choice = DisputeChoice.Other
                    vm.clearActionError()
                }
            }
            when (choice) {
                DisputeChoice.Score -> {
                    ScoreGrid(sheet, detail.rules, home, away) { sheet = it }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(DISPUTE_REASON_MAX) },
                        label = { Text(stringResource(R.string.community_dispute_note_label)) },
                        placeholder = { Text(stringResource(R.string.community_dispute_note_placeholder)) },
                        minLines = 2,
                        shape = brandFieldShape(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                DisputeChoice.Other -> OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it.take(DISPUTE_REASON_MAX)
                        if (it.isNotBlank()) vm.clearActionError()
                    },
                    label = { Text(stringResource(R.string.leagues_dispute_reason_label)) },
                    placeholder = { Text(stringResource(R.string.leagues_dispute_reason_placeholder)) },
                    minLines = 3,
                    shape = brandFieldShape(),
                    modifier = Modifier.fillMaxWidth(),
                )
                null -> Unit
            }
            InlineError(error?.resolve())
            SessionsButton(
                text = stringResource(R.string.leagues_dispute_submit),
                loading = working,
                enabled = choice != null,
                onClick = {
                    when (choice) {
                        DisputeChoice.Score -> vm.disputeScore(sheet, note, onDismiss)
                        DisputeChoice.Other -> vm.dispute(reason, onDismiss)
                        null -> Unit
                    }
                },
            )
        }
    }
}

/** One kind of complaint, as a row that selects — the web's resource list with its selected mark. */
@Composable
private fun DisputeOption(icon: ImageVector, title: String, detail: String, selected: Boolean, onSelect: () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 56.dp)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(icon, contentDescription = null, tint = brand.accentText)
        Column(Modifier.weight(1f)) {
            Text(title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            Text(detail, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        }
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentText)
    }
}

/** "Result disputed — the organizer is reviewing it", with the reason when there is one. */
@Composable
internal fun DisputedNotice(reason: String?) {
    val brand = LocalBrandTheme.current
    Text(
        if (reason != null) stringResource(R.string.leagues_dispute_under_review_with_reason, reason)
        else stringResource(R.string.leagues_dispute_under_review),
        style = SessionsType.rowSubtitle,
        color = brand.warning,
        textAlign = TextAlign.Start,
    )
}

// region Shared bits

internal fun leagueInitials(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }

internal fun absenceTagRes(reason: String?): Int = when (reason) {
    "injured" -> R.string.leagues_availability_tag_injured
    "away" -> R.string.leagues_availability_tag_away
    else -> R.string.leagues_availability_tag_out
}

/** The web's `info` tone for an absence — blue, apart from the captain's tag. */
@Composable
internal fun absenceTint() = androidx.compose.ui.graphics.Color(0xFF2F6FDE)

internal fun shortDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

// endregion

/** The attendance on one line, only the counts that aren't zero ("3 playing · 1 out · 2 to answer"), each in its own plural form; null with no one to count. */
@Composable
private fun lineupSummary(lineup: FixtureLineup): String? {
    val parts = lineup.attendance.map { (kind, count) ->
        val res = when (kind) {
            AttendanceKind.Playing -> R.plurals.leagues_lineup_playing
            AttendanceKind.Out -> R.plurals.leagues_lineup_out
            AttendanceKind.Unsure -> R.plurals.leagues_lineup_unsure
            AttendanceKind.ToAnswer -> R.plurals.leagues_lineup_awaiting
        }
        pluralStringResource(res, count, count)
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(stringResource(R.string.leagues_lineup_separator))
}
