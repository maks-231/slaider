package md.slaider.app.data.order

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.cart.CartLineItem
import md.slaider.app.data.model.Order
import md.slaider.app.data.remote.SlaiderApi
import md.slaider.app.data.remote.dto.OrderCreateRequestDto
import md.slaider.app.data.remote.dto.OrderItemCreateDto

@Singleton
class OrderRepository @Inject constructor(
    private val api: SlaiderApi,
    private val authRepository: AuthRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _orders = MutableStateFlow<List<Order>>(emptyList())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    init {
        scope.launch {
            authRepository.currentUser.collectLatest { user ->
                if (user != null) {
                    refresh()
                } else {
                    _orders.value = emptyList()
                }
            }
        }
    }

    suspend fun refresh() {
        runCatching { api.getOrders().map { it.toDomain() } }
            .onSuccess { _orders.value = it }
    }

    suspend fun getOrder(orderId: Int): Result<Order> =
        runCatching { api.getOrder(orderId).toDomain() }

    suspend fun placeOrder(
        deliveryMethod: String,
        deliveryLabel: String,
        paymentMethod: String,
        paymentLabel: String,
        contactName: String,
        contactPhone: String,
        deliveryAddress: String?,
        clarifyAddressWithOperator: Boolean,
        items: List<CartLineItem>,
    ): Result<Order> =
        runCatching {
            val request = OrderCreateRequestDto(
                deliveryMethod = deliveryMethod,
                deliveryLabel = deliveryLabel,
                paymentMethod = paymentMethod,
                paymentLabel = paymentLabel,
                contactName = contactName,
                contactPhone = contactPhone,
                deliveryAddress = deliveryAddress,
                clarifyAddressWithOperator = clarifyAddressWithOperator,
                items = items.map { OrderItemCreateDto(productId = it.product.id, quantity = it.quantity) },
            )
            val order = api.createOrder(request).toDomain()
            refresh()
            order
        }
}
