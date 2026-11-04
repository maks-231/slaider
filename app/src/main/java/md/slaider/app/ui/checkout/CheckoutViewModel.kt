package md.slaider.app.ui.checkout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import md.slaider.app.data.cart.CartLineItem
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.data.order.LastOrderHolder
import md.slaider.app.data.order.OrderSummary

@HiltViewModel
class CheckoutViewModel @Inject constructor(
    private val cartRepository: CartRepository,
    private val lastOrderHolder: LastOrderHolder,
) : ViewModel() {

    val lineItems: StateFlow<List<CartLineItem>> = cartRepository.lineItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalLei: StateFlow<Int> = lineItems
        .map { items -> items.sumOf { it.subtotalLei } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val itemCount: StateFlow<Int> = lineItems
        .map { items -> items.sumOf { it.quantity } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _selectedDelivery = MutableStateFlow(DeliveryOption.DELIVERY_BALTI)
    val selectedDelivery: StateFlow<DeliveryOption> = _selectedDelivery

    private val _selectedPayment = MutableStateFlow(PaymentOption.CASH)
    val selectedPayment: StateFlow<PaymentOption> = _selectedPayment

    private val _contactName = MutableStateFlow("")
    val contactName: StateFlow<String> = _contactName

    private val _contactPhone = MutableStateFlow("")
    val contactPhone: StateFlow<String> = _contactPhone

    private val _orderConfirmedEvent = MutableSharedFlow<Unit>()
    val orderConfirmedEvent: SharedFlow<Unit> = _orderConfirmedEvent

    val canSubmit: StateFlow<Boolean> = combine(_contactName, _contactPhone) { name, phone ->
        name.isNotBlank() && phone.isNotBlank()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun onDeliverySelected(option: DeliveryOption) {
        _selectedDelivery.value = option
    }

    fun onPaymentSelected(option: PaymentOption) {
        _selectedPayment.value = option
    }

    fun onContactNameChange(value: String) {
        _contactName.value = value
    }

    fun onContactPhoneChange(value: String) {
        _contactPhone.value = value
    }

    fun confirmOrder() {
        viewModelScope.launch {
            val items = lineItems.first()
            if (items.isEmpty()) return@launch

            val summary = OrderSummary(
                orderNumber = Random.nextInt(10_000, 99_999),
                itemCount = items.sumOf { it.quantity },
                deliveryLabel = _selectedDelivery.value.title,
                paymentLabel = _selectedPayment.value.title,
                totalLei = items.sumOf { it.subtotalLei },
            )
            lastOrderHolder.set(summary)
            cartRepository.clear()
            _orderConfirmedEvent.emit(Unit)
        }
    }
}
