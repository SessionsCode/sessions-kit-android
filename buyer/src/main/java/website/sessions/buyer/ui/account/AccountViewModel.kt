package website.sessions.buyer.ui.account

import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.rethrowIfCancellation
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.core.design.UserFacingException
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.core.util.toUiText
import website.sessions.buyer.data.AccountSummary
import website.sessions.buyer.data.CardUpdateIntent
import website.sessions.buyer.data.OperationException
import website.sessions.buyer.data.SessionsRepository

/**
 * Drives the Account tab: loads the per-business account summary and exposes the
 * membership actions (cancel / resume / card update) the detail sheet calls.
 * The Kotlin counterpart to the iOS `AccountViewModel`.
 */
class AccountViewModel(
    private val repository: SessionsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<LoadStatus<AccountSummary>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<AccountSummary>> = _state.asStateFlow()

    /** True while a pull-to-refresh runs; the loaded content stays on screen. */
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _working = MutableStateFlow(false)
    val working: StateFlow<Boolean> = _working.asStateFlow()

    /** The detail sheet's inline error: the server's message or a localized fallback. */
    private val _error = MutableStateFlow<UiText?>(null)
    val error: StateFlow<UiText?> = _error.asStateFlow()

    /**
     * Fetch the account summary. Reloads on retry and when the handle
     * changes. The summary kept from the last visit draws at once and is
     * refreshed in place; only with nothing kept does the skeleton show, and
     * a failed refresh keeps what's on screen.
     */
    fun load(handle: String?) {
        _state.value = repository.cachedAccount(handle)?.let { LoadStatus.Loaded(it) } ?: LoadStatus.Loading
        viewModelScope.launch {
            try {
                _state.value = LoadStatus.Loaded(repository.account(handle))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (_state.value !is LoadStatus.Loaded) _state.value = LoadStatus.Failed(e.message ?: "account load failed")
            }
        }
    }

    /** Pull to refresh: keeps the content on screen while it refetches. */
    fun refresh(handle: String?) {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            try {
                refetch(handle)
            } finally {
                _refreshing.value = false
            }
        }
    }

    /** Refresh without flashing the skeleton (used after an action). */
    fun reload(handle: String?) {
        viewModelScope.launch { refetch(handle) }
    }

    /** Refetches in place; a failure keeps what is already on screen. */
    suspend fun refetch(handle: String?) {
        suspendRunCatching { repository.account(handle) }.getOrNull()?.let {
            _state.value = LoadStatus.Loaded(it)
        }
    }

    /**
     * Cancels the membership (it stops renewing and ends at the close of its
     * term) and refetches in place. Throws on failure — a [UserFacingException]
     * carrying the server's message for a mutation error — for the
     * confirmation to report.
     */
    suspend fun cancelMembership(id: Id, handle: String?) {
        userFacingErrors { repository.cancelMembership(id, reason = null) }
        refetch(handle)
    }

    /**
     * Resends a gift's email (to [recipientEmail] when corrected) and
     * refetches in place. Throws a [UserFacingException] with the server's
     * message for the resend sheet to show.
     */
    suspend fun resendGift(giftId: Id, recipientEmail: String?, handle: String?) {
        userFacingErrors { repository.resendGiftEmail(giftId, recipientEmail) }
        refetch(handle)
    }

    /** Keeps a gift nobody has claimed, then refetches; throws for the confirmation to report. */
    suspend fun keepGift(giftId: Id, handle: String?) {
        userFacingErrors { repository.keepGift(giftId) }
        refetch(handle)
    }

    /** Resumes a cancelling membership; true on success, else [error] is set. */
    suspend fun resumePurchase(id: Id): Boolean {
        _working.value = true
        _error.value = null
        return try {
            repository.resumeMembership(id)
            true
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            _error.value = e.userText(R.string.account_resume_failure_generic)
            false
        } finally {
            _working.value = false
        }
    }

    /** The SetupIntent for a new card; null when the server refused. */
    internal suspend fun beginCardUpdate(id: Id): CardUpdateIntent? {
        _working.value = true
        _error.value = null
        return try {
            repository.beginCardUpdate(id)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            _error.value = e.userText(R.string.account_update_card_failure)
            null
        } finally {
            _working.value = false
        }
    }

    /** Installs the card Stripe just collected. */
    suspend fun finishCardUpdate(id: Id, setupIntentId: String): Boolean {
        _working.value = true
        _error.value = null
        return try {
            repository.completeCardUpdate(id, setupIntentId)
            true
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            _error.value = e.userText(R.string.account_update_card_failure)
            false
        } finally {
            _working.value = false
        }
    }

    /** Surfaces a Stripe sheet failure in the same place the mutations report. */
    fun failCardUpdate(message: String?) {
        _error.value = message.orUiText(R.string.account_update_card_failure)
    }

    fun clearError() {
        _error.value = null
    }
}

/**
 * Runs a mutation, turning its error payload ([OperationException]) into a
 * [UserFacingException] with the server's first message, so a confirmation's
 * failure toast can show it. Other failures propagate as they are (and are
 * never shown raw).
 */
internal suspend fun <T> userFacingErrors(block: suspend () -> T): T =
    try {
        block()
    } catch (e: OperationException) {
        val message = e.errors.firstOrNull()?.message?.takeIf { it.isNotBlank() }
        if (message != null) throw UserFacingException(message) else throw e
    }

/** The server's message for a mutation error, or [fallback]. */
internal fun Throwable.userText(@StringRes fallback: Int): UiText =
    if (this is OperationException) {
        errors.firstOrNull()?.message.orUiText(fallback)
    } else {
        toUiText(fallback)
    }
