package website.sessions.buyer.ui.leagues

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import java.time.Instant
import website.sessions.buyer.data.FixtureAnswer
import website.sessions.buyer.data.FixtureRowAnswer
import website.sessions.buyer.data.rowAnswer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import website.sessions.buyer.data.winningSide
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.localizedFormatter
import website.sessions.core.util.stringsLocale
import website.sessions.buyer.R
import website.sessions.buyer.data.FixtureOutcome
import website.sessions.buyer.data.ForfeitMark
import website.sessions.buyer.data.FixtureSetScore
import website.sessions.buyer.data.LeagueFixture
import website.sessions.buyer.data.ScoreSide
import website.sessions.buyer.data.TeamBadgeSpec

/**
 * A league fixture in a list — the one design every client draws
 * (the shared league match-row rules, after ScoreKeep's match
 * history row): two team lines, home first, each its badge and name, with
 * the winner's ◀ and the numbers pinned to the trailing edge; set chips for a
 * series; then the time (the list's day header carries the date) and the
 * location on its own line. The viewer's own game keeps the accent bar.
 *
 * A fixture still to come that the viewer plays in ends, where a finished
 * game's numbers sit, in their "are you playing?" answer ([rowAnswer]) when
 * the list passes [onAnswer]. The summary is read as one element; each
 * answer stays its own TalkBack stop.
 */
@Composable
internal fun FixtureRow(
    fixture: LeagueFixture,
    formatters: DateFormatters,
    /** The list groups rows under day headers, so the meta line says the time alone. */
    underDayHeader: Boolean = true,
    /** An answer from this row is on its way: the control shows it and takes no more. */
    answering: Boolean = false,
    /** Records the viewer's own answer; null for a list that offers none. */
    onAnswer: ((FixtureAnswer) -> Unit)? = null,
    /** Opens the fixture. */
    onClick: (() -> Unit)?,
) {
    val brand = LocalBrandTheme.current
    val outcome = fixture.outcome
    val final = outcome as? FixtureOutcome.Final
    // The side to emphasize: the winner, or the side that did not forfeit.
    val emphasized = fixture.winningSide
    val answer = onAnswer?.let { fixture.rowAnswer(Instant.now())?.takeIf { it.canRespond } }
    val label = fixtureAccessibilityLabel(fixture, formatters)
    val card = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth()
    // One summary element; each answer stays its own TalkBack stop.
    val summary = Modifier.clearAndSetSemantics { contentDescription = label }
    SessionsCard(card, padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(IntrinsicSize.Min).then(summary)) {
                if (fixture.isViewerBooked) {
                    Box(Modifier.width(Spacing.xs).fillMaxHeight().clip(brand.radii.roundShape).background(brand.accent))
                    Spacer(Modifier.width(Spacing.sm))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (fixture.homeName != null && fixture.awayName != null) {
                        FixtureTeamLines(
                            fixture.homeName, fixture.homeBadge, fixture.awayName, fixture.awayBadge,
                            homeScore = final?.home, awayScore = final?.away, emphasized = emphasized,
                            homeMark = fixture.forfeitMark(ScoreSide.Home),
                            awayMark = fixture.forfeitMark(ScoreSide.Away),
                        )
                    } else {
                        Text(fixtureTitle(fixture), style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                    }
                    if (final != null && final.sets.isNotEmpty()) {
                        // In the names' column: the left column holds only badges and glyphs.
                        SetChips(final.sets, fixture.homeBadge, fixture.awayBadge, Modifier.padding(start = NameInset))
                    }
                    FixtureMeta(fixture, formatters, underDayHeader)
                }
            }
            if (answer != null && onAnswer != null) {
                Spacer(Modifier.width(Spacing.xs))
                FixtureAnswerButtons(answer, working = answering, onAnswer = onAnswer)
            }
        }
    }
}

/** The tap target around each answer's mark: Material's 48dp minimum. */
private val AnswerTarget: Dp = 48.dp

/** The drawn mark inside it. */
private val AnswerMark: Dp = 36.dp

/**
 * The viewer's "are you playing?" on a row: three round marks — ✓ playing,
 * ✕ not playing, ? unsure — the chosen one filled, the others rings. Each is
 * its own radio button for TalkBack, named and announced as selected; the
 * chosen one also says when a captain recorded it. The web's
 * `FixtureAnswerChip` on a schedule row.
 */
@Composable
internal fun FixtureAnswerButtons(answer: FixtureRowAnswer, working: Boolean, onAnswer: (FixtureAnswer) -> Unit) {
    val brand = LocalBrandTheme.current
    val relayedText = stringResource(R.string.leagues_answer_relayed)
    Row(Modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        FixtureAnswer.entries.forEach { option ->
            val selected = answer.answer == option
            val tone = option.tone(brand)
            val name = stringResource(option.labelRes())
            val description = if (selected && answer.relayed) "$name · $relayedText" else name
            Box(
                Modifier
                    .size(AnswerTarget)
                    .selectable(
                        selected = selected,
                        interactionSource = null,
                        indication = ripple(bounded = false, radius = AnswerTarget / 2),
                        role = Role.RadioButton,
                        // Busy, the control keeps its focus and refuses the tap
                        // rather than going disabled, as the web's chip does.
                        onClick = { if (!working && !selected) onAnswer(option) },
                    )
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(AnswerMark)
                        .clip(CircleShape)
                        .then(
                            if (selected) {
                                Modifier.background(tone)
                            } else {
                                Modifier.border(1.5.dp, tone.copy(alpha = 0.6f), CircleShape)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        option.icon(),
                        contentDescription = null,
                        tint = if (selected) inkOn(tone) else tone,
                        modifier = Modifier.size(Spacing.lg),
                    )
                }
            }
        }
    }
}

/** The answer's colour: the same tones as its badge in a lineup. */
private fun FixtureAnswer.tone(brand: BrandTheme): Color = when (this) {
    FixtureAnswer.Playing -> brand.positive
    FixtureAnswer.NotPlaying -> brand.critical
    FixtureAnswer.Unsure -> brand.warning
}

internal fun FixtureAnswer.icon(): ImageVector = when (this) {
    FixtureAnswer.Playing -> Icons.Filled.Check
    FixtureAnswer.NotPlaying -> Icons.Filled.Close
    FixtureAnswer.Unsure -> Icons.Filled.QuestionMark
}

/** White or black, whichever reads better on [fill]. */
private fun inkOn(fill: Color): Color =
    if (contrast(Color.White, fill) >= contrast(Color.Black, fill)) Color.White else Color.Black

/**
 * What a side of a fixture's match card opens, from its badge, its name or
 * the small "…" on the badge: "View team" first — the side's team sheet, its
 * players and their answers — then "Add a substitute" where the viewer may.
 * The labels follow the apps' action-label rules.
 */
internal data class FixtureTeamMenu(
    val onViewTeam: () -> Unit,
    val onAddSubstitute: (() -> Unit)? = null,
)

/**
 * A fixture's two team lines, home first: each the team's badge and name,
 * then — for a played match — the winner's ◀ and the number at the trailing
 * edge, or a forfeit's "W" / "FF" in the number's place. The account schedule
 * draws them with no numbers in place of a title.
 */
@Composable
internal fun FixtureTeamLines(
    homeName: String,
    homeBadge: TeamBadgeSpec?,
    awayName: String,
    awayBadge: TeamBadgeSpec?,
    homeScore: Int? = null,
    awayScore: Int? = null,
    emphasized: ScoreSide? = null,
    homeMark: ForfeitMark? = null,
    awayMark: ForfeitMark? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        TeamLine(homeName, homeBadge, homeScore, won = emphasized == ScoreSide.Home, subdued = emphasized == ScoreSide.Away, homeMark)
        TeamLine(awayName, awayBadge, awayScore, won = emphasized == ScoreSide.Away, subdued = emphasized == ScoreSide.Home, awayMark)
    }
}

private const val TabularDigits = "tnum"

/** ◀ in text presentation (U+FE0E), so it draws as a glyph at [SessionsType.marker]'s size, never as an emoji. */
private const val WinnerMarker = "◀︎"

/** The badge's diameter: ScoreKeep's history-row mark at list size. */
private val BadgeSize: Dp = Spacing.xl + Spacing.xs

/** Between a badge (or a meta line's glyph) and the text beside it. */
private val BadgeGap: Dp = Spacing.sm

/** Where the team names start; set chips and meta text start there too. */
private val NameInset: Dp = BadgeSize + BadgeGap

@Composable
private fun TeamLine(
    name: String,
    badge: TeamBadgeSpec?,
    score: Int?,
    won: Boolean,
    subdued: Boolean,
    mark: ForfeitMark? = null,
) {
    val brand = LocalBrandTheme.current
    val color = if (subdued) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText
    val nameStyle = if (won) SessionsType.rowTitleStrong else SessionsType.rowTitle
    val numberStyle = (if (won) SessionsType.numberMedium else SessionsType.numberMediumRegular)
        .copy(fontFeatureSettings = TabularDigits)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamBadge(badge ?: TeamBadgeSpec(initialsOf(name), null, null, seed = name))
        Spacer(Modifier.width(BadgeGap))
        Text(
            name,
            style = nameStyle,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // Beside the winner's number; a forfeit has none for it to point at,
        // so its weight says it alone.
        if (won && score != null) {
            Spacer(Modifier.width(Spacing.sm))
            Text(WinnerMarker, style = SessionsType.marker, color = color)
        }
        if (score != null) {
            Spacer(Modifier.width(if (won) Spacing.xs else Spacing.sm))
            Text("$score", style = numberStyle, color = color)
        } else if (mark != null) {
            // A forfeit's "W" or "FF" in the number's place and style; the
            // row's label says who won by forfeit.
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(mark.labelRes()), style = numberStyle, color = color)
        }
    }
}

/** A forfeit mark's short, localized text: "W" or "FF" in English. */
internal fun ForfeitMark.labelRes(): Int = when (this) {
    ForfeitMark.Won -> R.string.leagues_fixture_forfeit_mark_won
    ForfeitMark.Forfeited -> R.string.leagues_fixture_forfeit_mark_forfeited
}

internal fun initialsOf(name: String) =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase()

/**
 * The colours a badge draws: the team's own, or — for a team that picked
 * none — the web `Avatar`'s hashed backdrop around the theme's accent, so
 * each team still reads as itself (never a row of grey discs).
 */
internal data class TeamBadgePaint(val fill: Color, val ink: Color)

internal fun TeamBadgeSpec.paint(brand: BrandTheme): TeamBadgePaint {
    val fill = BrandTheme.parseHex(fill) ?: run {
        val accent = brand.accent.toArgb()
        val hashed = TeamMarkColor.fill(seed ?: label, accent)
        return TeamBadgePaint(Color(hashed), Color(TeamMarkColor.ink(accent)))
    }
    // The server's ink when it sent one; otherwise whichever of the theme's
    // two text colours reads better on the fill.
    val ink = BrandTheme.parseHex(ink) ?: listOf(brand.surfacePrimaryText, brand.surfacePrimaryBackground)
        .maxBy { contrast(it, fill) }
    return TeamBadgePaint(fill, ink)
}

private fun contrast(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
}

/** A team's round badge: its abbreviation on its colours. Decorative — the name beside it is read. */
@Composable
internal fun TeamBadge(spec: TeamBadgeSpec, size: Dp = BadgeSize, labelStyle: TextStyle = SessionsType.badgeLabel) {
    val brand = LocalBrandTheme.current
    val paint = spec.paint(brand)
    Box(
        Modifier.size(size).clip(brand.radii.roundShape).background(paint.fill).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(spec.label.take(4), style = labelStyle, color = paint.ink, maxLines = 1, softWrap = false)
    }
}

/**
 * One compact chip per set, "S1" over each side's bar and score, home first:
 * the set winner's score in the strong weight on a light wash of its team's
 * colour (ScoreKeep's `StackedScoreChip`), so who took each set reads at a
 * glance; the other score stays plain.
 */
@Composable
internal fun SetChips(sets: List<FixtureSetScore>, home: TeamBadgeSpec?, away: TeamBadgeSpec?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val homeBar = home?.takeUnless { it.isNeutral }?.paint(brand)?.fill ?: brand.surfacePrimaryBorder
    val awayBar = away?.takeUnless { it.isNeutral }?.paint(brand)?.fill ?: brand.surfacePrimaryBorder
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        sets.forEachIndexed { index, set ->
            SetChip(stringResource(R.string.leagues_fixture_set_short, index + 1), set, homeBar, awayBar)
        }
    }
}

/** How far a winning score's wash reaches past its bar and number. */
private val WashInset: Dp = 2.dp

@Composable
private fun SetChip(title: String, set: FixtureSetScore, homeBar: Color, awayBar: Color) {
    val brand = LocalBrandTheme.current
    Column(
        Modifier
            .width(IntrinsicSize.Max)
            .widthIn(min = Spacing.xxl)
            .clip(brand.radii.nested.smShape)
            .background(brand.surfaceSecondaryBackground)
            .padding(horizontal = Spacing.sm - WashInset, vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Quieter than the scores: it only orders the chips.
        Text(title, style = SessionsType.micro, color = brand.surfacePrimaryTextSubdued.copy(alpha = 0.6f))
        ChipScore(set.home, set.winner == ScoreSide.Home, homeBar)
        ChipScore(set.away, set.winner == ScoreSide.Away, awayBar)
    }
}

@Composable
private fun ChipScore(score: Int, won: Boolean, bar: Color) {
    val brand = LocalBrandTheme.current
    // The team's colour as a light wash; a neutral team's bar is the border
    // token, which washes as a quiet grey.
    val wash = bar.copy(alpha = if (brand.surfacePrimaryBackground.luminance() < 0.5f) 0.32f else 0.2f)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(brand.radii.nested.smShape)
            .then(if (won) Modifier.background(wash) else Modifier)
            .padding(horizontal = WashInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Spacing.xs, Spacing.md).clip(brand.radii.roundShape).background(bar))
        Spacer(Modifier.width(Spacing.xs))
        Text(
            "$score",
            style = (if (won) SessionsType.captionStrong else SessionsType.caption).copy(fontFeatureSettings = TabularDigits),
            // Body text colour for both: the accent belongs to actions.
            color = brand.surfacePrimaryText,
        )
    }
}

/**
 * When — the time alone under a day header, else the date and time — with the
 * state's tag beside it; then where, on its own line.
 */
@Composable
private fun FixtureMeta(fixture: LeagueFixture, formatters: DateFormatters, underDayHeader: Boolean) {
    FixtureMetaLines(
        whenText = fixtureWhen(fixture.startAt, formatters, underDayHeader),
        // "Venue · Court": the court a mirrored league's fixture name carries.
        where = LeagueFixtureLabel.where(fixture.locationName, fixture.name),
        tag = fixtureStatusTag(fixture.outcome),
    )
}

/**
 * When a fixture is, as its meta line says it: the time alone ("9:45 PM")
 * under a day header, otherwise the date and time ("Thu, Sep 17, 9:45 PM").
 */
@Composable
internal fun fixtureWhen(startAt: Instant?, formatters: DateFormatters, underDayHeader: Boolean): String? {
    val locale = stringsLocale()
    val time = remember(formatters.zone, locale) { localizedFormatter("jmm", formatters.zone, locale) }
    val dateTime = remember(formatters.zone, locale) { localizedFormatter("EEEMMMdjmm", formatters.zone, locale) }
    return startAt?.let { (if (underDayHeader) time else dateTime).format(it) }
}

/** The meta lines sit as close as lines can: the team lines carry the row. */
private val MetaLineGap: Dp = 2.dp

/** A meta line's glyph, about the caption's cap height. */
private val MetaGlyph: Dp = 14.dp

/**
 * A fixture's meta lines, under its team lines — the league lists' and the
 * account schedule's alike (the shared league match-row rules, "The meta lines"): when, with a state's [tag] after it, then [where]. Each
 * leads with its glyph, a clock and a pin, at the end of a column as wide as
 * the team badges, so the text starts where the team names start.
 */
@Composable
internal fun FixtureMetaLines(whenText: String?, where: String?, tag: Pair<String, StatusTone>? = null) {
    val brand = LocalBrandTheme.current
    val place = where?.takeIf { it.isNotBlank() }
    if (whenText == null && tag == null && place == null) return
    // One caption line's height, as this device draws it (font scale included):
    // a glyph centres on a line's first line of text, however far it wraps.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val caption = SessionsType.caption
    val captionLine = remember(measurer, density, caption) {
        with(density) { measurer.measure("Ag", caption, maxLines = 1).size.height.toDp() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(MetaLineGap)) {
        if (whenText != null || tag != null) {
            // A tag with no time keeps the column but draws no clock. The tag
            // is a caption line plus its vertical padding, and the time
            // centres on it, so the first line is that tall.
            val firstLine = if (tag != null) captionLine + Spacing.xs * 2 else captionLine
            MetaLine(if (whenText != null) Icons.Outlined.Schedule else null, firstLine) {
                whenText?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                if (whenText != null && tag != null) Spacer(Modifier.width(Spacing.sm))
                tag?.let { (label, tone) -> StatusBadge(label, tone) }
            }
        }
        place?.let {
            MetaLine(Icons.Outlined.Place, captionLine) {
                Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * A meta line: its glyph in the badge column, then its text. The glyph sits in
 * a box [firstLine] tall at the top, so it centres on the text's first line
 * rather than on a wrapped block.
 */
@Composable
private fun MetaLine(glyph: ImageVector?, firstLine: Dp, content: @Composable RowScope.() -> Unit) {
    val brand = LocalBrandTheme.current
    Row(verticalAlignment = Alignment.Top) {
        // The badge column, then the same gap as a team line's badge and name.
        // The glyph at the column's end, so it sits [BadgeGap] from its text.
        Box(Modifier.width(BadgeSize).height(firstLine), contentAlignment = Alignment.CenterEnd) {
            glyph?.let { Icon(it, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(MetaGlyph)) }
        }
        Spacer(Modifier.width(BadgeGap))
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
internal fun fixtureStatusTag(outcome: FixtureOutcome): Pair<String, StatusTone>? = when (outcome) {
    FixtureOutcome.Scheduled -> null
    FixtureOutcome.Postponed -> stringResource(R.string.leagues_fixture_postponed) to StatusTone.Warning
    FixtureOutcome.Cancelled -> stringResource(R.string.leagues_fixture_cancelled) to StatusTone.Critical
    is FixtureOutcome.Forfeit -> stringResource(R.string.leagues_fixture_forfeit_short) to StatusTone.Neutral
    is FixtureOutcome.Final ->
        if (outcome.pending) stringResource(R.string.leagues_fixture_pending_review) to StatusTone.Warning else null
}

/**
 * The row read as one element, result first, then the date (always in full:
 * a screen reader doesn't see the day header) and the location:
 * "Lions 2, Tigers 1. Lions won", "Lions vs Tigers. Tigers won by forfeit",
 * "Lions vs Tigers. Postponed", or "Lions vs Tigers".
 */
@Composable
internal fun fixtureAccessibilityLabel(fixture: LeagueFixture, formatters: DateFormatters): String {
    val outcome = fixture.outcome
    val home = fixture.homeName
    val away = fixture.awayName
    val final = outcome as? FixtureOutcome.Final
    val matchup = if (home != null && away != null && final?.home != null && final.away != null) {
        stringResource(R.string.leagues_fixture_a11y_result, home, final.home, away, final.away)
    } else {
        fixtureTitle(fixture)
    }
    val result = when (outcome) {
        is FixtureOutcome.Final -> when (outcome.winner) {
            ScoreSide.Home -> home
            ScoreSide.Away -> away
            null -> null
        }?.let { stringResource(R.string.leagues_fixture_a11y_won, it) }
        is FixtureOutcome.Forfeit -> outcome.winner?.let { stringResource(R.string.leagues_fixture_a11y_won_forfeit, it) }
            ?: fixtureStatusTag(outcome)?.first
        else -> fixtureStatusTag(outcome)?.first
    }
    val locale = stringsLocale()
    val dateTime = remember(formatters.zone, locale) { localizedFormatter("EEEMMMdjmm", formatters.zone, locale) }
    return listOfNotNull(
        matchup,
        result,
        fixture.startAt?.let { dateTime.format(it) },
        LeagueFixtureLabel.where(fixture.locationName, fixture.name),
        (outcome as? FixtureOutcome.Final)?.let { fixtureStatusTag(it)?.first },
    ).joinToString(". ")
}

/**
 * A [FixtureRow] placeholder: the two team lines (badge and name) and the
 * time beneath.
 */
@Composable
internal fun FixtureRowSkeleton() {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                listOf(14, 11).forEach { characters ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkeletonView(Modifier.size(BadgeSize), shape = brand.radii.roundShape)
                        Spacer(Modifier.width(Spacing.sm))
                        SkeletonText(characters, SessionsType.rowTitle)
                    }
                }
            }
            Box(Modifier.padding(start = NameInset)) { SkeletonText(8, SessionsType.caption) }
        }
    }
}
