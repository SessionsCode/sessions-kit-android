package website.sessions.buyer.ui.leagues

import website.sessions.buyer.data.StandingsColumn

import java.time.ZoneId

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.Standing
import website.sessions.buyer.data.StandingsResult
import website.sessions.buyer.data.StandingsScoreUnit
import website.sessions.buyer.data.StandingsTableSpec
import website.sessions.buyer.data.TeamDetail
import website.sessions.core.design.Avatar
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Pill
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus

/** From this width the Overview is a dashboard: Material's expanded window class. */
private val DashboardMinWidth: Dp = 840.dp

/** The side column's width on a wide window — the web's 20rem. */
private val DashboardSideWidth: Dp = 320.dp

/**
 * The league Overview's body — the web's `LeagueDashboard`. On a wide window
 * it is a dashboard: [main] and [rest] in a main column, [side] (the viewer's
 * team's record and the season) in a side column beside them. Narrower, one
 * column: [main], then [side], then [rest].
 */
@Composable
internal fun LeagueDashboard(
    main: @Composable () -> Unit,
    side: (@Composable () -> Unit)?,
    rest: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (side != null && maxWidth >= DashboardMinWidth) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    main()
                    rest()
                }
                Column(Modifier.width(DashboardSideWidth), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    side()
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                main()
                side?.invoke()
                rest()
            }
        }
    }
}

/** A team's row in its division's table, and its 1-based place among [total] teams. */
internal data class TeamPlace(val standing: Standing, val position: Int, val total: Int) {
    companion object {
        fun of(standings: List<Standing>, teamId: Id): TeamPlace? {
            val index = standings.indexOfFirst { it.teamId == teamId }
            return if (index < 0) null else TeamPlace(standings[index], index + 1, standings.size)
        }
    }
}

/**
 * A team at a glance — the web's `LeagueTeamRecordCard`: its place ("4 of 5",
 * with the division when the league has several), its record in the league's
 * own teaser columns (wins, losses, ties where the league keeps them, points)
 * and its last results as form dots.
 */
@Composable
internal fun TeamRecordCard(
    heading: String,
    place: TeamPlace,
    table: StandingsTableSpec?,
    divisionName: String?,
    onHeadingClick: (() -> Unit)? = null,
    /** The division's rows, for the opponents' marks on a form dot's match card. */
    division: List<Standing> = emptyList(),
    viewerTeams: Set<Id> = setOf(place.standing.teamId),
    zone: ZoneId = ZoneId.systemDefault(),
    onOpenGame: ((Id) -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val unit = table?.scoreUnit ?: StandingsScoreUnit.Points
    val secondary = listOfNotNull(
        stringResource(R.string.leagues_team_position, place.position, place.total),
        divisionName?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (onHeadingClick != null) {
                        Modifier.clickable(
                            onClickLabel = stringResource(R.string.leagues_open_team),
                            role = Role.Button,
                            onClick = onHeadingClick,
                        )
                    } else Modifier,
                )
                .semantics { heading() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(heading, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f, fill = false))
            if (onHeadingClick != null) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
            }
        }
        Text(secondary, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                // Place, record and points as one compact row of stats.
                val showsTies = table != null && StandingsColumn.Draws in table.columns
                val stats = listOfNotNull(
                    stringResource(R.string.leagues_standings_col_rank_name) to StandingsFormat.number(place.standing.rank),
                    stringResource(R.string.leagues_team_record) to StandingsFormat.record(place.standing, showsTies).joinToString("\u2013"),
                    (stringResource(R.string.leagues_team_points) to StandingsFormat.number(place.standing.points)).takeIf { table != null },
                )
                Row(Modifier.fillMaxWidth()) {
                    stats.forEach { (name, value) ->
                        key(name) {
                            Column(
                                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    value,
                                    style = SessionsType.numberLarge.copy(fontFeatureSettings = "tnum"),
                                    color = brand.surfacePrimaryText,
                                    maxLines = 1,
                                )
                                Text(name, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                if (place.standing.form.isNotEmpty()) {
                    val count = place.standing.form.size
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pluralStringResource(R.plurals.leagues_team_form, count, count),
                            style = SessionsType.captionStrong,
                            color = brand.surfacePrimaryTextSubdued,
                            modifier = Modifier.weight(1f),
                        )
                        // The table's own dots: each opens its game's card.
                        FormStrip(
                            standing = place.standing,
                            table = table,
                            division = division.ifEmpty { listOf(place.standing) },
                            viewerTeams = viewerTeams,
                            zone = zone,
                            onOpenGame = onOpenGame,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The season at a glance — the web's `LeagueSeasonCard`: its dates and the
 * games the viewer's team has played. "Games left" needs the team's schedule,
 * which the Overview does not load, so it is left out here.
 */
@Composable
internal fun SeasonCard(dates: String?, played: Int?) {
    if (dates == null && played == null) return
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            stringResource(R.string.leagues_season),
            style = SessionsType.sectionTitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier.semantics { heading() },
        )
        SessionsCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                dates?.let { SeasonRow(stringResource(R.string.leagues_season_dates), it) }
                played?.let { SeasonRow(stringResource(R.string.leagues_season_played), "$it") }
            }
        }
    }
}

@Composable
private fun SeasonRow(label: String, value: String) {
    val brand = LocalBrandTheme.current
    Row(Modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
        Text(value, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, textAlign = TextAlign.End)
    }
}

/** How many players the Overview's roster card lists before linking out. */
private const val OVERVIEW_ROSTER_LIMIT = 8

/**
 * The Overview's roster card — the web's `LeagueRosterCard`: the team's
 * active players, captains first, a Captain tag on each captain, up to
 * [OVERVIEW_ROSTER_LIMIT], then "Whole roster" to the Team page when there
 * are more. Placeholders while [roster] loads; nothing if it failed.
 */
@Composable
internal fun OverviewRosterCard(roster: LoadStatus<TeamDetail>?, onWholeRoster: () -> Unit) {
    if (roster is LoadStatus.Failed) return
    val brand = LocalBrandTheme.current
    val members = (roster as? LoadStatus.Loaded)?.value?.members
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.leagues_roster_see_all),
                    role = Role.Button,
                    onClick = onWholeRoster,
                )
                .semantics { heading() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.leagues_roster),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
        }
        if (members != null && members.isEmpty()) {
            Text(stringResource(R.string.leagues_roster_empty), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            return@Column
        }
        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                if (members == null) {
                    repeat(4) { index ->
                        key(index) {
                            if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                            Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                SkeletonView(Modifier.size(32.dp), brand.radii.roundShape)
                                Spacer(Modifier.width(Spacing.md))
                                SkeletonText(if (index % 2 == 0) 14 else 10, SessionsType.rowSubtitle)
                            }
                        }
                    }
                } else {
                    members.take(OVERVIEW_ROSTER_LIMIT).forEachIndexed { index, member ->
                        key(member.id.raw) {
                            if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                            Row(
                                Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm).semantics(mergeDescendants = true) {},
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(imageUrl = member.photoUrl, initials = leagueInitials(member.name), diameter = 32.dp)
                                Spacer(Modifier.width(Spacing.md))
                                Text(member.name, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                                if (member.role == "captain") {
                                    Pill(stringResource(R.string.leagues_role_captain), brand.surfacePrimaryTextSubdued)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (members != null && members.size > OVERVIEW_ROSTER_LIMIT) {
            SessionsButton(
                stringResource(R.string.leagues_roster_see_all),
                onClick = onWholeRoster,
                variant = ButtonVariant.Secondary,
                fullWidth = false,
            )
        }
    }
}

