package md.slaider.app.data.model

enum class OrderStatus {
    PENDING,
    DELIVERED,
    CANCELLED,
}

data class OrderLineItem(
    val title: String,
    val priceLei: Int,
    val quantity: Int,
)

data class Order(
    val id: Int,
    val status: OrderStatus,
    val deliveryLabel: String,
    val paymentLabel: String,
    val contactName: String,
    val contactPhone: String,
    val deliveryAddress: String?,
    val clarifyAddressWithOperator: Boolean,
    val totalLei: Int,
    val createdAt: String,
    val items: List<OrderLineItem>,
)
