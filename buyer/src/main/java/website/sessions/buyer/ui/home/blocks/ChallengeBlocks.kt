package website.sessions.buyer.ui.home.blocks

import website.sessions.core.util.localizedFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Pill
import website.sessions.core.design.ProgressRing
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.ChallengeLeaderboardBlockConfig
import website.sessions.buyer.data.ChallengeProgress
import website.sessions.buyer.data.ChallengesListBlockConfig
import website.sessions.buyer.data.HomeBlockChallenge
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import website.sessions.core.vocabulary.vocabularyText

// The challenges list and the challenge leaderboard. Both wear the challenge's
// own colours (falling back to the brand) and lead into the app's challenge
// screen, where a visitor signs in and joins.

/** The business's active public challenges as cards, each opening its challenge. */
@Composable
internal fun ChallengesListBlock(config: ChallengesListBlockConfig, context: HomeBlockContext, onOpenChallenge: (String) -> Unit) {
    if (config.items.isEmpty()) return
    val brand = LocalBrandTheme.current
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_challenges_title)))
        config.items.forEach { challenge ->
            SessionsCard(
                Modifier.fillMaxWidth().clip(brand.radii.cardShape).clickable(role = Role.Button) { onOpenChallenge(challenge.id) },
                padding = 0.dp,
            ) {
                Column {
                    ChallengeBand(challenge, context, height = 112)
                    Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        challenge.description?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            stringResource(R.string.homeblocks_challenge_view),
                            style = SessionsType.rowTitleStrong,
                            color = challengeAccent(challenge, brand),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The featured challenge: its window · goal · participants, a join panel (or,
 * once joined, the way through to it with the score so far), and the ranked
 * top-N board.
 */
@Composable
internal fun ChallengeLeaderboardBlock(
    config: ChallengeLeaderboardBlockConfig,
    context: HomeBlockContext,
    /** The viewer's progress when they've joined this challenge. */
    progress: ChallengeProgress?,
    onOpenChallenge: (String) -> Unit,
) {
    val challenge = config.challenge ?: return
    val brand = LocalBrandTheme.current
    val accent = challengeAccent(challenge, brand)
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_challenge_board_title)))
        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                ChallengeBand(challenge, context, height = 128)
                Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    challenge.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
                    }
                    JoinPanel(challenge, progress, accent) { onOpenChallenge(challenge.id) }
                    Board(challenge, accent)
                }
            }
        }
    }
}

@Composable
private fun JoinPanel(challenge: HomeBlockChallenge, progress: ChallengeProgress?, accent: Color, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    if (progress == null) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SessionsButton(stringResource(R.string.homeblocks_challenge_join), onClick = onClick)
            Text(
                vocabularyText().challengeCount(challenge.sessionCount),
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            SessionsButton(
                stringResource(R.string.homeblocks_challenge_view_details),
                onClick = onClick,
                variant = ButtonVariant.Secondary,
            )
        }
    } else {
        val remaining = (challenge.sessionCount - progress.completed).coerceAtLeast(0)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(brand.radii.cardShape)
                .background(accent.copy(alpha = 0.10f))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            ProgressRing(fraction = progress.completed / challenge.sessionCount.coerceAtLeast(1).toFloat(), diameter = 40.dp, strokeWidth = 5.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.homeblocks_challenge_view), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                Text(
                    if (remaining == 0) {
                        stringResource(R.string.homeblocks_challenge_complete)
                    } else {
                        vocabularyText().challengeToGo(remaining)
                    },
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
        }
    }
}

@Composable
private fun Board(challenge: HomeBlockChallenge, accent: Color) {
    val brand = LocalBrandTheme.current
    if (challenge.entries.isEmpty()) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
            Text(stringResource(R.string.homeblocks_challenge_empty_title), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            Text(
                stringResource(R.string.homeblocks_challenge_empty_caption),
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    val anonymous = stringResource(R.string.homeblocks_challenge_anonymous)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        challenge.entries.forEach { entry ->
            val leader = entry.rank == 1
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(brand.radii.cardShape)
                    .background(if (entry.isViewer) accent.copy(alpha = 0.10f) else Color.Transparent)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(brand.radii.roundShape)
                        .background(if (leader) accent else brand.surfaceSecondaryBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        entry.rank.toString(),
                        style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = if (leader) Color.White else brand.surfacePrimaryText,
                    )
                }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        if (entry.anonymous) anonymous else entry.displayName,
                        style = SessionsType.rowTitle,
                        color = brand.surfacePrimaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (entry.isViewer) Pill(stringResource(R.string.homeblocks_challenge_you), accent)
                }
                if (entry.completed) Pill(stringResource(R.string.homeblocks_challenge_done), brand.positive)
                Text(
                    vocabularyText().challengeLeaderboardCount(entry.completedSessionCount),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
        }
    }
}

/** The challenge's colour band: its cover under a fade, or its own gradient, with the name and meta. */
@Composable
private fun ChallengeBand(challenge: HomeBlockChallenge, context: HomeBlockContext, height: Int) {
    val brand = LocalBrandTheme.current
    val accent = challengeAccent(challenge, brand)
    val secondary = BrandTheme.parseHex(challenge.secondaryColor) ?: accent.copy(alpha = 0.6f)
    Box(Modifier.fillMaxWidth().height(height.dp).background(Brush.linearGradient(listOf(accent, secondary)))) {
        context.asset(challenge.coverImage?.url)?.let { BlockImage(it, Modifier.fillMaxSize(), placeholder = false) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))))
        Column(Modifier.align(Alignment.BottomStart).padding(Spacing.lg).widthIn(max = 520.dp)) {
            Text(challenge.name, style = SessionsType.sectionTitle, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(challengeMeta(challenge, context.businessZone), style = SessionsType.caption, color = Color.White.copy(alpha = 0.88f))
        }
    }
}

/** "Oct 1 — Oct 31 · 12 sessions · 40 participants" (participants once anyone has joined). */
@Composable
private fun challengeMeta(challenge: HomeBlockChallenge, zone: ZoneId): String {
    val formatter = localizedFormatter("MMMd", zone)
    fun day(instant: Instant?) = instant?.let { formatter.format(it) }
    val start = day(challenge.startAt)
    val end = day(challenge.endAt)
    val parts = listOfNotNull(
        if (start != null && end != null) stringResource(R.string.homeblocks_challenge_date_range, start, end) else start ?: end,
        vocabularyText().challengeCount(challenge.sessionCount),
        challenge.registrationCount.takeIf { it > 0 }?.let {
            pluralStringResource(R.plurals.homeblocks_challenge_participants, it, it)
        },
    )
    return parts.joinToString(" · ")
}

private fun challengeAccent(challenge: HomeBlockChallenge, brand: BrandTheme): Color =
    BrandTheme.parseHex(challenge.accentColor) ?: brand.accent
