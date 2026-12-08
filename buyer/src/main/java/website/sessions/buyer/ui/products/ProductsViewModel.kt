package website.sessions.buyer.ui.products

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

/** The Products tab's price list: the catalogue, and the photos its section headings sit on. */
data class ProductsCatalogue(val products: List<Product>, val sectionPhotos: List<String>)

/**
 * Drives the Products tab: loads the business bundle once per handle and exposes
 * only the products list and its section photos. The Kotlin counterpart to the
 * iOS `ProductsViewModel`.
 */
class ProductsViewModel(
    private val repository: SessionsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<LoadStatus<ProductsCatalogue>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<ProductsCatalogue>> = _state.asStateFlow()

    /** Fetch the business bundle. Reloads on retry and when the handle changes. */
    fun load(handle: String) {
        // The products kept from the last visit draw at once and refresh in
        // place. Failure text is technical only: LoadStateContent shows the
        // designed error state.
        _state.loadCachedThenFresh(viewModelScope, key = handle) {
            repository.businessData(handle).let { ProductsCatalogue(it.products, it.shopSectionPhotos) }
        }
    }
}
