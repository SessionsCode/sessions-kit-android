package website.sessions.buyer.ui.session

import website.sessions.core.graphql.cachingResponses
import website.sessions.core.util.loadCachedThenFresh
import website.sessions.core.util.previewUntilLoaded
import website.sessions.core.util.rethrowIfCancellation
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.core.design.SessionCoverImage
import website.sessions.core.design.UserFacingException
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.core.util.toUiText
import website.sessions.buyer.data.CheckoutResult
import website.sessions.buyer.data.OperationException
import website.sessions.buyer.data.SessionDetail
import website.sessions.buyer.data.SessionsRepository
import website.sessions.buyer.ui.checkout.CheckoutOutcome

/**
 * Drives the session-detail screen: loads a single [SessionDetail] and owns the
 * booking actions (cancel, accept an offered spot) that mutate then refresh.
 * The Kotlin counterpart to the iOS `SessionDetailModel`.
 */
class SessionDetailViewModel(
    private val repository: SessionsRepository,
    /** What the row tapped to get here knew, if a row was tapped. */
    preview: SessionPreview? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<LoadStatus<SessionDetail>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<SessionDetail>> = _state.asStateFlow()

    /**
     * The tapped row's preview, beside [state] and never in it: drawn only
     * while there's nothing better (a session kept from the last visit beats
     * it), and gone once the session has loaded or failed.
     */
    val preview: StateFlow<SessionPreview?> = previewUntilLoaded(_state, preview, viewModelScope)

    /** Opened from a row's preview: the page lands by swapping in place, not crossfading. */
    val openedOnPreview: Boolean = preview != null

    /**
     * The row's own copy of the cover, kept past the load: the page's photo band paints it over
     * the ThumbHash until the full photo has come down, so the photo never blinks back to the hash.
     */
    val rowCover: SessionCoverImage? = preview?.cover

    /** Whether the row knew it had no cover: then the page opens on its title, not a photo band. */
    val rowKnowsNoCover: Boolean = preview != null && preview.knowsCover && preview.cover == null

    /** True while a pull-to-refresh is in flight; the content stays on screen. */
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Transient error from an action (accept offer), shown inline then cleared on the next action. */
    private val _actionError = MutableStateFlow<UiText?>(null)
    val actionError: StateFlow<UiText?> = _actionError.asStateFlow()

    /** True while an action mutation is in flight. */
    private val _actionWorking = MutableStateFlow(false)
    val actionWorking: StateFlow<Boolean> = _actionWorking.asStateFlow()

    /** The session kept from the last visit draws at once and refreshes in place. */
    fun load(id: String) {
        _state.loadCachedThenFresh(viewModelScope, key = id) { repository.sessionDetail(Id(id)) }
    }

    /** Pull to refresh: keeps the content, flips [refreshing] while it fetches. */
    fun refresh(id: String) {
        if (_state.value !is LoadStatus.Loaded) {
            load(id)
            return
        }
        viewModelScope.launch {
            _refreshing.value = true
            try {
                refreshNow(id)
            } finally {
                _refreshing.value = false
            }
        }
    }

    /**
     * Silent re-fetch after an action; leaves the current content in place on
     * failure. [then] gets the fresh detail once it lands.
     */
    fun reload(id: String, then: ((SessionDetail) -> Unit)? = null) {
        viewModelScope.launch {
            refreshNow(id)?.let { then?.invoke(it) }
        }
    }

    private suspend fun refreshNow(id: String): SessionDetail? =
        try {
            cachingResponses { repository.sessionDetail(Id(id)) }.also { _state.value = LoadStatus.Loaded(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            null
        }

    fun clearActionError() {
        _actionError.value = null
    }

    /**
     * Cancels the booking (or leaves the waitlist) for a [ConfirmationRequest]:
     * throws on failure — the server's own message as a [UserFacingException]
     * — and on success refreshes without a skeleton so the status card
     * animates out.
     */
    suspend fun cancelBooking(bookingId: Id, sessionId: String) {
        _actionError.value = null
        try {
            repository.cancelBooking(bookingId)
        } catch (e: OperationException) {
            val message = e.errors.firstOrNull()?.message?.takeIf { it.isNotBlank() } ?: throw e
            throw UserFacingException(message)
        }
        refreshNow(sessionId)
    }

    /**
     * Takes the offered waitlist spot. When money is owed, [pay] presents the
     * payment sheet; [pay] returns null when card payment isn't offered here.
     */
    fun acceptOffer(
        bookingId: Id,
        sessionId: String,
        ageRuleAccepted: Boolean? = null,
        pay: suspend (clientSecret: String, stripeAccountId: String?) -> CheckoutOutcome?,
    ) {
        if (_actionWorking.value) return
        viewModelScope.launch {
            _actionWorking.value = true
            _actionError.value = null
            try {
                when (val result = repository.acceptWaitlistOffer(bookingId, ageRuleAccepted)) {
                    is CheckoutResult.NeedsPayment -> when (val outcome = pay(result.clientSecret, result.stripeAccountId)) {
                        null -> _actionError.value = UiText.Res(R.string.session_payments_unavailable)
                        is CheckoutOutcome.Completed -> {
                            try {
                                repository.completeCheckout(result.purchaseId)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                e.rethrowIfCancellation()
                                _actionError.value = e.userText(R.string.session_accept_failed)
                            }
                            refreshNow(sessionId)
                        }
                        is CheckoutOutcome.Canceled -> Unit
                        is CheckoutOutcome.Failed -> _actionError.value = outcome.message.orUiText(R.string.common_payment_failed)
                    }
                    is CheckoutResult.Failed -> {
                        _actionError.value = result.message.orUiText(R.string.session_accept_failed)
                        refreshNow(sessionId)
                    }
                    is CheckoutResult.Booked,
                    is CheckoutResult.Purchased -> refreshNow(sessionId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _actionError.value = e.userText(R.string.session_accept_failed)
            } finally {
                _actionWorking.value = false
            }
        }
    }
}

/** A mutation's own error message, a GraphQL error's, or [fallback]. */
private fun Throwable.userText(@StringRes fallback: Int): UiText =
    if (this is OperationException) errors.firstOrNull()?.message.orUiText(fallback) else toUiText(fallback)
