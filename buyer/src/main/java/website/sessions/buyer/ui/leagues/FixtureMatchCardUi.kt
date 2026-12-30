package website.sessions.buyer.ui.leagues

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.FixtureCardCenter
import website.sessions.buyer.data.FixtureOutcome
import website.sessions.buyer.data.LeagueFixture
import website.sessions.buyer.data.ScoreSide
import website.sessions.buyer.data.TeamBadgeSpec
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
import website.sessions.core.design.teamVersusBrush
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.localizedFormatter
import website.sessions.core.util.stringsLocale

/** Each side's badge on the match card: ScoreKeep's summary hero size. */
private val HeroBadge: Dp = 52.dp

/** The "…" button on a side's badge, an avatar's edit badge in size. */
private val MenuHintSize: Dp = 26.dp

/** The tabular-digits feature, so a score's digits keep one width. */
private const val Tabular = "tnum"

/**
 * A fixture's own page leads with this card — the Kotlin twin of the iOS
 * `FixtureMatchCard`, after ScoreKeep's finished-match hero: home on the left
 * and away on the right, each its large badge with its name centred under
 * it; between them the score, a forfeit's marks, the state's tag, or the
 * start time ([FixtureCardCenter]); the set chips beneath; and, once there
 * is a winner, the card washed in the winner's colour, stronger at the top.
 * Each side the viewer may see the lineup of opens its menu from its badge
 * and name, anchored to that side, with a small "…" button on the badge's
 * corner as the visible hint.
 */
@Composable
internal fun FixtureMatchCard(
    fixture: LeagueFixture,
    formatters: DateFormatters,
    menus: Map<ScoreSide, FixtureTeamMenu>,
    surface: FixtureCardSurface = FixtureCardSurface.Card,
) {
    if (surface == FixtureCardSurface.Cover) {
        // On a session page's cover the team paint is behind the matchup and
        // its ink is white: no card, no winner wash.
        CompositionLocalProvider(LocalFixtureCardInk provides FixtureCardInk.OnCover) {
            FixtureMatchCardContent(fixture, formatters, menus, Modifier.fillMaxWidth())
        }
        return
    }
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
        Box(Modifier.fillMaxWidth()) {
            Tint(fixture, brand, Modifier.matchParentSize())
            FixtureMatchCardContent(
                fixture,
                formatters,
                menus,
                Modifier
                    .fillMaxWidth()
                    .padding(start = Spacing.md, end = Spacing.md, top = Spacing.lg, bottom = Spacing.md),
            )
        }
    }
}

/**
 * Where a [FixtureMatchCard] is drawn: boxed on the page's surface, or bare on
 * a session page's cover ([SessionFixtureCover]) — the web's
 * `FixtureMatchCard surface`.
 */
internal enum class FixtureCardSurface { Card, Cover }

/** The card's text colours: the brand surface's, or white on a cover's paint. */
internal enum class FixtureCardInk { OnSurface, OnCover }

internal val LocalFixtureCardInk = staticCompositionLocalOf { FixtureCardInk.OnSurface }

@Composable
private fun inkText(): Color =
    if (LocalFixtureCardInk.current == FixtureCardInk.OnCover) Color.White else LocalBrandTheme.current.surfacePrimaryText

@Composable
private fun inkSubdued(): Color =
    if (LocalFixtureCardInk.current == FixtureCardInk.OnCover) Color.White.copy(alpha = 0.82f) else LocalBrandTheme.current.surfacePrimaryTextSubdued

@Composable
private fun FixtureMatchCardContent(
    fixture: LeagueFixture,
    formatters: DateFormatters,
    menus: Map<ScoreSide, FixtureTeamMenu>,
    modifier: Modifier,
) {
    val center = FixtureCardCenter.of(fixture)
    val label = fixtureAccessibilityLabel(fixture, formatters)
    Column(
        modifier
            .semantics { isTraversalGroup = true },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth().semantics { isTraversalGroup = true },
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Side(fixture, ScoreSide.Home, menus[ScoreSide.Home], Modifier.weight(1f))
            Box(
                Modifier
                    .heightIn(min = HeroBadge)
                    // The matchup's one heading element, read first;
                    // each side's menu is its own element beside it.
                    .semantics { traversalIndex = -1f }
                    .clearAndSetSemantics {
                        contentDescription = label
                        heading()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Center(center, fixture, formatters)
            }
            Side(fixture, ScoreSide.Away, menus[ScoreSide.Away], Modifier.weight(1f))
        }
        // The heading's label already says the result.
        Column(
            Modifier.clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            (fixture.outcome as? FixtureOutcome.Final)?.sets?.takeIf { it.isNotEmpty() }?.let { sets ->
                SetChips(sets, fixture.homeBadge, fixture.awayBadge)
            }
            caption(fixture, center)?.let {
                Text(
                    it,
                    style = SessionsType.caption,
                    color = inkSubdued(),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if ((fixture.outcome as? FixtureOutcome.Final)?.pending == true) {
                StatusBadge(stringResource(R.string.leagues_fixture_pending_review), StatusTone.Warning)
            }
        }
    }
}

@Composable
private fun sideName(fixture: LeagueFixture, side: ScoreSide): String =
    (if (side == ScoreSide.Home) fixture.homeName else fixture.awayName)
        ?: stringResource(if (side == ScoreSide.Home) R.string.leagues_fixture_home else R.string.leagues_fixture_away)

/** The side the card leads with: the winner, or with none decided both read evenly. */
private fun leads(fixture: LeagueFixture, side: ScoreSide): Boolean =
    fixture.winningSide.let { it == null || it == side }

/**
 * One side: its badge and its name. A side with a menu is the menu's target
 * as a whole, the "…" on the badge its visible hint, and one element named
 * "<Team>: lineup and actions", the menu anchored to it. A side without one
 * is drawn plain, and the heading's label speaks for it.
 */
@Composable
private fun Side(fixture: LeagueFixture, side: ScoreSide, menu: FixtureTeamMenu?, modifier: Modifier) {
    val brand = LocalBrandTheme.current
    val name = sideName(fixture, side)
    val badge = (if (side == ScoreSide.Home) fixture.homeBadge else fixture.awayBadge)
        ?: TeamBadgeSpec(initialsOf(name), null, null, seed = name)
    val leads = leads(fixture, side)
    var open by remember { mutableStateOf(false) }
    val menuLabel = stringResource(R.string.leagues_fixture_team_menu_label, name)
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(
                    if (menu == null) {
                        Modifier.clearAndSetSemantics { }
                    } else {
                        Modifier
                            .clearAndSetSemantics {
                                contentDescription = menuLabel
                                role = Role.Button
                                onClick {
                                    open = true
                                    true
                                }
                            }
                            .clip(brand.radii.buttonShape)
                            .clickable(role = Role.Button) { open = true }
                    },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Box {
                TeamBadge(badge, size = HeroBadge, labelStyle = SessionsType.rowTitleStrong.copy(fontWeight = FontWeight.ExtraBold))
                // On a cover the badge sits on its own team's colour: a white
                // ring keeps it from melting into that half, as on the web.
                if (LocalFixtureCardInk.current == FixtureCardInk.OnCover) {
                    Box(Modifier.size(HeroBadge).border(3.dp, Color.White.copy(alpha = 0.9f), CircleShape))
                }
                if (menu != null) MenuHint(Modifier.align(Alignment.BottomEnd))
            }
            Text(
                name,
                style = if (leads) SessionsType.rowTitleStrong else SessionsType.rowTitle,
                color = if (leads) inkText() else inkSubdued(),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (menu != null) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.leagues_fixture_team_menu_view_team)) },
                    onClick = {
                        open = false
                        menu.onViewTeam()
                    },
                )
                menu.onAddSubstitute?.let { add ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.leagues_substitute_add)) },
                        onClick = {
                            open = false
                            add()
                        },
                    )
                }
            }
        }
    }
}

/**
 * The small round "…" on a badge's bottom-end corner, like an avatar's edit
 * badge: the card's surface, a hairline in the separator colour, a soft
 * shadow, the glyph in the primary text colour. It only draws; the whole side
 * is the button.
 */
@Composable
private fun MenuHint(modifier: Modifier) {
    val brand = LocalBrandTheme.current
    val shape = brand.radii.roundShape
    Box(
        modifier
            // Hang it off the badge's rim, as an edit badge does.
            .offset(x = 5.dp, y = 3.dp)
            .size(MenuHintSize)
            .shadow(2.dp, shape)
            .background(brand.surfacePrimaryBackground, shape)
            .border(Dp.Hairline, brand.surfacePrimaryBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.MoreHoriz, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun Center(center: FixtureCardCenter, fixture: LeagueFixture, formatters: DateFormatters) {
    val brand = LocalBrandTheme.current
    when (center) {
        is FixtureCardCenter.Score -> Headline("${center.home}", "${center.away}", center.winner)
        is FixtureCardCenter.Forfeit -> Headline(
            stringResource(center.home.labelRes()),
            stringResource(center.away.labelRes()),
            fixture.winningSide,
        )
        is FixtureCardCenter.Decided, FixtureCardCenter.Unscheduled ->
            Text("–", style = SessionsType.numberLarge, color = inkSubdued())
        FixtureCardCenter.Postponed -> StatusBadge(stringResource(R.string.leagues_fixture_postponed), StatusTone.Warning)
        FixtureCardCenter.Cancelled -> StatusBadge(stringResource(R.string.leagues_fixture_cancelled), StatusTone.Critical)
        is FixtureCardCenter.Upcoming -> {
            val locale = stringsLocale()
            val day = remember(formatters.zone, locale) { localizedFormatter("EEEMMMd", formatters.zone, locale) }
            val time = remember(formatters.zone, locale) { localizedFormatter("jmm", formatters.zone, locale) }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(day.format(center.startAt), style = SessionsType.caption, color = inkSubdued(), textAlign = TextAlign.Center)
                Text(
                    time.format(center.startAt),
                    style = SessionsType.rowTitleStrong.copy(fontFeatureSettings = Tabular),
                    color = inkText(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Home's number, a dash, away's: the winner's at full weight, the other's subdued. */
@Composable
private fun Headline(home: String, away: String, winner: ScoreSide?) {
    val brand = LocalBrandTheme.current
    @Composable
    fun number(text: String, leads: Boolean) = Text(
        text,
        style = SessionsType.numberLarge.copy(
            fontWeight = if (leads) FontWeight.ExtraBold else FontWeight.Medium,
            fontFeatureSettings = Tabular,
        ),
        color = if (leads) inkText() else inkSubdued(),
        maxLines = 1,
        softWrap = false,
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        number(home, winner == null || winner == ScoreSide.Home)
        Text("–", style = SessionsType.numberLarge.copy(fontWeight = FontWeight.SemiBold), color = inkSubdued())
        number(away, winner == null || winner == ScoreSide.Away)
    }
}

/**
 * One line under the matchup, only where the centre can't say it: who a
 * forfeit went to, and who won a match recorded with no score.
 */
@Composable
private fun caption(fixture: LeagueFixture, center: FixtureCardCenter): String? {
    val outcome = fixture.outcome
    return when {
        outcome is FixtureOutcome.Forfeit ->
            outcome.winner?.let { stringResource(R.string.leagues_fixture_forfeit_win, it) }
                ?: stringResource(R.string.leagues_fixture_double_forfeit)
        center is FixtureCardCenter.Decided && center.winner != null ->
            stringResource(R.string.leagues_fixture_a11y_won, sideName(fixture, center.winner))
        else -> null
    }
}

/**
 * Once there is a winner — a scored win or a forfeit win — the whole card is
 * washed in the winner's colour: a stronger tint at the top fading to a light
 * tint of the same colour at the foot, never to the plain surface. Before a
 * result, for a draw or a double forfeit, and for a winner with no colours,
 * the card keeps its plain surface.
 */
@Composable
private fun Tint(fixture: LeagueFixture, brand: BrandTheme, modifier: Modifier) {
    // Both sides' colours, home leading, blending through the middle — the
    // team-v-team gradient the cover and the web's card share — stronger at
    // the top and easing to a light tint. A side with no colours leaves its
    // half plain.
    fun colour(badge: TeamBadgeSpec?) = badge?.takeUnless { it.isNeutral }?.paint(brand)?.fill ?: Color.Transparent
    val home = colour(fixture.homeBadge)
    val away = colour(fixture.awayBadge)
    if (home == Color.Transparent && away == Color.Transparent) return
    val dark = brand.surfacePrimaryBackground.luminance() < 0.5f
    val (top, bottom) = if (dark) 0.42f to 0.18f else 0.24f to 0.08f
    Box(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawRect(teamVersusBrush(home, away))
                drawRect(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = top), Color.Black.copy(alpha = bottom))),
                    blendMode = BlendMode.DstIn,
                )
            },
    )
}

/** [FixtureMatchCard]'s own layout — two large badges and names, the centre between — as placeholders. */
@Composable
internal fun FixtureMatchCardSkeleton() {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = Spacing.md, end = Spacing.md, top = Spacing.lg, bottom = Spacing.md)
                .clearAndSetSemantics { },
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            listOf(14, 11).forEachIndexed { index, characters ->
                if (index == 1) {
                    Box(Modifier.heightIn(min = HeroBadge), contentAlignment = Alignment.Center) {
                        SkeletonText(5, SessionsType.numberLarge)
                    }
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SkeletonView(Modifier.size(HeroBadge), shape = brand.radii.roundShape)
                    SkeletonText(characters, SessionsType.rowTitle)
                }
            }
        }
    }
}
