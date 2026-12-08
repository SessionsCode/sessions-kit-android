package website.sessions.buyer.ui.schedule

import website.sessions.core.graphql.cachingResponses
import website.sessions.core.util.loadCachedThenFresh
import website.sessions.core.util.rethrowIfCancellation
import androidx.lifecycle.ViewModel
import java.time.Instant
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import website.sessions.buyer.app.LocationSelections
import website.sessions.buyer.data.BusinessData
import website.sessions.buyer.data.filterSessionsByLocation
import website.sessions.buyer.data.notEnded
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.data.SessionsRepository
import website.sessions.core.util.LoadStatus

/**
 * Drives the Schedule tab: loads the business bundle once per handle and holds
 * the client-side filter selections (by name) the UI and [FilterSheet] mutate.
 * The Kotlin counterpart to the iOS `ScheduleViewModel`.
 */
class ScheduleViewModel(
    private val repository: SessionsRepository,
    /** The business's location-switcher pick, shared with its home page (per-location pages). */
    private val locationSelections: LocationSelections = LocationSelections(),
    /** The clock that decides which sessions have ended; tests pin it. */
    private val now: () -> Instant = Instant::now,
) : ViewModel() {

    /**
     * The location picked in the switcher at [handle] (null: all locations).
     * With per-location pages on it filters the schedule by location id in
     * place of the filter sheet's location facet.
     */
    fun selectedLocation(handle: String): StateFlow<String?> = locationSelections.flow(handle)

    fun selectLocation(handle: String, locationId: String?) = locationSelections.select(handle, locationId)

    private val _state = MutableStateFlow<LoadStatus<BusinessData>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<BusinessData>> = _state.asStateFlow()

    /** True while a pull-to-refresh fetch is in flight; the list stays on screen. */
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _selectedLocations = MutableStateFlow<Set<String>>(emptySet())
    val selectedLocations: StateFlow<Set<String>> = _selectedLocations.asStateFlow()

    private val _selectedInstructors = MutableStateFlow<Set<String>>(emptySet())
    val selectedInstructors: StateFlow<Set<String>> = _selectedInstructors.asStateFlow()

    private val _selectedActivities = MutableStateFlow<Set<String>>(emptySet())
    val selectedActivities: StateFlow<Set<String>> = _selectedActivities.asStateFlow()

    /** Fetch the business bundle. Reloads on retry and when the handle changes. */
    fun load(handle: String) {
        // The schedule kept from the last visit draws at once and refreshes in place.
        _state.loadCachedThenFresh(viewModelScope, key = handle) { repository.businessData(handle) }
    }

    /** Re-fetch while keeping the loaded schedule; a failure leaves it in place. */
    fun refresh(handle: String) {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            try {
                _state.value = LoadStatus.Loaded(cachingResponses { repository.businessData(handle) })
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (_state.value !is LoadStatus.Loaded) {
                    _state.value = LoadStatus.Failed(e.message ?: "schedule refresh failed")
                }
            } finally {
                _refreshing.value = false
            }
        }
    }

    fun toggleLocation(name: String) = _selectedLocations.update { it.toggled(name) }

    fun toggleInstructor(name: String) = _selectedInstructors.update { it.toggled(name) }

    fun toggleActivity(name: String) = _selectedActivities.update { it.toggled(name) }

    fun clearFilters() {
        _selectedLocations.value = emptySet()
        _selectedInstructors.value = emptySet()
        _selectedActivities.value = emptySet()
    }

    val hasActiveFilters: Boolean
        get() = _selectedLocations.value.isNotEmpty() ||
            _selectedInstructors.value.isNotEmpty() ||
            _selectedActivities.value.isNotEmpty()

    /**
     * Apply the active selections to a loaded bundle and sort by start time.
     * With per-location pages on, [switcherLocationId] (the switcher's pick)
     * stands in for the location facet: that location's sessions plus those
     * with none.
     */
    fun filteredSessions(data: BusinessData, switcherLocationId: String? = null): List<ScheduleSession> {
        val byLocation = data.hasLocationPages
        val locations = if (byLocation) emptySet() else _selectedLocations.value
        val instructors = _selectedInstructors.value
        val activities = _selectedActivities.value
        val atLocation = if (byLocation) {
            filterSessionsByLocation(data.sessions, switcherLocationId?.takeIf { id -> data.locations.any { it.id.raw == id } })
        } else {
            data.sessions
        }
        // The query asks for upcoming sessions, but a schedule kept from an
        // earlier visit can still hold ones that have since ended.
        return atLocation.notEnded(now())
            .filter { session ->
                (locations.isEmpty() || session.locationName in locations) &&
                    (activities.isEmpty() || session.activityName in activities) &&
                    (instructors.isEmpty() || session.instructors.any { it.name in instructors })
            }
            .sortedBy { it.startAt }
    }

    private fun Set<String>.toggled(value: String): Set<String> =
        if (contains(value)) this - value else this + value
}
