package md.slaider.app.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import md.slaider.app.data.model.Category
import md.slaider.app.data.model.Product
import md.slaider.app.data.sample.SampleCatalog

@HiltViewModel
class CatalogViewModel @Inject constructor() : ViewModel() {

    val categories: List<Category> = SampleCatalog.categories

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    val searchResults: StateFlow<List<Product>> = _searchQuery
        .map { query ->
            if (query.isBlank()) {
                emptyList()
            } else {
                val needle = query.trim()
                SampleCatalog.products.filter { product ->
                    product.title.contains(needle, ignoreCase = true) ||
                        product.listTitle.contains(needle, ignoreCase = true) ||
                        (product.brand?.contains(needle, ignoreCase = true) == true)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }
}
