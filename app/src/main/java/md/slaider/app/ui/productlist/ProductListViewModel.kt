package md.slaider.app.ui.productlist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import md.slaider.app.data.model.Category
import md.slaider.app.data.model.Product
import md.slaider.app.data.sample.SampleCatalog

enum class SortOption(val label: String) {
    PRICE_ASC("Сначала дешевле"),
    PRICE_DESC("Сначала дороже"),
}

@HiltViewModel
class ProductListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val categoryId: String = checkNotNull(savedStateHandle["categoryId"])

    val category: Category? = SampleCatalog.categoryById(categoryId)
    private val allProducts: List<Product> = SampleCatalog.productsByCategory(categoryId)

    val brands: List<String> = allProducts.mapNotNull { it.brand }.distinct()

    private val _selectedBrand = MutableStateFlow<String?>(null)
    val selectedBrand: StateFlow<String?> = _selectedBrand

    private val _sortOption = MutableStateFlow(SortOption.PRICE_ASC)
    val sortOption: StateFlow<SortOption> = _sortOption

    val displayedProducts: StateFlow<List<Product>> = combine(
        _selectedBrand,
        _sortOption,
    ) { brand, sort ->
        allProducts
            .filter { brand == null || it.brand == brand }
            .let { list ->
                when (sort) {
                    SortOption.PRICE_ASC -> list.sortedBy { it.priceLei }
                    SortOption.PRICE_DESC -> list.sortedByDescending { it.priceLei }
                }
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), allProducts)

    fun onBrandSelected(brand: String?) {
        _selectedBrand.value = brand
    }

    fun onSortSelected(option: SortOption) {
        _sortOption.value = option
    }
}
