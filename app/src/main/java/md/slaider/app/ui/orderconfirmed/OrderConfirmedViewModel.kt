package md.slaider.app.ui.orderconfirmed

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import md.slaider.app.data.order.LastOrderHolder
import md.slaider.app.data.order.OrderSummary

@HiltViewModel
class OrderConfirmedViewModel @Inject constructor(
    lastOrderHolder: LastOrderHolder,
) : ViewModel() {
    val order: StateFlow<OrderSummary?> = lastOrderHolder.current
}
