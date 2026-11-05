package md.slaider.app.ui.wishlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.data.model.Product
import md.slaider.app.data.wishlist.WishlistRepository

@HiltViewModel
class WishlistViewModel @Inject constructor(
    private val wishlistRepository: WishlistRepository,
    private val cartRepository: CartRepository,
) : ViewModel() {

    val items: StateFlow<List<Product>> = wishlistRepository.wishlist
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addToCart(productId: String) {
        viewModelScope.launch { cartRepository.addToCart(productId, 1) }
    }

    fun remove(productId: String) {
        viewModelScope.launch { wishlistRepository.remove(productId) }
    }
}
