package website.sessions.buyer.ui.home.blocks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import website.sessions.buyer.R
import website.sessions.buyer.data.BusinessData
import website.sessions.buyer.data.PlaceMarker
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.data.SessionsRepository
import website.sessions.buyer.data.filterSessionsByLocation
import website.sessions.buyer.data.notEnded
import website.sessions.buyer.ui.schedule.ScheduleDivider
import website.sessions.buyer.ui.schedule.ScheduleRow
import website.sessions.buyer.ui.schedule.ScheduleRowSkeleton
import website.sessions.core.design.ErrorState
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.Spacing
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.loadCachedThenFresh
import website.sessions.core.vocabulary.vocabularyText
import java.time.Instant

/** How many sessions the home page previews under "Up next" (iPhone's `HomeScheduleSlot.previewCount`). */
internal const val UP_NEXT_COUNT = 4

/**
 * The sessions "Up next" previews: the next [count] that haven't ended, at
 * the page's location (with those held nowhere in particular) when it has
 * one, soonest first.
 */
internal fun upNextSessions(
    sessions: List<ScheduleSession>,
    locationId: String?,
    now: Instant,
    count: Int = UP_NEXT_COUNT,
): List<ScheduleSession> =
    filterSessionsByLocation(sessions, locationId)
        .notEnded(now)
        .sortedBy { it.startAt }
        .take(count)

/**
 * The first page of the business's schedule for the home's "Up next" — the
 * same `businessData` read (and cache key) the Schedule tab opens on, so
 * either one draws at once from the other's last load.
 */
class HomeUpNextViewModel(private val repository: SessionsRepository) : ViewModel() {
    private val _status = MutableStateFlow<LoadStatus<BusinessData>>(LoadStatus.Idle)
    val status: StateFlow<LoadStatus<BusinessData>> = _status.asStateFlow()

    /** Loads the schedule; a refetch keeps what's on screen. */
    fun load(handle: String) {
        _status.loadCachedThenFresh(viewModelScope, key = handle) { repository.businessData(handle) }
    }
}

/**
 * The home's "Up next", as both buyer apps draw it in the `schedule` block
 * (iPhone's `HomeScheduleSlot`): the next few sessions grouped by day in the
 * schedule's own rows, with "View schedule" in the section header. A business
 * with nothing coming up says so in one quiet line — unless its schedule is
 * its leagues or bookable times ([hasOtherSchedule]), listed beside it, when
 * the section steps aside.
 */
@Composable
fun HomeUpNext(
    status: LoadStatus<BusinessData>,
    /** The page's location, when it is one location's page; null lists every location's sessions. */
    locationId: String?,
    timezone: String?,
    /** Each location's name and dot by id, on an all-locations page; empty elsewhere. */
    markers: Map<String, PlaceMarker>,
    hasOtherSchedule: Boolean,
    onRetry: () -> Unit,
    /** The tapped session and the whole loaded schedule (the session page's preview reads its other dates there). */
    onOpen: (ScheduleSession, List<ScheduleSession>) -> Unit,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val sessions = status.valueOrNull?.sessions
    val rows = remember(sessions, locationId) {
        sessions?.let { upNextSessions(it, locationId, Instant.now()) }.orEmpty()
    }
    val failed = status is LoadStatus.Failed && sessions == null
    val loading = sessions == null && !failed
    if (!loading && !failed && rows.isEmpty() && hasOtherSchedule) return

    Column(modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HomeSectionHeader(stringResource(R.string.homeblocks_up_next), Modifier.weight(1f))
            TextButton(onClick = onOpenSchedule) {
                Text(
                    stringResource(R.string.homeblocks_view_schedule),
                    style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = brand.accentText,
                )
            }
        }
        AnimatedContent(
            targetState = when {
                loading -> UpNextState.Loading
                failed -> UpNextState.Failed
                rows.isEmpty() -> UpNextState.Empty
                else -> UpNextState.Rows
            },
            label = "home-up-next",
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) },
        ) { state ->
            when (state) {
                UpNextState.Loading -> UpNextSkeleton()
                UpNextState.Failed -> ErrorState(onRetry = onRetry)
                UpNextState.Empty -> Text(
                    vocabularyText().scheduleNoneUpcoming,
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                )
                UpNextState.Rows -> UpNextDays(rows, timezone, markers, onOpen = { onOpen(it, sessions.orEmpty()) })
            }
        }
    }
}

private enum class UpNextState { Loading, Failed, Empty, Rows }

/** The preview as day groups: a day heading a step under "Up next", over one card of that day's rows. */
@Composable
private fun UpNextDays(
    rows: List<ScheduleSession>,
    timezone: String?,
    markers: Map<String, PlaceMarker>,
    onOpen: (ScheduleSession) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val formatters = remember(timezone) { DateFormatters(timezone) }
    val days = remember(rows, timezone) { rows.groupBy { formatters.dayKey(it.startAt) }.values.toList() }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        days.forEach { day ->
            key(day.first().id.raw) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        formatters.dayHeader(day.first().startAt),
                        style = SessionsType.rowTitleStrong,
                        color = brand.surfacePrimaryText,
                        modifier = Modifier.semantics { heading() },
                    )
                    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                        Column {
                            day.forEachIndexed { index, session ->
                                key(session.id.raw) {
                                    if (index > 0) ScheduleDivider()
                                    ScheduleRow(
                                        session = session,
                                        formatters = formatters,
                                        onClick = { onOpen(session) },
                                        place = session.locationId?.raw?.let(markers::get),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "Up next" while it loads: a day heading over a card of two rows, at the loaded sizes. */
@Composable
private fun UpNextSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SkeletonText(18, SessionsType.rowTitleStrong)
        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                ScheduleRowSkeleton()
                ScheduleDivider()
                ScheduleRowSkeleton()
            }
        }
    }
}
