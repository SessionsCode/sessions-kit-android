package website.sessions.buyer.ui.home.blocks

import website.sessions.core.util.localizedFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.buyer.data.FeaturedLeagueBlockConfig
import website.sessions.buyer.data.HomeBlockLeague
import website.sessions.buyer.data.RemainingCount
import website.sessions.buyer.ui.leagues.StandingsFormat
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One league up front: sign-up status and spots left, the season, the pitch, a
 * countdown to sign-up closing, an optional standings teaser, and a CTA into
 * the app's league screen (where sign-up lives).
 */
@Composable
internal fun FeaturedLeagueBlock(config: FeaturedLeagueBlockConfig, onOpenLeague: (String) -> Unit) {
    val league = config.league ?: return
    val brand = LocalBrandTheme.current
    val blurb = (config.blurb ?: league.description)?.takeIf { it.isNotBlank() }
    val standings = if (config.showStandings) league.standings else emptyList()
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_league_title)))
        SessionsCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    StatusBadge(
                        stringResource(if (league.registrationOpen) R.string.homeblocks_league_open else R.string.homeblocks_league_closed),
                        if (league.registrationOpen) StatusTone.Positive else StatusTone.Neutral,
                    )
                    league.spotsRemaining?.takeIf { league.registrationOpen && RemainingCount.isShown(it) }?.let {
                        Text(
                            pluralStringResource(R.plurals.homeblocks_league_spots_left, it, it),
                            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = brand.warning,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(league.name, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                    seasonRange(league)?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
                }
                blurb?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
                val closesAt = league.registrationClosesAt
                if (league.registrationOpen && closesAt != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(stringResource(R.string.homeblocks_league_closes_in), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        CountdownTimer(closesAt)
                    }
                }
                SessionsButton(
                    stringResource(if (league.registrationOpen) R.string.homeblocks_league_register else R.string.homeblocks_league_view),
                    onClick = { onOpenLeague(league.id) },
                    fullWidth = false,
                )
                if (standings.isNotEmpty()) Standings(league)
            }
        }
    }
}

/**
 * The block's standings: each team's shared rank, W L, T only when a row has
 * a tie, and PTS — the overview teaser's columns.
 */
@Composable
private fun Standings(league: HomeBlockLeague) {
    val brand = LocalBrandTheme.current
    val tabular = SessionsType.rowSubtitle.copy(fontFeatureSettings = "tnum")
    val draws = StandingsFormat.homeShowsDraws(league.standings.map { it.draws })
    val columns = buildList {
        add(R.string.leagues_standings_col_wins to R.string.leagues_standings_col_wins_name)
        add(R.string.leagues_standings_col_losses to R.string.leagues_standings_col_losses_name)
        if (draws) add(R.string.leagues_standings_col_draws to R.string.leagues_standings_col_draws_name)
        add(R.string.leagues_standings_col_points to R.string.leagues_standings_col_points_name)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(R.string.homeblocks_league_standings), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        Row {
            Box(Modifier.weight(1f))
            columns.forEach { (abbreviation, name) ->
                val full = stringResource(name)
                Text(
                    stringResource(abbreviation),
                    style = SessionsType.captionStrong,
                    color = brand.surfacePrimaryTextSubdued,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(36.dp).semantics { contentDescription = full },
                )
            }
        }
        league.standings.forEachIndexed { index, row ->
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(brand.surfacePrimaryBorder.copy(alpha = 0.6f)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    StandingsFormat.number(row.rank.takeIf { it > 0 } ?: (index + 1)),
                    style = SessionsType.captionStrong.copy(fontFeatureSettings = "tnum"),
                    color = brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.width(24.dp),
                )
                Text(row.teamName, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                listOfNotNull(row.wins, row.losses, row.draws.takeIf { draws }, row.points).forEachIndexed { cell, value ->
                    Text(
                        StandingsFormat.number(value),
                        style = if (cell == columns.lastIndex) tabular.copy(fontWeight = FontWeight.SemiBold) else tabular,
                        color = brand.surfacePrimaryText,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(36.dp),
                    )
                }
            }
        }
    }
}

/** "Sep 8 – Nov 24" from the season bounds; null when the league has none. */
private fun seasonRange(league: HomeBlockLeague): String? {
    val formatter = localizedFormatter("MMMd", ZoneOffset.UTC)
    val (start, end) = seasonDays(league)
    val first = start?.let(formatter::format)
    val last = end?.let(formatter::format)
    return when {
        first != null && last != null -> "$first – $last"
        else -> first ?: last
    }
}

/**
 * The calendar days a league's season runs, start then end.
 *
 * A season bound is a calendar day, which the server sends as that day's UTC
 * midnight. Read in the device's zone it lands on the day before anywhere west
 * of Greenwich (the card said Dec 21 for a season starting Dec 22), so it is
 * read in UTC: the day the league list (`Leagues.day`) shows.
 */
internal fun seasonDays(league: HomeBlockLeague): Pair<LocalDate?, LocalDate?> =
    league.startDate?.atZone(ZoneOffset.UTC)?.toLocalDate() to
        league.endDate?.atZone(ZoneOffset.UTC)?.toLocalDate()
