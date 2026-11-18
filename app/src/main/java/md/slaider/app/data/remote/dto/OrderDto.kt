package md.slaider.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OrderItemCreateDto(
    @SerialName("product_id") val productId: String,
    val quantity: Int,
)

@Serializable
data class OrderCreateRequestDto(
    @SerialName("delivery_method") val deliveryMethod: String,
    @SerialName("delivery_label") val deliveryLabel: String,
    @SerialName("payment_method") val paymentMethod: String,
    @SerialName("payment_label") val paymentLabel: String,
    @SerialName("contact_name") val contactName: String,
    @SerialName("contact_phone") val contactPhone: String,
    @SerialName("delivery_address") val deliveryAddress: String?,
    @SerialName("clarify_address_with_operator") val clarifyAddressWithOperator: Boolean,
    val items: List<OrderItemCreateDto>,
)

@Serializable
data class OrderItemOutDto(
    @SerialName("product_id") val productId: String,
    val title: String,
    @SerialName("price_lei") val priceLei: Int,
    val quantity: Int,
)

@Serializable
data class OrderOutDto(
    val id: Int,
    val status: String,
    @SerialName("delivery_label") val deliveryLabel: String,
    @SerialName("payment_label") val paymentLabel: String,
    @SerialName("contact_name") val contactName: String,
    @SerialName("contact_phone") val contactPhone: String,
    @SerialName("delivery_address") val deliveryAddress: String?,
    @SerialName("clarify_address_with_operator") val clarifyAddressWithOperator: Boolean,
    @SerialName("total_lei") val totalLei: Int,
    @SerialName("created_at") val createdAt: String,
    val items: List<OrderItemOutDto>,
)
