package md.slaider.app.ui.productdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.data.model.Product
import md.slaider.app.data.sample.SampleCatalog

@HiltViewModel
class ProductDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val cartRepository: CartRepository,
) : ViewModel() {

    private val productId: String = checkNotNull(savedStateHandle["productId"])

    val product: Product? = SampleCatalog.productById(productId)

    val relatedProducts: List<Product> = product?.let { current ->
        SampleCatalog.productsByCategory(current.categoryId)
            .filter { it.id != current.id }
            .take(2)
    } ?: emptyList()

    private val _quantity = MutableStateFlow(1)
    val quantity: StateFlow<Int> = _quantity

    private val _addedToCartEvent = MutableSharedFlow<Unit>()
    val addedToCartEvent: SharedFlow<Unit> = _addedToCartEvent

    fun incrementQuantity() {
        val max = product?.stockQuantity
        _quantity.value = if (max != null) minOf(_quantity.value + 1, max) else _quantity.value + 1
    }

    fun decrementQuantity() {
        _quantity.value = maxOf(1, _quantity.value - 1)
    }

    fun addToCart() {
        val current = product ?: return
        viewModelScope.launch {
            cartRepository.addToCart(current.id, _quantity.value)
            _addedToCartEvent.emit(Unit)
        }
    }
}
