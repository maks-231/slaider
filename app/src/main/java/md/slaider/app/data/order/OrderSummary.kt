package md.slaider.app.data.order

data class OrderSummary(
    val orderNumber: Int,
    val itemCount: Int,
    val deliveryLabel: String,
    val paymentLabel: String,
    val totalLei: Int,
)
