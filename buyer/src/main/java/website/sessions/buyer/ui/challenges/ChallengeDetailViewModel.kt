package website.sessions.buyer.ui.challenges

import website.sessions.core.graphql.cachingResponses
import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.rethrowIfCancellation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.ChallengeDetail
import website.sessions.buyer.data.ChallengeViewerRegistration
import website.sessions.buyer.data.ChallengesRepository
import website.sessions.buyer.data.OperationException
import website.sessions.buyer.data.SessionsRepository

/**
 * One challenge, by id — the public half and the viewer's own half in
 * parallel, as the web's details page loads them — plus the join action and
 * the achievement share. Kotlin twin of the iOS `ChallengeDetailModel`.
 */
class ChallengeDetailViewModel(
    private val challengeId: Id,
    private val challenges: ChallengesRepository,
    private val repository: SessionsRepository,
) : ViewModel() {

    /** Loaded `null` means the challenge doesn't exist. */
    private val _state = MutableStateFlow<LoadStatus<ChallengeDetail?>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<ChallengeDetail?>> = _state.asStateFlow()

    private val _registration = MutableStateFlow<ChallengeViewerRegistration?>(null)
    val registration: StateFlow<ChallengeViewerRegistration?> = _registration.asStateFlow()

    private val _joining = MutableStateFlow(false)
    val joining: StateFlow<Boolean> = _joining.asStateFlow()

    private val _joinError = MutableStateFlow<String?>(null)
    val joinError: StateFlow<String?> = _joinError.asStateFlow()

    private val _joinSheetOpen = MutableStateFlow(false)
    /** The join sheet on show — every join is confirmed there, as on the web. */
    val joinSheetOpen: StateFlow<Boolean> = _joinSheetOpen.asStateFlow()

    private val _joined = MutableStateFlow<String?>(null)
    /** The challenge just joined, for the toast; cleared once shown. */
    val joined: StateFlow<String?> = _joined.asStateFlow()

    private val _nameSaved = MutableStateFlow<String?>(null)
    /** The board name just saved, for the toast; cleared once shown. */
    val nameSaved: StateFlow<String?> = _nameSaved.asStateFlow()

    private val _savingName = MutableStateFlow(false)
    val savingName: StateFlow<Boolean> = _savingName.asStateFlow()

    /**
     * Why the name didn't save: the server's own (localized) message, or null
     * with [nameFailed] set for anything else, which the screen words itself.
     */
    private val _nameError = MutableStateFlow<String?>(null)
    val nameError: StateFlow<String?> = _nameError.asStateFlow()

    private val _nameFailed = MutableStateFlow(false)
    val nameFailed: StateFlow<Boolean> = _nameFailed.asStateFlow()

    private val _sharing = MutableStateFlow(false)
    val sharing: StateFlow<Boolean> = _sharing.asStateFlow()

    private val _shareFailed = MutableStateFlow(false)
    val shareFailed: StateFlow<Boolean> = _shareFailed.asStateFlow()

    /** The challenge kept from the last visit draws at once and refreshes in place. */
    fun load() {
        if (_state.value !is LoadStatus.Loaded) {
            _state.value = fromResponseCache { challenges.challenge(challengeId) }?.let { LoadStatus.Loaded(it) } ?: LoadStatus.Loading
        }
        viewModelScope.launch { refresh() }
    }

    private suspend fun refresh() {
        val viewer = viewModelScope.async { suspendRunCatching { challenges.viewerRegistrations() }.getOrNull() }
        try {
            val detail = cachingResponses { challenges.challenge(challengeId) }
            // Best-effort: a failed viewer half leaves the page up with the
            // join panel rather than an error.
            _registration.value = viewer.await()?.firstOrNull { it.challengeId == challengeId }
            _state.value = LoadStatus.Loaded(detail)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            viewer.cancel()
            if (_state.value !is LoadStatus.Loaded) {
                _state.value = LoadStatus.Failed(e.message ?: "")
            }
        }
    }

    /** Opens the join sheet (the screen signs a visitor in first); none for someone already in. */
    fun openJoinSheet() {
        if (_registration.value != null) return
        _joinError.value = null
        _joinSheetOpen.value = true
    }

    fun closeJoinSheet() { _joinSheetOpen.value = false }

    fun clearJoined() { _joined.value = null }

    fun clearNameSaved() { _nameSaved.value = null }

    /** Registers the viewer, with the alias an alias board asked for; closes the sheet on success. */
    fun join(alias: String?) {
        if (_joining.value) return
        viewModelScope.launch {
            _joining.value = true
            _joinError.value = null
            try {
                repository.registerForChallenge(challengeId, alias)
                _joinSheetOpen.value = false
                _joined.value = (_state.value as? LoadStatus.Loaded)?.value?.name
                // Refetch both halves, so the count and board pick up the new entrant.
                refresh()
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _joinError.value = e.message
            } finally {
                _joining.value = false
            }
        }
    }

    /**
     * Sends the chosen board name through the same `registerForChallenge` a
     * join does, which fills in a missing alias, then runs [onSaved].
     */
    fun saveLeaderboardName(alias: String, onSaved: () -> Unit) {
        val trimmed = alias.trim()
        if (trimmed.isEmpty() || _savingName.value) return
        viewModelScope.launch {
            _savingName.value = true
            _nameError.value = null
            _nameFailed.value = false
            try {
                repository.registerForChallenge(challengeId, trimmed)
                refresh()
                onSaved()
                // Said on screen, as the web's toast does: the card simply
                // vanishing left a member unsure the name had taken. After
                // the sheet closes, so it doesn't play out behind it.
                _nameSaved.value = trimmed
            } catch (e: OperationException) {
                _nameError.value = e.message
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _nameFailed.value = true
            } finally {
                _savingName.value = false
            }
        }
    }

    fun clearNameError() {
        _nameError.value = null
        _nameFailed.value = false
    }

    /** Mints (or reuses) the share link, then hands it to [present]. */
    fun share(present: (String) -> Unit) {
        val registration = _registration.value ?: return
        if (_sharing.value) return
        viewModelScope.launch {
            _sharing.value = true
            _shareFailed.value = false
            try {
                present(challenges.createAchievementShare(registration.id))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _shareFailed.value = true
            } finally {
                _sharing.value = false
            }
        }
    }
}
