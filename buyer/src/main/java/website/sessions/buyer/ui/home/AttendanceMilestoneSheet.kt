package website.sessions.buyer.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.data.AttendanceGoal
import website.sessions.buyer.data.GoalCadence
import website.sessions.buyer.data.HomeAccountMilestone
import website.sessions.buyer.data.SessionMilestones
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationSheet
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape

/**
 * Where the account card's attendance-milestone (or goal) tile leads: the
 * buyer's count here, large in a ring toward the next milestone (with "N to
 * go" and the next milestone under it), the ladder of milestones with the
 * ones they have reached filled in, then the way forward — book the next
 * session — and their own goal, set or updated here ([AttendanceGoalSheet]).
 * A challenge's tile opens the challenge instead; the lifetime count has no
 * page of its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AttendanceMilestoneSheet(
    milestone: HomeAccountMilestone,
    /** Their goal here, or null before they set one. */
    goal: AttendanceGoal?,
    /** Saves (or, with null, removes) their goal; null where it can't be kept. */
    onSaveGoal: ((AttendanceGoal?) -> Unit)?,
    onBookNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var editsGoal by remember { mutableStateOf(false) }
    if (editsGoal && onSaveGoal != null) {
        AttendanceGoalSheet(goal = goal, onSave = onSaveGoal, onDismiss = { editsGoal = false })
    }
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xl)
                .padding(bottom = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Text(
                stringResource(R.string.milestone_title),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            MilestoneRing(milestone)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    if (milestone.complete) {
                        stringResource(R.string.home_account_goal_met)
                    } else {
                        pluralStringResource(R.plurals.home_account_to_go, milestone.toGo, milestone.toGo)
                    },
                    style = SessionsType.heroTitle,
                    color = brand.surfacePrimaryText,
                    textAlign = TextAlign.Center,
                )
                // Under way, "4 to go" and the ringed step on the ladder already
                // name the next milestone; met, the one after it (nothing past
                // the top of the ladder).
                val next = if (milestone.complete) SessionMilestones.firstOrNull { it > milestone.done } else null
                if (next != null) {
                    Text(
                        stringResource(R.string.milestone_next_at, next),
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            MilestoneLadder(milestone)
            SessionsButton(
                text = stringResource(R.string.milestone_book_next),
                onClick = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        onDismiss()
                        onBookNext()
                    }
                },
            )
            if (onSaveGoal != null) {
                SessionsButton(
                    text = stringResource(if (goal == null) R.string.home_account_goal_set else R.string.home_account_goal_update),
                    onClick = { editsGoal = true },
                    variant = ButtonVariant.Secondary,
                )
            }
        }
    }
}

/**
 * Their goal, composed in place: how many places, a week or a month, Save —
 * and Remove goal (asked first) once they have one. The web account page's
 * goal sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttendanceGoalSheet(
    goal: AttendanceGoal?,
    onSave: (AttendanceGoal?) -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var count by remember { mutableIntStateOf(goal?.count ?: AttendanceGoal.DEFAULT_COUNT) }
    var cadence by remember { mutableStateOf(goal?.cadence ?: GoalCadence.Week) }
    var confirmsRemove by remember { mutableStateOf(false) }
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    if (confirmsRemove) {
        ConfirmationSheet(
            illustration = ConfirmIllustrationKind.Remove,
            title = stringResource(R.string.home_account_goal_remove),
            message = stringResource(R.string.home_account_goal_remove_body),
            confirmLabel = stringResource(R.string.home_account_goal_remove),
            onConfirm = {
                confirmsRemove = false
                onSave(null)
                close()
            },
            onDismiss = { confirmsRemove = false },
        )
    }
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                stringResource(if (goal == null) R.string.home_account_goal_set else R.string.home_account_goal_update),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            // The count, nudged more than typed.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_account_goal_label),
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.weight(1f),
                )
                OutlinedIconButton(
                    onClick = { count = (count - 1).coerceAtLeast(1) },
                    enabled = count > 1,
                ) { Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.home_account_goal_fewer)) }
                Text(
                    count.toString(),
                    style = SessionsType.numberLarge,
                    color = brand.surfacePrimaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 48.dp),
                )
                OutlinedIconButton(
                    onClick = { count = (count + 1).coerceAtMost(AttendanceGoal.MAX_COUNT) },
                    enabled = count < AttendanceGoal.MAX_COUNT,
                ) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.home_account_goal_more)) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(stringResource(R.string.home_account_goal_period), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    GoalCadence.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = cadence == option,
                            onClick = { cadence = option },
                            shape = SegmentedButtonDefaults.itemShape(index, GoalCadence.entries.size),
                        ) {
                            Text(
                                stringResource(
                                    if (option == GoalCadence.Month) R.string.home_account_goal_monthly else R.string.home_account_goal_weekly,
                                ),
                            )
                        }
                    }
                }
            }
            SessionsButton(
                text = stringResource(R.string.home_account_goal_save),
                onClick = {
                    onSave(AttendanceGoal(count, cadence))
                    close()
                },
            )
            if (goal != null) {
                SessionsButton(
                    text = stringResource(R.string.home_account_goal_remove),
                    onClick = { confirmsRemove = true },
                    variant = ButtonVariant.Secondary,
                )
            }
        }
    }
}

@Composable
private fun MilestoneRing(milestone: HomeAccountMilestone) {
    val brand = LocalBrandTheme.current
    val progress = stringResource(R.string.home_account_progress, milestone.shown, milestone.target)
    Box(
        Modifier.size(148.dp).semantics { contentDescription = progress },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(brand.accent.copy(alpha = 0.16f), -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(brand.accent, -90f, 360f * milestone.fraction, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                milestone.done.toString(),
                style = SessionsType.numberLarge.copy(fontSize = 48.sp, fontWeight = FontWeight.Bold),
                color = brand.surfacePrimaryText,
            )
            Text(stringResource(R.string.milestone_attended), style = SessionsType.captionStrong, color = brand.accentText)
        }
    }
}

/**
 * The milestones as a row of steps, up to two past the next one: reached
 * ones filled, the next one ringed in the accent, the ones after it quiet.
 */
@Composable
private fun MilestoneLadder(milestone: HomeAccountMilestone) {
    val brand = LocalBrandTheme.current
    val nextIndex = SessionMilestones.indexOfFirst { it > milestone.done }.let { if (it == -1) SessionMilestones.lastIndex else it }
    val ladder = SessionMilestones.take(minOf(SessionMilestones.size, nextIndex + 3)).takeLast(6)
    val reachedLabel = stringResource(R.string.milestone_reached)
    Row(
        Modifier
            .fillMaxWidth()
            .background(brand.surfacePrimaryText.copy(alpha = 0.04f), brand.radii.cardShape)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ladder.forEachIndexed { index, step ->
            val reached = step <= milestone.done
            val isNext = !reached && step == milestone.target
            if (index > 0) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(2.dp)
                        .background(if (reached) brand.accent else brand.surfacePrimaryText.copy(alpha = 0.12f)),
                )
            }
            Box(
                Modifier
                    .size(40.dp)
                    .background(if (reached) brand.accent else brand.surfacePrimaryBackground, CircleShape)
                    .then(
                        if (reached) {
                            Modifier
                        } else {
                            Modifier.border(
                                if (isNext) 2.dp else 1.dp,
                                if (isNext) brand.accent else brand.surfacePrimaryText.copy(alpha = 0.16f),
                                CircleShape,
                            )
                        },
                    )
                    .semantics { contentDescription = if (reached) "$step, $reachedLabel" else "$step" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    step.toString(),
                    style = SessionsType.captionStrong,
                    color = when {
                        reached -> brand.accentOn
                        isNext -> brand.accentText
                        else -> brand.surfacePrimaryTextSubdued
                    },
                )
            }
        }
    }
}
