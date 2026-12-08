package website.sessions.buyer.ui.home

import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.rethrowIfCancellation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.app.LocationSelections
import website.sessions.buyer.data.AccountSummary
import website.sessions.buyer.data.BusinessHomeAccount
import website.sessions.core.model.Id
import website.sessions.core.util.loadCachedThenFresh
import website.sessions.buyer.data.HomeBlocksRepository
import website.sessions.buyer.data.HomePage
import website.sessions.buyer.data.LeadSubscribeResult
import website.sessions.buyer.data.Product
import website.sessions.buyer.data.SessionsRepository
import website.sessions.buyer.ui.home.blocks.LeadError
import website.sessions.buyer.ui.home.blocks.LeadFormState

/**
 * The Home tab: the business's configured home page ([page]), the signed-in
 * account summary behind the personalization strip ([state]), and the
 * lead-capture forms' state, kept here so a form survives scrolling away.
 * [refresh] (pull to refresh) re-reads both in place, without dropping back
 * to the skeleton.
 */
class HomeViewModel(
    private val repo: SessionsRepository,
    private val homeBlocks: HomeBlocksRepository,
    /** The business's location-switcher pick, shared with its schedule (per-location pages). */
    private val locationSelections: LocationSelections = LocationSelections(),
) : ViewModel() {

    /** The location picked at [handle] (null: all locations); apply it with [HomePage.atLocation]. */
    fun selectedLocation(handle: String): StateFlow<String?> = locationSelections.flow(handle)

    /** Picks [locationId] at [handle] in the switcher, or all locations when null. */
    fun selectLocation(handle: String, locationId: String?) = locationSelections.select(handle, locationId)

    private val _state = MutableStateFlow<LoadStatus<AccountSummary>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<AccountSummary>> = _state.asStateFlow()

    private val _page = MutableStateFlow<LoadStatus<HomePage>>(LoadStatus.Idle)
    val page: StateFlow<LoadStatus<HomePage>> = _page.asStateFlow()

    private val _leadForms = MutableStateFlow<Map<String, LeadFormState>>(emptyMap())
    val leadForms: StateFlow<Map<String, LeadFormState>> = _leadForms.asStateFlow()

    private var products: Pair<String, List<Product>>? = null
    /** True while a pull-to-refresh fetch is in flight; content stays on screen. */
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** The handle [state] holds, so a switch of business never draws the last one's summary. */
    private var accountHandle: String? = null

    private val _homeAccount = MutableStateFlow<LoadStatus<BusinessHomeAccount>>(LoadStatus.Idle)

    /**
     * The "Your <business>" card's data ([BusinessHomeAccount]) for a
     * signed-in viewer; [LoadStatus.Idle] while signed out, when no card shows.
     */
    val homeAccount: StateFlow<LoadStatus<BusinessHomeAccount>> = _homeAccount.asStateFlow()

    /**
     * Fetch the account card's data at [business] (its id: the root client
     * names a business by id). What was kept from the last visit draws at
     * once; a failed refresh keeps it on screen.
     */
    fun loadHomeAccount(business: Id) {
        _homeAccount.loadCachedThenFresh(viewModelScope, key = business.raw) { repo.homeAccount(business) }
    }

    /** Signed out: no card, and nothing of the last viewer's kept to draw. */
    fun clearHomeAccount() {
        _homeAccount.value = LoadStatus.Idle
    }

    /**
     * Fetch the account summary scoped to [handle]. Only meaningful when
     * signed in. The last summary kept draws at once; a failed refresh
     * leaves it on screen.
     */
    fun load(handle: String) {
        if (_state.value !is LoadStatus.Loaded || accountHandle != handle) {
            accountHandle = handle
            _state.value = repo.cachedAccount(handle)?.let { LoadStatus.Loaded(it) } ?: LoadStatus.Loading
        }
        viewModelScope.launch {
            try {
                _state.value = LoadStatus.Loaded(repo.account(handle))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (_state.value !is LoadStatus.Loaded) _state.value = LoadStatus.Failed(e.message ?: "account load failed")
            }
        }
    }

    /**
     * Re-fetch the page and (for a signed-in viewer) the account summary,
     * keeping what's on screen; a failure leaves it in place.
     */
    fun refresh(handle: String, signedIn: Boolean = true, business: Id? = null) {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            try {
                suspendRunCatching { homeBlocks.page(handle) }.onSuccess { _page.value = LoadStatus.Loaded(it) }
                if (!signedIn) return@launch
                if (business != null) {
                    suspendRunCatching { repo.homeAccount(business) }.onSuccess { _homeAccount.value = LoadStatus.Loaded(it) }
                }
                _state.value = LoadStatus.Loaded(repo.account(handle))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (_state.value !is LoadStatus.Loaded) {
                    _state.value = LoadStatus.Failed(e.message ?: "account refresh failed")
                }
            } finally {
                _refreshing.value = false
            }
        }
    }

    /** The handle [page] holds, so a switch of business never draws the last one's page. */
    private var pageHandle: String? = null

    /**
     * Fetch the home page blocks for [handle]. The page kept from the last
     * visit draws at once and refreshes in place; only a first visit (or
     * one with nothing kept) shows the skeleton, and a failed refresh keeps
     * what's on screen.
     */
    fun loadPage(handle: String) {
        val showing = (_page.value as? LoadStatus.Loaded)?.takeIf { pageHandle == handle }
        if (showing == null) {
            pageHandle = handle
            _page.value = homeBlocks.cachedPage(handle)?.let { LoadStatus.Loaded(it) } ?: LoadStatus.Loading
        }
        viewModelScope.launch {
            try {
                _page.value = LoadStatus.Loaded(homeBlocks.page(handle))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (_page.value !is LoadStatus.Loaded) _page.value = LoadStatus.Failed(e.message ?: "")
            }
        }
    }

    /**
     * Re-fetch the page in place, keeping what's on screen meanwhile (after a
     * review is written, updated or deleted) — no skeleton flash.
     */
    fun refreshPage(handle: String) {
        if (_page.value !is LoadStatus.Loaded) return loadPage(handle)
        viewModelScope.launch {
            suspendRunCatching { homeBlocks.page(handle) }.onSuccess { _page.value = LoadStatus.Loaded(it) }
        }
    }

    /** The full product a pricing column or product tile names, for its purchase sheet. */
    suspend fun product(handle: String, id: String): Product? {
        val cached = products?.takeIf { it.first == handle }?.second
        val list = cached ?: suspendRunCatching { repo.businessData(handle).products }.getOrNull()?.also { products = handle to it }
        return list?.firstOrNull { it.id.raw == id }
    }

    fun updateLead(blockId: String, form: LeadFormState) {
        _leadForms.update { it + (blockId to form) }
    }

    /**
     * Subscribe the form's email to the business's list, with the signed-out
     * visitor's bot-challenge token when the challenge has produced one (the
     * server decides; it fails open like guest checkout).
     */
    fun submitLead(handle: String, blockId: String) {
        val form = _leadForms.value[blockId] ?: LeadFormState()
        if (form.submitting) return
        val email = form.email.trim()
        if (email.isEmpty()) {
            updateLead(blockId, form.copy(error = LeadError.EmailRequired))
            return
        }
        updateLead(blockId, form.copy(submitting = true, error = null))
        viewModelScope.launch {
            val result = try {
                homeBlocks.subscribe(handle, email, form.name.trim().takeIf { it.isNotEmpty() }, form.challengeToken)
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                LeadSubscribeResult.Failed(null)
            }
            val current = _leadForms.value[blockId] ?: form
            updateLead(
                blockId,
                when (result) {
                    LeadSubscribeResult.Subscribed -> current.copy(submitting = false, submitted = true, error = null)
                    is LeadSubscribeResult.Failed -> current.copy(
                        submitting = false,
                        error = result.message?.let { LeadError.Server(it) } ?: LeadError.Generic,
                        // A token is single-use: load a fresh challenge for the retry.
                        challengeToken = null,
                        challengeGeneration = current.challengeGeneration + 1,
                    )
                },
            )
        }
    }
}
