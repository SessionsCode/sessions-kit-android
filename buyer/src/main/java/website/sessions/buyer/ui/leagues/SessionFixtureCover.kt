package website.sessions.buyer.ui.leagues

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.navigation.NavController
import java.time.Instant
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.data.FixtureOutcome
import website.sessions.buyer.data.LeagueFixture
import website.sessions.buyer.data.TeamBadgeSpec
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.SessionCover
import website.sessions.core.design.SessionCoverChip
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.Spacing
import website.sessions.core.design.teamVersusBrush
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.LoadStatus

/**
 * A league fixture's session page leads with the match itself — the web's
 * fixture cover on `/account/schedule/<booking>` and iOS's
 * `SessionFixtureCover`: the fixture's own [FixtureMatchCard] (its cover
 * surface) on a paint split on a slant between the two teams' colours, its
 * status under it, and the way into the fixture's page ("Match details"). It
 * loads the fixture the way that page does ([FixtureViewModel]), so the
 * session page only needs to know the session is a fixture. Draws nothing
 * until the fixture loads, or for a fixture without two sides.
 */
@Composable
fun SessionFixtureCover(sessionId: String, navController: NavController) {
    val container = Deps.current
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { FixtureViewModel(container.leagues) }
    val state by vm.state.collectAsState()
    val formatters = remember(chrome?.timezone) { DateFormatters(chrome?.timezone) }

    LaunchedEffect(sessionId) { vm.load(sessionId) }

    val detail = (state as? LoadStatus.Loaded)?.value ?: return
    val fixture = detail.fixture
    if (fixture.homeBadge == null || fixture.awayBadge == null) return

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        // The shared native cover: the teams' split paint, the matchup as its
        // figure with the status under it, and the league as the kicker.
        SessionCover(
            paint = fixtureCoverPaint(fixture.homeBadge, fixture.awayBadge),
            kicker = detail.leagueName,
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                FixtureMatchCard(fixture, formatters, menus = emptyMap(), surface = FixtureCardSurface.Cover)
                fixtureCoverStatus(fixture)?.let { status ->
                    SessionCoverChip(stringResource(status), Modifier.clearAndSetSemantics { })
                }
            }
        }
        SessionsButton(
            text = stringResource(R.string.leagues_fixture_match_details),
            onClick = { navController.navigate(LeagueRoutes.fixture(fixture.id)) },
            variant = ButtonVariant.Secondary,
            fullWidth = false,
            icon = Icons.Filled.BarChart,
        )
    }
}

/**
 * The two teams' colours, home leading and away trailing, blending through
 * the middle (`teamVersusBrush`); a team with no colours paints a neutral
 * slate.
 */
internal fun fixtureCoverPaint(home: TeamBadgeSpec?, away: TeamBadgeSpec?): Brush {
    val neutral = Color(0xFF525252)
    val homeColor = BrandTheme.parseHex(home?.fill) ?: neutral
    val awayColor = BrandTheme.parseHex(away?.fill) ?: neutral
    return teamVersusBrush(homeColor, awayColor)
}

/**
 * "Final", "In progress", "Up next" — the web cover's status. Null for a
 * forfeit, a postponement or a cancellation, which the card's centre says.
 */
internal fun fixtureCoverStatus(fixture: LeagueFixture, now: Instant = Instant.now()): Int? =
    when (fixture.outcome) {
        is FixtureOutcome.Final -> R.string.leagues_fixture_final
        FixtureOutcome.Scheduled -> {
            val start = fixture.startAt
            val end = fixture.endAt
            when {
                start == null -> null
                now.isBefore(start) -> R.string.leagues_fixture_up_next
                end != null && now.isAfter(end) -> null
                else -> R.string.leagues_fixture_in_progress
            }
        }
        else -> null
    }
