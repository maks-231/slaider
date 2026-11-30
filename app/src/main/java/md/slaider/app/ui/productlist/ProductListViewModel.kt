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
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt
import md.slaider.app.data.catalog.CatalogRepository
import md.slaider.app.data.model.Category
import md.slaider.app.data.model.Product
import md.slaider.app.ui.strings.loc

enum class SortOption(val label: String) {
    PRICE_ASC("Сначала дешевле"),
    PRICE_DESC("Сначала дороже"),
}

@Composable
fun SortOption.displayLabel(): String = when (this) {
    SortOption.PRICE_ASC -> loc(ru = "Сначала дешевле", ro = "Mai ieftin mai întâi")
    SortOption.PRICE_DESC -> loc(ru = "Сначала дороже", ro = "Mai scump mai întâi")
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

    // Storage/memory capacity (e.g. "512 GB", "1 TB"), regex-guessed from the title the
    // same way brand is — there's no dedicated backend field for it. Naturally only
    // appears (size > 1) for categories that actually sell disks/RAM/flash storage.
    val capacities: StateFlow<List<String>> = allProducts
        .map { products -> products.mapNotNull { extractCapacity(it.title) }.distinct().sortedBy { capacitySortKey(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Disk/memory type (SSD, HDD, DDR3/4/5...), same regex-guessed-from-title approach
    // as capacity — naturally only appears for categories that sell disks/RAM.
    val types: StateFlow<List<String>> = allProducts
        .map { products -> products.mapNotNull { extractType(it.title) }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Min/max of this category's real priceLei values (null prices, "Цена по запросу",
    // are excluded from the bounds themselves — same as they're excluded once the price
    // slider is actually touched, see matchesPriceRange below).
    val priceBounds: StateFlow<IntRange> = allProducts
        .map { products ->
            val prices = products.mapNotNull { it.priceLei }
            if (prices.isEmpty()) 0..0 else prices.min()..prices.max()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0..0)

    private val _selectedBrands = MutableStateFlow<Set<String>>(emptySet())
    val selectedBrands: StateFlow<Set<String>> = _selectedBrands

    private val _selectedSubcategories = MutableStateFlow<Set<String>>(emptySet())
    val selectedSubcategories: StateFlow<Set<String>> = _selectedSubcategories

    // null = untouched / full range (no filtering). Indices into `capacities`, not raw
    // GB values — the list is sorted but not evenly spaced (32GB, 64GB, ..., 1TB), so a
    // slider over indices snaps to real values instead of landing on meaningless numbers.
    private val _capacityRange = MutableStateFlow<ClosedFloatingPointRange<Float>?>(null)
    val capacityRange: StateFlow<ClosedFloatingPointRange<Float>?> = _capacityRange

    // null = untouched / full range — same convention as _capacityRange, but values here
    // are real Lei amounts directly (price is a plain continuous number, unlike capacity's
    // unevenly-spaced "32GB, 64GB, ..., 1TB" list), so no index indirection is needed.
    private val _priceRange = MutableStateFlow<ClosedFloatingPointRange<Float>?>(null)
    val priceRange: StateFlow<ClosedFloatingPointRange<Float>?> = _priceRange

    private val _selectedTypes = MutableStateFlow<Set<String>>(emptySet())
    val selectedTypes: StateFlow<Set<String>> = _selectedTypes

    private val _sortOption = MutableStateFlow(SortOption.PRICE_ASC)
    val sortOption: StateFlow<SortOption> = _sortOption

    private data class RangeFilters(
        val brands: Set<String>,
        val subcategories: Set<String>,
        val capacityRange: ClosedFloatingPointRange<Float>?,
        val priceRange: ClosedFloatingPointRange<Float>?,
    )

    private data class Filters(
        val brands: Set<String>,
        val subcategories: Set<String>,
        val capacityRange: ClosedFloatingPointRange<Float>?,
        val priceRange: ClosedFloatingPointRange<Float>?,
        val types: Set<String>,
        val sort: SortOption,
    )

    private val filters: StateFlow<Filters> = combine(
        combine(
            _selectedBrands,
            _selectedSubcategories,
            _capacityRange,
            _priceRange,
        ) { brands, subcategories, capacityRange, priceRange ->
            RangeFilters(brands, subcategories, capacityRange, priceRange)
        },
        _selectedTypes,
        _sortOption,
    ) { rangeFilters, types, sort ->
        Filters(
            rangeFilters.brands,
            rangeFilters.subcategories,
            rangeFilters.capacityRange,
            rangeFilters.priceRange,
            types,
            sort,
        )
    }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            Filters(emptySet(), emptySet(), null, null, emptySet(), SortOption.PRICE_ASC),
        )

    val displayedProducts: StateFlow<List<Product>> = combine(
        allProducts,
        capacities,
        filters,
    ) { products, capacitiesList, filter ->
        products
            .filter { filter.brands.isEmpty() || it.brand in filter.brands }
            .filter { filter.subcategories.isEmpty() || it.subcategory in filter.subcategories }
            .filter { matchesCapacityRange(it.title, capacitiesList, filter.capacityRange) }
            .filter { matchesPriceRange(it.priceLei, filter.priceRange) }
            .filter { filter.types.isEmpty() || extractType(it.title) in filter.types }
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

    fun onBrandToggled(brand: String) {
        _selectedBrands.value = _selectedBrands.value.toggled(brand)
    }

    fun onSubcategoryToggled(subcategory: String) {
        _selectedSubcategories.value = _selectedSubcategories.value.toggled(subcategory)
    }

    fun onCapacityRangeChanged(range: ClosedFloatingPointRange<Float>) {
        _capacityRange.value = range
    }

    fun onPriceRangeChanged(range: ClosedFloatingPointRange<Float>) {
        _priceRange.value = range
    }

    fun onTypeToggled(type: String) {
        _selectedTypes.value = _selectedTypes.value.toggled(type)
    }

    fun onSortSelected(option: SortOption) {
        _sortOption.value = option
    }

    private fun Set<String>.toggled(value: String): Set<String> =
        if (value in this) this - value else this + value

    private companion object {
        private val CAPACITY_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*(TB|GB|ТБ|ГБ)""", RegexOption.IGNORE_CASE)
        private val MEMORY_TYPE_REGEX = Regex("""\bDDR[2-5]\b""", RegexOption.IGNORE_CASE)
        private val DISK_TYPE_REGEX = Regex("""\b(SSD|HDD)\b""", RegexOption.IGNORE_CASE)
        private val INTERFACE_TYPE_REGEX = Regex("""\b(NVMe|SATA)\b""", RegexOption.IGNORE_CASE)

        fun extractCapacity(title: String): String? {
            val match = CAPACITY_REGEX.find(title) ?: return null
            val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
            val formattedNumber = if (number == number.toLong().toDouble()) {
                number.toLong().toString()
            } else {
                number.toString()
            }
            val unit = when (match.groupValues[2].uppercase()) {
                "ТБ" -> "TB"
                "ГБ" -> "GB"
                else -> match.groupValues[2].uppercase()
            }
            return "$formattedNumber $unit"
        }

        fun capacitySortKey(label: String): Double {
            val (number, unit) = label.split(" ")
            val multiplier = if (unit == "TB") 1024.0 else 1.0
            return (number.toDoubleOrNull() ?: 0.0) * multiplier
        }

        // range == null means untouched/full — every product passes, including ones with
        // no extractable capacity at all. Once the user drags the slider, only products
        // whose capacity falls within the selected index span survive.
        fun matchesCapacityRange(
            title: String,
            capacitiesList: List<String>,
            range: ClosedFloatingPointRange<Float>?,
        ): Boolean {
            if (range == null) return true
            val capacity = extractCapacity(title) ?: return false
            val index = capacitiesList.indexOf(capacity)
            if (index < 0) return false
            return index >= range.start.roundToInt() && index <= range.endInclusive.roundToInt()
        }

        // Same untouched/full convention as matchesCapacityRange — a product with no
        // price ("Цена по запросу") only drops out once the user actually narrows the range.
        fun matchesPriceRange(priceLei: Int?, range: ClosedFloatingPointRange<Float>?): Boolean {
            if (range == null) return true
            if (priceLei == null) return false
            return priceLei >= range.start.roundToInt() && priceLei <= range.endInclusive.roundToInt()
        }

        // Priority: memory type (DDR*) > disk type (SSD/HDD) > interface as a fallback
        // (NVMe/SATA) — most disk titles mention SSD/HDD explicitly alongside the
        // interface, so SSD/HDD is the more meaningful "type" when both are present.
        fun extractType(title: String): String? =
            MEMORY_TYPE_REGEX.find(title)?.value?.uppercase()
                ?: DISK_TYPE_REGEX.find(title)?.value?.uppercase()
                ?: INTERFACE_TYPE_REGEX.find(title)?.value?.uppercase()
    }
}
