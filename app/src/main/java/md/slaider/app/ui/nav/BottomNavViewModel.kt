package md.slaider.app.ui.nav

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import md.slaider.app.data.cart.CartRepository

@HiltViewModel
class BottomNavViewModel @Inject constructor(
    cartRepository: CartRepository,
) : ViewModel() {
    val cartItemCount: StateFlow<Int> = cartRepository.lineItems
        .map { items -> items.sumOf { it.quantity } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
