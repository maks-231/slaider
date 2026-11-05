package md.slaider.app.ui.productdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.catalog.CatalogRepository
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.data.model.Product
import md.slaider.app.data.wishlist.WishlistRepository

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProductDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val cartRepository: CartRepository,
    private val catalogRepository: CatalogRepository,
    private val authRepository: AuthRepository,
    private val wishlistRepository: WishlistRepository,
) : ViewModel() {

    private val productId: String = checkNotNull(savedStateHandle["productId"])

    val product: StateFlow<Product?> = catalogRepository.product(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isWishlisted: StateFlow<Boolean> = wishlistRepository.wishlist
        .map { items -> items.any { it.id == productId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val relatedProducts: StateFlow<List<Product>> = product
        .filterNotNull()
        .flatMapLatest { current ->
            flow { emit(catalogRepository.relatedProducts(current.categoryId, current.id)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _quantity = MutableStateFlow(1)
    val quantity: StateFlow<Int> = _quantity

    private val _addedToCartEvent = MutableSharedFlow<Unit>()
    val addedToCartEvent: SharedFlow<Unit> = _addedToCartEvent

    private val _navigateToLoginEvent = MutableSharedFlow<Unit>()
    val navigateToLoginEvent: SharedFlow<Unit> = _navigateToLoginEvent

    init {
        viewModelScope.launch {
            runCatching { catalogRepository.refreshProduct(productId) }
        }
    }

    fun incrementQuantity() {
        val max = product.value?.stockQuantity
        _quantity.value = if (max != null) minOf(_quantity.value + 1, max) else _quantity.value + 1
    }

    fun decrementQuantity() {
        _quantity.value = maxOf(1, _quantity.value - 1)
    }

    fun addToCart() {
        val current = product.value ?: return
        viewModelScope.launch {
            cartRepository.addToCart(current.id, _quantity.value)
            _addedToCartEvent.emit(Unit)
        }
    }

    fun onWishlistClick() {
        viewModelScope.launch {
            if (authRepository.currentUser.value == null) {
                _navigateToLoginEvent.emit(Unit)
            } else {
                wishlistRepository.toggle(productId)
            }
        }
    }
}
