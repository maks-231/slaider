package md.slaider.app.ui.checkout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.cart.CartLineItem
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.data.order.OrderRepository
import retrofit2.HttpException

@HiltViewModel
class CheckoutViewModel @Inject constructor(
    private val cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
    private val authRepository: AuthRepository,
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

    private val _deliveryAddress = MutableStateFlow("")
    val deliveryAddress: StateFlow<String> = _deliveryAddress

    // Deliberately not part of canSubmit — the address is optional, this
    // checkbox just lets a customer skip typing it in favor of a phone call.
    private val _clarifyAddressWithOperator = MutableStateFlow(false)
    val clarifyAddressWithOperator: StateFlow<Boolean> = _clarifyAddressWithOperator

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _orderConfirmedEvent = MutableSharedFlow<Int>()
    val orderConfirmedEvent: SharedFlow<Int> = _orderConfirmedEvent

    // replay = 1: unlike ProductDetailViewModel's wishlist-tap gate (which only ever
    // fires well after the screen's LaunchedEffect is already collecting), this one
    // fires from init — viewModelScope.launch runs on Dispatchers.Main.immediate, so
    // with zero active collectors at that exact moment, a replay=0 emit() just
    // discards the value instead of suspending, and the login redirect is silently
    // lost, letting a logged-out user see (and submit from) the checkout screen.
    private val _navigateToLoginEvent = MutableSharedFlow<Unit>(replay = 1)
    val navigateToLoginEvent: SharedFlow<Unit> = _navigateToLoginEvent

    val canSubmit: StateFlow<Boolean> = combine(_contactName, _contactPhone) { name, phone ->
        name.isNotBlank() && phone.isNotBlank()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        viewModelScope.launch {
            val user = authRepository.currentUser.value
            if (user == null) {
                _navigateToLoginEvent.emit(Unit)
            } else {
                // Pre-fill from the account so a returning customer doesn't
                // retype their own name/phone on every order — still editable,
                // just a starting point rather than a hard requirement.
                _contactName.value = user.name
                _contactPhone.value = user.phone
            }
        }
    }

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

    fun onDeliveryAddressChange(value: String) {
        _deliveryAddress.value = value
    }

    fun onClarifyAddressWithOperatorChange(value: Boolean) {
        _clarifyAddressWithOperator.value = value
    }

    fun confirmOrder() {
        viewModelScope.launch {
            val items = lineItems.first()
            if (items.isEmpty()) return@launch

            _isSubmitting.value = true
            _errorMessage.value = null

            orderRepository.placeOrder(
                deliveryMethod = _selectedDelivery.value.name,
                deliveryLabel = _selectedDelivery.value.title,
                paymentMethod = _selectedPayment.value.name,
                paymentLabel = _selectedPayment.value.title,
                contactName = _contactName.value,
                contactPhone = _contactPhone.value,
                deliveryAddress = _deliveryAddress.value.trim().ifBlank { null },
                clarifyAddressWithOperator = _clarifyAddressWithOperator.value,
                items = items,
            )
                .onSuccess { order ->
                    cartRepository.clear()
                    _orderConfirmedEvent.emit(order.id)
                }
                .onFailure { error ->
                    // The session can expire between opening checkout and submitting it
                    // (the init-time login gate only checks once, at screen entry) — a
                    // 401 here means "you got logged out", not "check your connection".
                    if (error is HttpException && error.code() == 401) {
                        _navigateToLoginEvent.emit(Unit)
                    } else {
                        _errorMessage.value = "Не удалось отправить заявку — проверьте соединение и попробуйте снова"
                    }
                }

            _isSubmitting.value = false
        }
    }
}
