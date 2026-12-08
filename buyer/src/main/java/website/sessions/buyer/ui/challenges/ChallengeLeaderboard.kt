package website.sessions.buyer.ui.challenges

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.ChallengeBoardEntry
import website.sessions.buyer.data.ChallengeDetail
import website.sessions.buyer.data.ChallengeViewerEntry
import website.sessions.buyer.data.ChallengeViewerRegistration
import website.sessions.buyer.data.withoutViewer
import website.sessions.core.vocabulary.vocabularyText

/**
 * The challenge's board, as the web's details page draws it: the viewer's own
 * row pinned above with a "You" chip, then everyone else ranked — tied
 * continuation rows in a hollow disc, the podium on an accent tint, first
 * place in the leader's colours. Only rendered when the board is on show.
 */
@Composable
fun ChallengeLeaderboardSection(
    challenge: ChallengeDetail,
    registration: ChallengeViewerRegistration?,
    appearance: ChallengeAppearance,
) {
    val pinned = registration?.entry
    val entries = challenge.leaderboard.withoutViewer(pinned)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(stringResource(R.string.challenges_leaderboard_heading))
        if (pinned != null) {
            ChallengeSelfCard(
                entry = pinned,
                completed = registration.completed,
                goal = challenge.sessionCount,
                appearance = appearance,
            )
        }
        if (entries.isNotEmpty()) {
            ChallengeBoard(entries, appearance)
        } else if (pinned == null) {
            ChallengeBoardEmpty()
        }
    }
}

@Composable
private fun ChallengeBoard(entries: List<ChallengeBoardEntry>, appearance: ChallengeAppearance) {
    val brand = LocalBrandTheme.current
    SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
        Column {
            entries.forEachIndexed { index, entry ->
                val startsGroup = index == 0 || entry.rank != entries[index - 1].rank
                val style = when {
                    !startsGroup -> RankStyle.Tie
                    entry.rank <= 3 -> RankStyle.Highlight
                    else -> RankStyle.Plain
                }
                val name = if (entry.anonymous) stringResource(R.string.challenges_leaderboard_anonymous) else entry.displayName
                val completeLabel = stringResource(R.string.challenges_leaderboard_complete)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm + 2.dp)
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    ChallengeRankDisc(entry.rank, style, appearance)
                    Column(Modifier.weight(1f)) {
                        Text(
                            name,
                            style = SessionsType.rowTitle,
                            color = brand.surfacePrimaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            vocabularyText().challengeLeaderboardCount(entry.completedSessionCount),
                            style = SessionsType.caption,
                            color = brand.surfacePrimaryTextSubdued,
                        )
                    }
                    if (entry.completed) {
                        Box(
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(appearance.finished.base),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = completeLabel,
                                tint = appearance.finished.on,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                if (index < entries.size - 1) {
                    // Inset to start at the name, so a tie's rank column reads as one group.
                    HorizontalDivider(
                        modifier = Modifier.padding(start = Spacing.md + 32.dp + Spacing.md),
                        color = brand.surfacePrimaryBorder.copy(alpha = 0.6f),
                        thickness = 0.5.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChallengeBoardEmpty() {
    val brand = LocalBrandTheme.current
    SessionsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = brand.accentText)
            Text(
                vocabularyText().challengeLeaderboardEmpty,
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
                textAlign = TextAlign.Center,
            )
        }
    }
}

enum class RankStyle { Plain, Highlight, Tie }

@Composable
fun ChallengeRankDisc(rank: Int, style: RankStyle, appearance: ChallengeAppearance, size: Dp = 32.dp) {
    val brand = LocalBrandTheme.current
    val accent = appearance.accent ?: brand.accent
    val leader = if (rank == 1 && style == RankStyle.Highlight) appearance.leader else null
    val base = Modifier.size(size).clip(CircleShape)
    val modifier = when {
        style == RankStyle.Tie -> base.border(BorderStroke(1.dp, brand.surfacePrimaryText.copy(alpha = 0.12f)), CircleShape)
        style == RankStyle.Plain -> base.background(brand.surfacePrimaryText.copy(alpha = 0.06f))
        leader != null -> base.background(Brush.linearGradient(listOf(leader.base, leader.secondary)))
        else -> base.background(accent.copy(alpha = 0.22f))
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            "$rank",
            fontSize = (size.value * 0.42f).sp,
            fontWeight = if (style == RankStyle.Tie) FontWeight.Medium else FontWeight.SemiBold,
            color = leader?.on ?: if (style == RankStyle.Tie) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
        )
    }
}

/** The finisher's medal, minted in the finish's material, carrying their rank. */
@Composable
fun ChallengeMedallion(material: ChallengeAppearance.Material, rank: Int?, size: Dp = 44.dp) {
    Box(
        Modifier
            .size(size)
            .shadow(size / 10, CircleShape, ambientColor = material.base, spotColor = material.base)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(material.base, material.secondary)))
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(size * 0.08f)
                .border(BorderStroke((size.value / 22f).coerceAtLeast(1f).dp, Color.White.copy(alpha = 0.45f)), CircleShape),
        )
        if (rank != null) {
            Text("$rank", fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Bold, color = material.on)
        } else {
            Icon(Icons.Filled.Star, contentDescription = null, tint = material.on, modifier = Modifier.size(size * 0.4f))
        }
    }
}

/**
 * The viewer's own row, pinned above the board: minted in the finished (or
 * winning) material once they've finished, the accent while climbing.
 */
@Composable
private fun ChallengeSelfCard(
    entry: ChallengeViewerEntry,
    completed: Boolean,
    goal: Int,
    appearance: ChallengeAppearance,
) {
    val brand = LocalBrandTheme.current
    val accent = appearance.accent ?: brand.accent
    val material = appearance.finish(entry.won)
    val tint = if (completed) material.base else accent
    val name = if (entry.anonymous) stringResource(R.string.challenges_leaderboard_anonymous) else entry.displayName
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(brand.radii.cardShape)
            .background(
                Brush.horizontalGradient(
                    listOf(tint.copy(alpha = 0.16f), tint.copy(alpha = 0.04f), brand.surfacePrimaryBackground),
                ),
            )
            .border(BorderStroke(1.dp, tint.copy(alpha = 0.4f)), brand.radii.cardShape)
            .padding(Spacing.md)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (completed) {
            ChallengeMedallion(material, entry.rank)
        } else {
            val leader = if (entry.rank == 1) appearance.leader else null
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(leader?.base ?: accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("${entry.rank}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = leader?.on ?: accent)
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    stringResource(R.string.challenges_leaderboard_you),
                    style = SessionsType.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier
                        .clip(brand.radii.roundShape)
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = Spacing.sm, vertical = 2.dp),
                )
            }
            if (goal > 0) {
                Text(
                    if (completed) {
                        vocabularyText().challengeSelfCardDetail(minOf(entry.completedSessionCount, goal), goal)
                    } else {
                        vocabularyText().challengeSelfCardProgress(entry.completedSessionCount, goal)
                    },
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
        }
    }
}

/** Hands a minted achievement link to the system share sheet. */
fun shareAchievementLink(context: Context, url: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(send, null))
}
