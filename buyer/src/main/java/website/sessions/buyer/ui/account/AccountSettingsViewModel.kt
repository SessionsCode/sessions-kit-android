package website.sessions.buyer.ui.account

import website.sessions.core.graphql.cachingResponses
import website.sessions.core.util.loadCachedThenFresh
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.rethrowIfCancellation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.core.design.SessionsMotion
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.UiText
import website.sessions.buyer.data.CurrentUser
import website.sessions.buyer.data.PaymentMethod
import website.sessions.buyer.data.SessionsRepository

/**
 * Drives the Account Settings screen: profile + saved cards, plus the mutations
 * to add / default / remove a payment method and delete the account.
 */
class AccountSettingsViewModel(
    private val repository: SessionsRepository,
) : ViewModel() {

    private val _state =
        MutableStateFlow<LoadStatus<Pair<CurrentUser, List<PaymentMethod>>>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<Pair<CurrentUser, List<PaymentMethod>>>> = _state.asStateFlow()

    private val _working = MutableStateFlow(false)
    val working: StateFlow<Boolean> = _working.asStateFlow()

    /** The screen's inline error: the server's message or a localized fallback. */
    private val _error = MutableStateFlow<UiText?>(null)
    val error: StateFlow<UiText?> = _error.asStateFlow()

    /** Cards confirmed removed and collapsing out, until the refetch drops them. */
    private val _removingIds = MutableStateFlow<Set<String>>(emptySet())
    val removingIds: StateFlow<Set<String>> = _removingIds.asStateFlow()

    fun load() {
        // What was kept from the last visit draws at once; a refetch failure
        // keeps what is already on screen.
        _state.loadCachedThenFresh(viewModelScope) { repository.accountSettings() }
    }

    /** Refetches in place, without the skeleton; a failure keeps the content. */
    private suspend fun refetch() {
        suspendRunCatching { cachingResponses { repository.accountSettings() } }.getOrNull()?.let {
            _state.value = LoadStatus.Loaded(it)
        }
    }

    /** Create a setup intent for the Stripe sheet; null on failure. */
    suspend fun beginAddCard(): String? {
        _working.value = true
        _error.value = null
        return try {
            repository.createSetupIntent()
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            _error.value = e.userText(R.string.settings_add_card_failure)
            null
        } finally {
            _working.value = false
        }
    }

    /** Makes [paymentMethodId] the default card; throws on failure. */
    suspend fun setDefault(paymentMethodId: String) {
        _working.value = true
        _error.value = null
        try {
            userFacingErrors { repository.setDefaultPaymentMethod(paymentMethodId) }
            refetch()
        } finally {
            _working.value = false
        }
    }

    /**
     * Removes a card for the confirmation: runs the mutation (throwing on
     * failure), marks the card removing so its row collapses, holds the
     * refetch until the leave animation has played, then refetches in place.
     */
    suspend fun remove(paymentMethodId: String) {
        userFacingErrors { repository.removePaymentMethod(paymentMethodId) }
        _removingIds.update { it + paymentMethodId }
        try {
            delay(SessionsMotion.LEAVE_MS)
            refetch()
            // Even when the refetch failed, the card is gone on the server.
            _state.update { status ->
                if (status is LoadStatus.Loaded) {
                    val (user, cards) = status.value
                    LoadStatus.Loaded(user to cards.filterNot { it.id.raw == paymentMethodId })
                } else {
                    status
                }
            }
        } finally {
            _removingIds.update { it - paymentMethodId }
        }
    }

    /** Deletes the account; throws on failure so the person stays signed in. */
    suspend fun deleteAccount() {
        userFacingErrors { repository.deleteAccount() }
    }

    fun clearError() {
        _error.value = null
    }
}
