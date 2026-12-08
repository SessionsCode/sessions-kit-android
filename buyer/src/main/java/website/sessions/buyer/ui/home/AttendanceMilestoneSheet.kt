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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import website.sessions.buyer.data.HomeAccountMilestone
import website.sessions.buyer.data.SessionMilestones
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape

/**
 * Where the account card's attendance-milestone tile leads: the buyer's count
 * here, large in a ring toward the next milestone (with "N to go" and the next
 * milestone under it), the ladder of milestones
 * with the ones they have reached filled in, and one way forward — book the
 * next session. A challenge's tile opens the challenge instead; the lifetime
 * count has no page of its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AttendanceMilestoneSheet(
    milestone: HomeAccountMilestone,
    onBookNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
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
