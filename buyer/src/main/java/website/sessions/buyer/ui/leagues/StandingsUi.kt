package website.sessions.buyer.ui.leagues

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.onClick
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import website.sessions.buyer.data.StandingsFormEntry
import website.sessions.buyer.data.StandingsFormSet
import website.sessions.buyer.data.TeamBadgeSpec
import website.sessions.core.design.SkeletonView
import website.sessions.core.util.localizedFormatter
import java.time.Instant
import java.time.ZoneId
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.DivisionAvailability
import website.sessions.buyer.data.LeagueDivision
import website.sessions.buyer.data.Standing
import website.sessions.buyer.data.StandingsColumn
import website.sessions.buyer.data.StandingsPoints
import website.sessions.buyer.data.StandingsResult
import website.sessions.buyer.data.StandingsScoreUnit
import website.sessions.buyer.data.StandingsTableSpec
import website.sessions.buyer.data.StandingsTiebreaker
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.Spacing
import website.sessions.core.model.Id

// region Metrics

/** Every width the table lays out with, shared by the real rows and the skeleton's. */
private object StandingsMetrics {
    /** The legend's tiebreak numbers. */
    val rank = 28.dp
    /** The team's mark and the place badge on its lower trailing edge. */
    val mark = 32.dp
    val markSlot = 40.dp
    val place = 16.dp
    /** The narrowest a stat column gets; a scrolling table widens them so whole columns fill the view. */
    val cell = 36.dp
    /** Space between a right-aligned number and its column's edge. */
    val cellEnd = Spacing.sm
    val dot = 18.dp
    /** Each dot's tap target: wider than the dot, the row's full height. */
    val dotSlot = 24.dp
    val form = dotSlot * 5 + Spacing.md
    /**
     * The pinned mark + name column: about 42% of a phone's table, never under
     * 150dp — so a 412dp phone shows six stat columns (W L T FW FL PTS) unscrolled.
     */
    const val PINNED_SHARE = 0.42f
    val minPinned = 150.dp
    /** The last column's room from the table's edge. */
    val tableEnd = 14.dp
    /** The soft shadow the pinned edge casts over stats scrolled under it, and the fade they pass through. */
    val pinnedShadow = 8.dp
    val pinnedFade = 20.dp
    val minRow = 44.dp
    /** The "…" row between the top five and the viewer's row. */
    val gapRow = 28.dp
    /** The accent bar at the viewer's row's leading edge. */
    val viewerBar = 3.dp
    /** A form dot's match card, its result pill, its marks and set chips. */
    val card = 260.dp
    val cardPill = 24.dp
    val cardMark = 24.dp
    val chip = 22.dp
    /** The legend: three cards side by side from this width; the stepper's circles; abbreviation chips; the forfeit flag. */
    val legendWide = 720.dp
    val step = 24.dp
    val abbreviation = 40.dp
    val flag = 11.dp
    val chevron = 20.dp
}

/** Figures of one width, so a column of numbers lines up. */
private fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

/**
 * How wide the pinned column and each stat column are, and whether the stats
 * scroll. When every stat fits, the team column takes what they leave. When
 * they don't, the team column takes ~44% (never under 150dp) and the stat
 * columns widen just enough that the view ends on a column boundary, so no
 * half-number or clipped header sits at the table's edge.
 */
private data class TableLayout(val pinned: Dp, val scrolls: Boolean, val cell: Dp)

private fun tableLayout(available: Dp, cells: Int, form: Boolean): TableLayout {
    val formWidth = if (form) StandingsMetrics.form else 0.dp
    val stats = StandingsMetrics.cell * cells + formWidth + StandingsMetrics.tableEnd
    val pinnedShare = maxOf(StandingsMetrics.minPinned, available * StandingsMetrics.PINNED_SHARE)
    if (available - stats >= pinnedShare) return TableLayout(available - stats, scrolls = false, StandingsMetrics.cell)
    val viewport = available - pinnedShare - 1.dp
    val whole = (viewport / StandingsMetrics.cell).toInt().coerceIn(1, maxOf(cells, 1))
    return TableLayout(pinnedShare, scrolls = true, cell = maxOf(StandingsMetrics.cell, viewport / whole))
}

// endregion

// region Full table

/**
 * One division's table: a pinned rank + team column and the server's stat
 * columns (then Form, when [showForm]) in one horizontally scrolling region.
 * Every row scrolls on the same [ScrollState], so the header and the rows move
 * together and stay aligned while the team column holds still.
 */
@Composable
internal fun StandingsTable(
    standings: List<Standing>,
    columns: List<StandingsColumn>,
    scoreUnit: StandingsScoreUnit,
    viewerTeams: Set<Id>,
    modifier: Modifier = Modifier,
    showForm: Boolean = true,
    onTeamClick: ((Standing) -> Unit)? = null,
    onOpenGame: ((Id) -> Unit)? = null,
    zone: ZoneId = ZoneId.systemDefault(),
    /** Rows that follow a skipped stretch of the table: a "…" row goes before each. */
    gaps: Set<Id> = emptySet(),
    /** The whole division, for the opponents' marks on a form dot's match card. */
    division: List<Standing> = standings,
    /** A last row inside the card, as a list's footer action sits in the list. */
    footer: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val scroll = rememberScrollState()
    val teams = remember(division) { division.associateBy { it.teamId } }
    val form = FormContext(StandingsFormat.showsSets(columns), viewerTeams, zone, onOpenGame, teams)
    SessionsCard(modifier.fillMaxWidth(), padding = 0.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val layout = tableLayout(maxWidth, columns.size, showForm)
            Column {
                StandingsHeaderRow(columns, scoreUnit, showForm, layout, scroll)
                if (standings.isEmpty()) {
                    HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                    Text(
                        stringResource(R.string.leagues_standings_empty),
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        modifier = Modifier.padding(Spacing.lg),
                    )
                }
                standings.forEach { standing ->
                    key(standing.teamId.raw) {
                        HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                        if (standing.teamId in gaps) {
                            GapRow(layout)
                            HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                        }
                        StandingsBodyRow(standing, columns, scoreUnit, showForm, standing.teamId in viewerTeams, layout, scroll, onTeamClick, form)
                    }
                }
                if (footer != null) {
                    HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                    footer()
                }
            }
        }
    }
}

/** A row's frame: the pinned column, the divider beside it while the stats overflow, and the scrolling cells. */
@Composable
private fun TableRow(
    layout: TableLayout,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    pinnedModifier: Modifier = Modifier,
    pinned: @Composable RowScope.() -> Unit,
    cells: @Composable RowScope.() -> Unit,
    /** The row's own opaque colour, for the fade over stats scrolled under the pinned column. */
    fade: Color = LocalBrandTheme.current.surfacePrimaryBackground,
) {
    val brand = LocalBrandTheme.current
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Row(
            pinnedModifier
                .width(layout.pinned)
                .fillMaxHeight()
                .heightIn(min = StandingsMetrics.minRow)
                .padding(start = Spacing.md, end = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            content = pinned,
        )
        if (layout.scrolls) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(brand.surfacePrimaryBorder))
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            // horizontalScroll clips to this box, so nothing shows past the pinned edge.
            Row(
                Modifier.fillMaxHeight().horizontalScroll(scroll).padding(end = StandingsMetrics.tableEnd - StandingsMetrics.cellEnd),
                verticalAlignment = Alignment.CenterVertically,
                content = cells,
            )
            if (layout.scrolls) {
                val scrolled by remember(scroll) { derivedStateOf { scroll.value > 0 } }
                if (scrolled) {
                    // Stats sliding under the pinned column fade out into the row's own
                    // colour, then a soft shadow, so a half digit at the edge reads as
                    // scrolled rather than broken.
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .width(StandingsMetrics.pinnedFade)
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(fade, fade, fade.copy(alpha = 0f)))),
                    )
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .width(StandingsMetrics.pinnedShadow)
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(brand.surfacePrimaryText.copy(alpha = 0.10f), Color.Transparent))),
                    )
                }
            }
        }
    }
}

@Composable
private fun StandingsHeaderRow(
    columns: List<StandingsColumn>,
    scoreUnit: StandingsScoreUnit,
    showForm: Boolean,
    layout: TableLayout,
    scroll: ScrollState,
) {
    val brand = LocalBrandTheme.current
    val style = SessionsType.captionStrong
    TableRow(
        layout,
        scroll,
        pinned = {
            HeaderCell(StandingsFormat.RANK_LABEL, StandingsMetrics.markSlot, TextAlign.Center)
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.leagues_standings_team), style = style, color = brand.surfacePrimaryTextSubdued)
        },
        cells = {
            columns.forEach { column ->
                key(column) { HeaderCell(StandingsFormat.label(column, scoreUnit), layout.cell, TextAlign.End, end = StandingsMetrics.cellEnd) }
            }
            if (showForm) HeaderCell(StandingsFormat.FORM_LABEL, StandingsMetrics.form, TextAlign.Center)
        },
    )
}

/** A column header: the abbreviation on screen, the full name to a screen reader. */
@Composable
private fun HeaderCell(label: StandingsFormat.ColumnLabel, width: Dp, align: TextAlign, end: Dp = 0.dp) {
    val brand = LocalBrandTheme.current
    val name = stringResource(label.name)
    Text(
        stringResource(label.abbreviation),
        style = SessionsType.captionStrong,
        color = brand.surfacePrimaryTextSubdued,
        textAlign = align,
        maxLines = 1,
        modifier = Modifier.width(width).padding(end = end).semantics { contentDescription = name },
    )
}

/** The "…" between the top of the table and the viewer's row further down. */
@Composable
private fun GapRow(layout: TableLayout) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .width(layout.pinned)
            .heightIn(min = StandingsMetrics.gapRow)
            .padding(start = Spacing.md)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text("…", style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.width(StandingsMetrics.markSlot), textAlign = TextAlign.Center)
    }
}

/**
 * One team's row. A screen reader hears the whole row as one phrase on the
 * team cell — "Place 4, The Digletts, your team, 5 wins, 4 losses, 10 ranking
 * points" — and then each form dot; the bare numbers aren't read on their own.
 * The viewer's row is a full-width accent band with an accent bar at its
 * leading edge.
 */
@Composable
private fun StandingsBodyRow(
    standing: Standing,
    columns: List<StandingsColumn>,
    scoreUnit: StandingsScoreUnit,
    showForm: Boolean,
    isViewer: Boolean,
    layout: TableLayout,
    scroll: ScrollState,
    onTeamClick: ((Standing) -> Unit)?,
    form: FormContext,
) {
    val brand = LocalBrandTheme.current
    val style = SessionsType.rowSubtitle.tabular()
    val spoken = spokenRow(standing, columns, scoreUnit, isViewer)
    val bar = brand.accent
    val rowColour = if (isViewer) brand.accent.copy(alpha = 0.1f).compositeOver(brand.surfacePrimaryBackground) else brand.surfacePrimaryBackground
    TableRow(
        layout,
        scroll,
        fade = rowColour,
        modifier = Modifier
            .background(if (isViewer) brand.accent.copy(alpha = 0.1f) else Color.Transparent)
            .drawBehind {
                if (isViewer) {
                    val width = StandingsMetrics.viewerBar.toPx()
                    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                    drawRect(bar, topLeft = Offset(x, 0f), size = Size(width, size.height))
                }
            },
        pinnedModifier = (if (onTeamClick != null) Modifier.clickable(role = Role.Button) { onTeamClick(standing) } else Modifier)
            .clearAndSetSemantics { contentDescription = spoken },
        pinned = {
            TeamMark(standing, isViewer)
            Spacer(Modifier.width(Spacing.sm))
            TeamName(standing.teamName, isViewer, linked = onTeamClick != null)
        },
        cells = {
            columns.forEach { column ->
                key(column) {
                    Text(
                        StandingsFormat.value(standing, column),
                        style = if (column == StandingsColumn.Points) style.copy(fontWeight = FontWeight.SemiBold) else style,
                        color = brand.surfacePrimaryText,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        // Read on the team cell's phrase instead.
                        modifier = Modifier.width(layout.cell).padding(end = StandingsMetrics.cellEnd).clearAndSetSemantics { },
                    )
                }
            }
            if (showForm) FormCell(standing, form)
        },
    )
}

/** "Place 4, The Digletts, your team, 5 wins, 4 losses, 10 ranking points…" */
@Composable
private fun spokenRow(standing: Standing, columns: List<StandingsColumn>, unit: StandingsScoreUnit, isViewer: Boolean): String {
    val parts = mutableListOf(stringResource(R.string.leagues_standings_place_team, StandingsFormat.number(standing.rank), standing.teamName))
    if (isViewer) parts += stringResource(R.string.leagues_standings_your_team)
    StandingsFormat.spokenStats(standing, columns, unit).forEach { stat ->
        parts += when (stat) {
            is StandingsFormat.SpokenStat.Count ->
                pluralStringResource(stat.plural, StandingsFormat.pluralQuantity(stat.value), StandingsFormat.number(stat.value))
            is StandingsFormat.SpokenStat.Difference ->
                stringResource(R.string.leagues_standings_spoken_difference, stringResource(stat.name), StandingsFormat.signed(stat.value))
        }
    }
    return parts.joinToString(", ")
}

/**
 * The team's name, over two lines before it ellipsizes: other teams' names
 * are links in the accent, the viewer's own is semibold primary text.
 */
@Composable
private fun RowScope.TeamName(name: String, isViewer: Boolean, linked: Boolean) {
    val brand = LocalBrandTheme.current
    Text(
        name,
        style = if (isViewer) SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold) else SessionsType.rowSubtitle,
        color = if (linked && !isViewer) brand.accentText else brand.surfacePrimaryText,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(vertical = Spacing.xs),
    )
}

/**
 * The team's mark with its place in a small round badge on the lower
 * trailing edge: the surface with a hairline, or the accent on the viewer's row.
 */
@Composable
private fun TeamMark(standing: Standing, isViewer: Boolean) {
    Box(Modifier.size(StandingsMetrics.markSlot)) {
        Box(Modifier.align(Alignment.Center)) { TeamMarkImage(standing.badge, standing.iconUrl, StandingsMetrics.mark) }
        PlaceBadge(standing.rank, isViewer, Modifier.align(Alignment.BottomEnd))
    }
}

/** A team's icon, else its abbreviation on its colours, else its initials on a quiet wash that reads on any row. */
@Composable
private fun TeamMarkImage(badge: TeamBadgeSpec, iconUrl: String?, size: Dp) {
    val brand = LocalBrandTheme.current
    when {
        iconUrl != null -> AsyncImage(
            model = iconUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(brand.radii.roundShape),
        )
        // The match rows' own badge: the team's colours, or its hashed backdrop.
        else -> TeamBadge(badge.copy(label = badge.label.take(if (size < StandingsMetrics.mark) 2 else 4)), size)
    }
}

@Composable
private fun PlaceBadge(rank: Int, isViewer: Boolean, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Box(
        modifier
            .defaultMinSize(minWidth = StandingsMetrics.place, minHeight = StandingsMetrics.place)
            .clip(brand.radii.roundShape)
            .background(if (isViewer) brand.accent else brand.surfacePrimaryBackground)
            .border(1.dp, if (isViewer) brand.accent else brand.surfacePrimaryBorder, brand.radii.roundShape)
            .padding(horizontal = Spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            StandingsFormat.number(rank),
            style = SessionsType.micro.copy(fontWeight = FontWeight.Bold).tabular(),
            color = if (isViewer) brand.accentOn else brand.surfacePrimaryText,
            maxLines = 1,
        )
    }
}

/** What every form dot in a table needs: how to word its score, whose games it may open, the business's day, and the division's teams. */
private data class FormContext(
    val showsSets: Boolean,
    val viewerTeams: Set<Id>,
    val zone: ZoneId,
    val onOpenGame: ((Id) -> Unit)?,
    val teams: Map<Id, Standing> = emptyMap(),
)

/** The last five games as lettered dots, oldest first; each opens its game's card. */
@Composable
private fun FormCell(standing: Standing, form: FormContext) {
    Row(
        Modifier.width(StandingsMetrics.form).fillMaxHeight().padding(start = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        standing.form.forEachIndexed { index, entry -> key(index) { FormDot(entry, standing, form) } }
    }
}

/**
 * A team's last five games as the table's own dots, outside the table (the
 * team page's record): each opens the same match card.
 */
@Composable
internal fun FormStrip(
    standing: Standing,
    table: StandingsTableSpec?,
    division: List<Standing>,
    viewerTeams: Set<Id>,
    zone: ZoneId,
    onOpenGame: ((Id) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val teams = remember(division) { division.associateBy { it.teamId } }
    val form = FormContext(StandingsFormat.showsSets(StandingsFormat.columns(table)), viewerTeams, zone, onOpenGame, teams)
    Row(modifier.height(StandingsMetrics.minRow), verticalAlignment = Alignment.CenterVertically) {
        standing.form.forEachIndexed { index, entry -> key(index) { FormDot(entry, standing, form) } }
    }
}

/** "Won 2–1" and "vs Calm Yo Tips · Oct 8" — the dot's spoken label. */
@Composable
private fun formLines(entry: StandingsFormEntry, form: FormContext): Pair<String, String?> {
    val summary = StandingsFormat.formSummary(entry, form.showsSets)
    val result = stringResource(summary.result)
    val first = summary.score?.let { stringResource(R.string.leagues_standings_form_summary, result, it) } ?: result
    val day = formDay(entry, form)
    val second = when {
        entry.opponentName != null && day != null -> stringResource(R.string.leagues_standings_form_versus, entry.opponentName, day)
        else -> day
    }
    return first to second
}

@Composable
private fun formDay(entry: StandingsFormEntry, form: FormContext): String? {
    val locale = LocalConfiguration.current.locales[0]
    return entry.playedAt?.let { localizedFormatter("MMMd", form.zone, locale).format(it) }
}

/** A result's colour: positive, critical, or subdued for a tie. */
@Composable
private fun resultTone(result: StandingsResult): Color {
    val brand = LocalBrandTheme.current
    return when (result) {
        StandingsResult.Win -> brand.positive
        StandingsResult.Loss -> brand.critical
        StandingsResult.Draw -> brand.surfacePrimaryTextSubdued
    }
}

/** A result's lettered dot: the tint of its colour, the letter in that colour mixed 35% toward the text (4.5:1 in both themes). */
@Composable
private fun ResultDot(result: StandingsResult, size: Dp, style: TextStyle = SessionsType.micro.copy(fontWeight = FontWeight.Bold)) {
    val brand = LocalBrandTheme.current
    val tone = resultTone(result)
    Box(Modifier.size(size).background(tone.copy(alpha = 0.16f), brand.radii.roundShape), contentAlignment = Alignment.Center) {
        Text(stringResource(StandingsFormat.result(result).abbreviation), style = style, color = lerp(tone, brand.surfacePrimaryText, 0.35f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormDot(entry: StandingsFormEntry, team: Standing, form: FormContext) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    val tooltip = rememberTooltipState(isPersistent = true)
    val (first, second) = formLines(entry, form)
    val sessionId = entry.sessionId
    val canOpen = form.onOpenGame != null && sessionId != null && StandingsFormat.canOpenGame(entry, team.teamId, form.viewerTeams)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        state = tooltip,
        tooltip = {
            RichTooltip(
                caretSize = TooltipDefaults.caretSize,
                shape = brand.radii.nested.mdShape,
                colors = TooltipDefaults.richTooltipColors(
                    containerColor = brand.surfacePrimaryBackground,
                    contentColor = brand.surfacePrimaryText,
                    titleContentColor = brand.surfacePrimaryText,
                    actionContentColor = brand.accentText,
                ),
            ) {
                MatchCard(
                    entry = entry,
                    team = team,
                    form = form,
                    onOpen = if (canOpen) {
                        {
                            tooltip.dismiss()
                            if (sessionId != null) form.onOpenGame?.invoke(sessionId)
                        }
                    } else null,
                )
            }
        },
    ) {
        Box(
            Modifier
                .width(StandingsMetrics.dotSlot)
                .fillMaxHeight()
                .clickable(role = Role.Button) { scope.launch { tooltip.show() } }
                .clearAndSetSemantics {
                    contentDescription = listOfNotNull(first, second).joinToString(", ")
                    onClick { scope.launch { tooltip.show() }; true }
                },
            contentAlignment = Alignment.Center,
        ) {
            ResultDot(entry.result, StandingsMetrics.dot)
        }
    }
}

/**
 * A form dot's game as a small card: the result pill, word and day; the row's
 * team then the opponent, each with its mark, set chips and total (the
 * winner semibold, a forfeit tagged); and "Open game" when the viewer played it.
 */
@Composable
private fun MatchCard(entry: StandingsFormEntry, team: Standing, form: FormContext, onOpen: (() -> Unit)?) {
    val brand = LocalBrandTheme.current
    val card = StandingsFormat.matchCard(entry, form.showsSets)
    val summary = StandingsFormat.formSummary(entry, form.showsSets)
    val opponent = entry.opponentId?.let(form.teams::get)
    val opponentName = entry.opponentName ?: opponent?.teamName ?: ""
    Column(Modifier.width(StandingsMetrics.card - Spacing.lg * 2).padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ResultDot(entry.result, StandingsMetrics.cardPill, SessionsType.captionStrong)
            Text(
                stringResource(summary.result),
                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                color = brand.surfacePrimaryText,
                modifier = Modifier.weight(1f),
            )
            formDay(entry, form)?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
        }
        CardSideRow(team.badge, team.iconUrl, team.teamName, card.team)
        CardSideRow(
            opponent?.badge ?: TeamBadgeSpec(initialsOf(opponentName), null, null, seed = opponentName),
            opponent?.iconUrl,
            opponentName,
            card.opponent,
        )
        if (onOpen != null) {
            HorizontalDivider(color = brand.surfacePrimaryBorder)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StandingsMetrics.minRow)
                    .clickable(role = Role.Button, onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.leagues_standings_form_open),
                    style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                    color = brand.accentText,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.accentText)
            }
        }
    }
}

@Composable
private fun CardSideRow(badge: TeamBadgeSpec, iconUrl: String?, name: String, side: StandingsFormat.CardSide) {
    val brand = LocalBrandTheme.current
    val weight = if (side.winner) FontWeight.SemiBold else FontWeight.Normal
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        TeamMarkImage(badge, iconUrl, StandingsMetrics.cardMark)
        // The name takes what the chips and total leave, on one line; they never shrink.
        Text(
            name,
            style = SessionsType.rowSubtitle.copy(fontWeight = weight),
            color = brand.surfacePrimaryText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = true),
        )
        if (side.forfeited) {
            Text(
                stringResource(R.string.leagues_standings_form_forfeit_tag),
                style = SessionsType.micro.copy(fontWeight = FontWeight.SemiBold),
                color = lerp(brand.critical, brand.surfacePrimaryText, 0.35f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .background(brand.critical.copy(alpha = 0.12f), brand.radii.roundShape)
                    .padding(horizontal = Spacing.xs + 2.dp, vertical = 1.dp),
            )
        }
        side.chips.forEach { chip ->
            Text(
                StandingsFormat.number(chip.points),
                style = SessionsType.caption.copy(fontWeight = if (chip.higher) FontWeight.Bold else FontWeight.Normal).tabular(),
                color = brand.surfacePrimaryText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .background(brand.surfacePrimaryText.copy(alpha = 0.06f), brand.radii.nested.xsShape)
                    .defaultMinSize(minWidth = StandingsMetrics.chip)
                    .padding(horizontal = Spacing.xs, vertical = 2.dp),
            )
        }
        side.total?.let {
            Text(
                StandingsFormat.number(it),
                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.Bold).tabular(),
                color = brand.surfacePrimaryText,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.defaultMinSize(minWidth = StandingsMetrics.chip),
            )
        }
    }
}

/** The full table's loading state: the same rows and cells, as placeholders. */
@Composable
internal fun StandingsTableSkeleton(rows: Int = 6, cells: Int = 6, showForm: Boolean = true, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val scroll = rememberScrollState()
    SessionsCard(modifier.fillMaxWidth(), padding = 0.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val layout = tableLayout(maxWidth, cells, showForm)
            Column {
                TableRow(
                    layout,
                    scroll,
                    pinned = {
                        HeaderCell(StandingsFormat.RANK_LABEL, StandingsMetrics.markSlot, TextAlign.Center)
                        Spacer(Modifier.width(Spacing.sm))
                        SkeletonText(4, SessionsType.captionStrong)
                    },
                    cells = {
                        repeat(cells) { index -> key(index) { Box(Modifier.width(layout.cell).padding(end = StandingsMetrics.cellEnd), Alignment.CenterEnd) { SkeletonText(2, SessionsType.captionStrong) } } }
                        if (showForm) Box(Modifier.width(StandingsMetrics.form), Alignment.Center) { SkeletonText(4, SessionsType.captionStrong) }
                    },
                )
                repeat(rows) { row ->
                    key(row) {
                        HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                        TableRow(
                            layout,
                            scroll,
                            pinned = {
                                Box(Modifier.size(StandingsMetrics.markSlot)) {
                                    SkeletonView(Modifier.size(StandingsMetrics.mark), brand.radii.roundShape)
                                }
                                Spacer(Modifier.width(Spacing.sm))
                                SkeletonText(if (row % 2 == 0) 14 else 10, SessionsType.rowSubtitle)
                            },
                            cells = {
                                repeat(cells) { index ->
                                    key(index) { Box(Modifier.width(layout.cell).padding(end = StandingsMetrics.cellEnd), Alignment.CenterEnd) { SkeletonText(1, SessionsType.rowSubtitle) } }
                                }
                                if (showForm) {
                                    Box(Modifier.width(StandingsMetrics.form).padding(start = Spacing.md)) { SkeletonText(9, SessionsType.rowSubtitle) }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

// endregion

// region Legend

/**
 * One legend under every division's table, as three cards drawn from the
 * league's [StandingsTableSpec]: what each result is worth, the tiebreak
 * steps, and what each shown column means. Side by side when wide, stacked
 * on a phone.
 */
@Composable
internal fun StandingsLegend(table: StandingsTableSpec, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= StandingsMetrics.legendWide) {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                PointsCard(table, Modifier.weight(1f).fillMaxHeight())
                TiesCard(table, Modifier.weight(1f).fillMaxHeight())
                ColumnsCard(table, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                PointsCard(table)
                TiesCard(table)
                ColumnsCard(table)
            }
        }
    }
}

@Composable
private fun LegendCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(modifier.fillMaxWidth(), padding = Spacing.md) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(title, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

/** "How points work": a tile per result — its dot, its name, and what it's worth, large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PointsCard(table: StandingsTableSpec, modifier: Modifier = Modifier) {
    LegendCard(stringResource(R.string.leagues_standings_legend_points), modifier) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            maxItemsInEachRow = 3,
        ) {
            StandingsFormat.pointsTiles(table).forEach { tile -> key(tile.kind) { PointsTile(tile, Modifier.weight(1f)) } }
        }
    }
}

@Composable
private fun PointsTile(tile: StandingsFormat.PointsTile, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val label = stringResource(
        when (tile.kind) {
            StandingsFormat.PointsTileKind.Win -> R.string.leagues_standings_tile_win
            StandingsFormat.PointsTileKind.Draw -> R.string.leagues_standings_tile_draw
            StandingsFormat.PointsTileKind.Loss -> R.string.leagues_standings_tile_loss
            StandingsFormat.PointsTileKind.ForfeitWin -> R.string.leagues_standings_tile_forfeit_win
            StandingsFormat.PointsTileKind.ForfeitLoss -> R.string.leagues_standings_tile_forfeit_loss
        },
    )
    val value = StandingsFormat.signed(tile.points)
    val valueColor = when {
        tile.points > 0 -> lerp(brand.positive, brand.surfacePrimaryText, 0.2f)
        tile.points < 0 -> lerp(brand.critical, brand.surfacePrimaryText, 0.2f)
        else -> brand.surfacePrimaryTextSubdued
    }
    Column(
        modifier
            .background(brand.surfacePrimaryText.copy(alpha = 0.04f), brand.radii.nested.smShape)
            .padding(Spacing.sm)
            .clearAndSetSemantics { contentDescription = "$label, $value" },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        when (tile.kind) {
            StandingsFormat.PointsTileKind.Win -> ResultDot(StandingsResult.Win, StandingsMetrics.dot)
            StandingsFormat.PointsTileKind.Draw -> ResultDot(StandingsResult.Draw, StandingsMetrics.dot)
            StandingsFormat.PointsTileKind.Loss -> ResultDot(StandingsResult.Loss, StandingsMetrics.dot)
            StandingsFormat.PointsTileKind.ForfeitWin -> FlagDot(StandingsResult.Win)
            StandingsFormat.PointsTileKind.ForfeitLoss -> FlagDot(StandingsResult.Loss)
        }
        Text(label, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 2)
        Text(value, style = SessionsType.numberMedium.tabular(), color = valueColor)
    }
}

/** A forfeit's dot: the result's tint with a small flag. */
@Composable
private fun FlagDot(result: StandingsResult) {
    val brand = LocalBrandTheme.current
    val tone = resultTone(result)
    Box(Modifier.size(StandingsMetrics.dot).background(tone.copy(alpha = 0.16f), brand.radii.roundShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Flag, contentDescription = null, tint = lerp(tone, brand.surfacePrimaryText, 0.35f), modifier = Modifier.size(StandingsMetrics.flag))
    }
}

/** "Breaking ties": a numbered stepper, a thin line joining the steps, each a title and a help line. */
@Composable
private fun TiesCard(table: StandingsTableSpec, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    LegendCard(stringResource(R.string.leagues_standings_legend_ties), modifier) {
        Column {
            table.tiebreakers.forEachIndexed { index, tiebreaker ->
                key(tiebreaker) {
                    val last = index == table.tiebreakers.lastIndex
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Column(Modifier.width(StandingsMetrics.step), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(StandingsMetrics.step)
                                    .border(1.dp, brand.surfacePrimaryBorder, brand.radii.roundShape)
                                    .clearAndSetSemantics { },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${index + 1}", style = SessionsType.captionStrong.tabular(), color = brand.surfacePrimaryText)
                            }
                            if (!last) Box(Modifier.width(1.dp).weight(1f).background(brand.surfacePrimaryBorder))
                        }
                        Spacer(Modifier.width(Spacing.sm))
                        Column(
                            Modifier.padding(bottom = if (last) 0.dp else Spacing.md).semantics(mergeDescendants = true) { },
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                stringResource(StandingsFormat.tiebreakerTitle(tiebreaker, table.scoreUnit)),
                                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                                color = brand.surfacePrimaryText,
                            )
                            Text(
                                stringResource(StandingsFormat.tiebreakerHelp(tiebreaker, table.scoreUnit)),
                                style = SessionsType.caption,
                                color = brand.surfacePrimaryTextSubdued,
                            )
                        }
                    }
                }
            }
        }
        Text(stringResource(R.string.leagues_standings_ties_still_level), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
    }
}

/** "What the columns mean": a two-column grid of abbreviation chips and full names. */
@Composable
private fun ColumnsCard(table: StandingsTableSpec, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val labels = table.columns.map { StandingsFormat.label(it, table.scoreUnit) } + StandingsFormat.FORM_LABEL
    LegendCard(stringResource(R.string.leagues_standings_legend_columns), modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            labels.chunked(2).forEachIndexed { row, pair ->
                key(row) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        pair.forEach { label ->
                            Row(
                                Modifier.weight(1f).semantics(mergeDescendants = true) { },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            ) {
                                Text(
                                    stringResource(label.abbreviation),
                                    style = SessionsType.captionStrong.copy(fontFamily = FontFamily.Monospace),
                                    color = brand.surfacePrimaryText,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .background(brand.surfacePrimaryText.copy(alpha = 0.06f), brand.radii.roundShape)
                                        .defaultMinSize(minWidth = StandingsMetrics.abbreviation)
                                        .padding(horizontal = Spacing.xs + 2.dp, vertical = 2.dp)
                                        .clearAndSetSemantics { },
                                )
                                Text(stringResource(label.name), style = SessionsType.caption, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// endregion

// region Overview teaser

/**
 * The overview's standings: the viewer's division (else the first), its top
 * five and the viewer's own row below them, W L [T] PTS, then "Full standings".
 */
@Composable
internal fun StandingsTeaser(
    divisions: List<LeagueDivision>,
    table: StandingsTableSpec?,
    viewerTeams: Set<Id>,
    viewerDivisions: Set<Id>,
    onFullStandings: () -> Unit,
    onTeamClick: ((Standing) -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val division = StandingsFormat.teaserDivision(divisions, viewerDivisions) ?: return
    val columns = StandingsFormat.teaserColumns(table)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(stringResource(R.string.leagues_tab_standings))
        if (divisions.size > 1 && division.name.isNotBlank()) {
            Text(division.name, style = SessionsType.captionStrong, color = brand.surfacePrimaryTextSubdued)
        }
        val rows = StandingsFormat.teaserRows(division.standings, viewerTeams)
        StandingsTable(
            standings = rows,
            columns = columns,
            scoreUnit = table?.scoreUnit ?: StandingsScoreUnit.Points,
            viewerTeams = viewerTeams,
            showForm = false,
            onTeamClick = onTeamClick,
            gaps = StandingsFormat.teaserGaps(division.standings, rows),
            division = division.standings,
            footer = { FooterLink(stringResource(R.string.leagues_standings_full), onFullStandings) },
        )
    }
}

/** The teaser card's footer row: a centred link with a chevron, as a list's footer action. */
@Composable
private fun FooterLink(text: String, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = StandingsMetrics.minRow)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold), color = brand.accentText)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(StandingsMetrics.chevron))
    }
}

// endregion

// region Preview

/** OSSC-like volleyball: W L T FW FL PTS SW SL +/-, forfeits worth points, ties allowed. */
internal object StandingsPreviewData {
    val table = StandingsTableSpec(
        columns = listOf(
            StandingsColumn.Wins, StandingsColumn.Losses, StandingsColumn.Draws, StandingsColumn.ForfeitWins,
            StandingsColumn.ForfeitLosses, StandingsColumn.Points, StandingsColumn.SetsWon, StandingsColumn.SetsLost,
            StandingsColumn.SetDifference,
        ),
        scoreUnit = StandingsScoreUnit.Points,
        points = StandingsPoints(win = 3, draw = 1, loss = 0, forfeitWin = 3, forfeitLoss = -1),
        tiebreakers = listOf(StandingsTiebreaker.HeadToHead, StandingsTiebreaker.Wins, StandingsTiebreaker.SetDifference),
        custom = true,
    )

    private val W = StandingsResult.Win
    private val L = StandingsResult.Loss
    private val T = StandingsResult.Draw

    private fun division(id: String, name: String, teams: List<String>): LeagueDivision {
        // Rows from the top down: wins fall, losses climb, the sixth and seventh tie on everything.
        val rows = teams.mapIndexed { index, team ->
            val wins = (teams.size - index).coerceAtMost(10) - 1
            val losses = index.coerceAtMost(9)
            val draws = if (index % 4 == 1) 1 else 0
            val forfeitLosses = if (index == teams.size - 1) 1 else 0
            val setsWon = wins * 2 + draws
            val setsLost = losses * 2 + draws
            Standing(
                teamId = Id("$id-$index"),
                teamName = team,
                wins = wins,
                losses = losses,
                played = wins + losses + draws,
                draws = draws,
                forfeitWins = if (index == 2) 1 else 0,
                forfeitLosses = forfeitLosses,
                points = wins * 3 + draws - forfeitLosses,
                setsWon = setsWon,
                setsLost = setsLost,
                form = listOf(W, L, T, W, L, W, W, L).drop(index % 4).take(5).mapIndexed { game, result ->
                    val opponent = (index + game + 1) % teams.size
                    val (sets, conceded) = when (result) { StandingsResult.Win -> 2 to 1; StandingsResult.Loss -> 0 to 2; StandingsResult.Draw -> 1 to 1 }
                    StandingsFormEntry(
                        result = result,
                        sessionId = Id("$id-game-$index-$game"),
                        opponentId = Id("$id-$opponent"),
                        opponentName = teams[opponent],
                        setsFor = sets,
                        setsAgainst = conceded,
                        forfeit = index == teams.size - 1 && game == 0 && result == L,
                        sets = when (result) {
                            StandingsResult.Win -> listOf(StandingsFormSet(25, 21), StandingsFormSet(19, 25), StandingsFormSet(15, 11))
                            StandingsResult.Loss -> listOf(StandingsFormSet(18, 25), StandingsFormSet(22, 25))
                            StandingsResult.Draw -> listOf(StandingsFormSet(25, 23), StandingsFormSet(20, 25))
                        },
                        playedAt = Instant.parse("2026-10-01T23:00:00Z").plusSeconds(7L * 86_400 * game),
                    )
                },
                // Every third team picked colours; the rest show the hashed backdrop.
                badge = TeamBadgeSpec(
                    team.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase(),
                    listOf("#1D4ED8", null, null)[index % 3],
                    null,
                    seed = team,
                ),
            )
        }
        var rank = 0
        val ranked = rows.mapIndexed { index, row ->
            if (index == 0 || row.points != rows[index - 1].points || row.setDifference != rows[index - 1].setDifference) rank = index + 1
            row.copy(rank = rank)
        }
        return LeagueDivision(Id(id), name, DivisionAvailability.of("closed", true, false, false, false), ranked.map { it.teamId }.toSet(), ranked)
    }

    val divisions = listOf(
        division(
            "adv",
            "Advanced",
            listOf("Block Party", "Dig Deep", "Net Results", "Kiss My Ace", "Setters of Catan", "Spike Lee", "Sets on the Beach"),
        ),
        division(
            "int",
            "Intermediate",
            listOf(
                "Bump Set Rum", "Hit for Brains", "Pass Out", "Sandy Cheeks", "The Dinks", "Volley Llamas",
                "Ace Ventura", "Serve-ivors", "No Diggity", "Block Busters", "Can't Touch This", "Unforced Errors",
            ),
        ),
    )

    val viewerTeams = setOf(Id("int-8"))
}

@Preview(name = "Standings — OSSC volleyball", showBackground = true, widthDp = 360, heightDp = 1800)
@Composable
private fun StandingsPreview() {
    CompositionLocalProvider(LocalBrandTheme provides BrandTheme.Neutral) {
        Column(Modifier.background(LocalBrandTheme.current.surfacePrimaryBackground).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            StandingsTeaser(
                divisions = StandingsPreviewData.divisions,
                table = StandingsPreviewData.table,
                viewerTeams = StandingsPreviewData.viewerTeams,
                viewerDivisions = setOf(Id("int")),
                onFullStandings = {},
                onTeamClick = {},
            )
            StandingsPreviewData.divisions.forEach { division ->
                key(division.id.raw) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SectionHeader(division.name)
                        StandingsTable(
                            division.standings,
                            StandingsPreviewData.table.columns,
                            StandingsPreviewData.table.scoreUnit,
                            StandingsPreviewData.viewerTeams,
                            onTeamClick = {},
                            onOpenGame = {},
                        )
                    }
                }
            }
            StandingsLegend(StandingsPreviewData.table)
        }
    }
}

@Preview(name = "Standings — loading", showBackground = true, widthDp = 360)
@Composable
private fun StandingsSkeletonPreview() {
    StandingsTableSkeleton()
}

// endregion
