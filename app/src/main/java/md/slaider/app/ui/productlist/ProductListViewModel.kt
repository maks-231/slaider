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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import md.slaider.app.data.catalog.CatalogRepository
import md.slaider.app.data.model.Category
import md.slaider.app.data.model.Product

enum class SortOption(val label: String) {
    PRICE_ASC("Сначала дешевле"),
    PRICE_DESC("Сначала дороже"),
}

@HiltViewModel
class ProductListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CatalogRepository,
) : ViewModel() {

    private val categoryId: String = checkNotNull(savedStateHandle["categoryId"])

    val category: StateFlow<Category?> = repository.categories
        .map { it.firstOrNull { category -> category.id == categoryId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val allProducts: StateFlow<List<Product>> = repository.productsByCategory(categoryId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val brands: StateFlow<List<String>> = allProducts
        .map { products -> products.mapNotNull { it.brand }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Narrows a broad, heterogeneous category (e.g. "Комплектующие" mixing
    // RAM/monitors/HDDs/GPUs) the same way brand already narrows laptops —
    // unlike brand (regex-guessed from the title), this comes straight from
    // the real CS-Cart leaf category, so it's exact, not a guess.
    val subcategories: StateFlow<List<String>> = allProducts
        .map { products -> products.mapNotNull { it.subcategory }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedBrand = MutableStateFlow<String?>(null)
    val selectedBrand: StateFlow<String?> = _selectedBrand

    private val _selectedSubcategory = MutableStateFlow<String?>(null)
    val selectedSubcategory: StateFlow<String?> = _selectedSubcategory

    private val _sortOption = MutableStateFlow(SortOption.PRICE_ASC)
    val sortOption: StateFlow<SortOption> = _sortOption

    private data class Filters(val brand: String?, val subcategory: String?, val sort: SortOption)

    private val filters: StateFlow<Filters> = combine(
        _selectedBrand,
        _selectedSubcategory,
        _sortOption,
    ) { brand, subcategory, sort -> Filters(brand, subcategory, sort) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Filters(null, null, SortOption.PRICE_ASC))

    val displayedProducts: StateFlow<List<Product>> = combine(
        allProducts,
        filters,
    ) { products, filter ->
        products
            .filter { filter.brand == null || it.brand == filter.brand }
            .filter { filter.subcategory == null || it.subcategory == filter.subcategory }
            .let { list ->
                when (filter.sort) {
                    SortOption.PRICE_ASC -> list.sortedBy { it.priceLei ?: Int.MAX_VALUE }
                    SortOption.PRICE_DESC -> list.sortedByDescending { it.priceLei ?: Int.MIN_VALUE }
                }
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            runCatching { repository.refreshCategoryProducts(categoryId) }
        }
    }

    fun onBrandSelected(brand: String?) {
        _selectedBrand.value = brand
    }

    fun onSubcategorySelected(subcategory: String?) {
        _selectedSubcategory.value = subcategory
    }

    fun onSortSelected(option: SortOption) {
        _sortOption.value = option
    }
}
