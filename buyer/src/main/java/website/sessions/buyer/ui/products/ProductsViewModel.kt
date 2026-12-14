package website.sessions.buyer.ui.products

import website.sessions.core.graphql.cachingResponses
import website.sessions.core.util.loadCachedThenFresh
import website.sessions.core.util.rethrowIfCancellation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.Product
import website.sessions.buyer.data.SessionsRepository

/**
 * The price list: the catalogue, the photos its section headings sit on, and
 * how those headings look — the home page's products block's style
 * (`Business.shopHeadingStyle`), as the web's `/products` (that block,
 * scrolled to), the embed and iPhone's page take it.
 */
data class ProductsCatalogue(
    val products: List<Product>,
    val sectionPhotos: List<String>,
    val headingStyle: ShopBoardHeadingStyle = ShopBoardHeadingStyle.Standard,
)

/**
 * Drives the products page: loads the business bundle once per handle and
 * exposes the products list, its section photos and their heading style. The Kotlin counterpart to the
 * iOS `ProductsViewModel`.
 */
class ProductsViewModel(
    private val repository: SessionsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<LoadStatus<ProductsCatalogue>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<ProductsCatalogue>> = _state.asStateFlow()

    /** True while a pull-to-refresh fetch is in flight; the board stays on screen. */
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Fetch the business bundle. Reloads on retry and when the handle changes. */
    fun load(handle: String) {
        // The products kept from the last visit draw at once and refresh in
        // place. Failure text is technical only: LoadStateContent shows the
        // designed error state.
        _state.loadCachedThenFresh(viewModelScope, key = handle) { catalogue(handle) }
    }

    /** Pull to refresh: re-fetch while keeping the board; a failure leaves it in place. */
    fun refresh(handle: String) {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            try {
                _state.value = LoadStatus.Loaded(cachingResponses { catalogue(handle) })
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (_state.value !is LoadStatus.Loaded) {
                    _state.value = LoadStatus.Failed(e.message ?: "products refresh failed")
                }
            } finally {
                _refreshing.value = false
            }
        }
    }

    // The catalogue, its photos and its heading style, in one request.
    private suspend fun catalogue(handle: String): ProductsCatalogue {
        val data = repository.businessData(handle)
        return ProductsCatalogue(data.products, data.shopSectionPhotos, data.shopHeadingStyle.boardStyle)
    }
}
