package md.slaider.app.ui.cart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import md.slaider.app.data.cart.CartLineItem
import md.slaider.app.data.cart.CartRepository

@HiltViewModel
class CartViewModel @Inject constructor(
    private val cartRepository: CartRepository,
) : ViewModel() {

    val lineItems: StateFlow<List<CartLineItem>> = cartRepository.lineItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalLei: StateFlow<Int> = lineItems
        .map { items -> items.sumOf { it.subtotalLei } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val itemCount: StateFlow<Int> = lineItems
        .map { items -> items.sumOf { it.quantity } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun increment(productId: String, currentQuantity: Int) {
        viewModelScope.launch { cartRepository.setQuantity(productId, currentQuantity + 1) }
    }

    fun decrement(productId: String, currentQuantity: Int) {
        viewModelScope.launch { cartRepository.setQuantity(productId, currentQuantity - 1) }
    }

    fun remove(productId: String) {
        viewModelScope.launch { cartRepository.remove(productId) }
    }
}
