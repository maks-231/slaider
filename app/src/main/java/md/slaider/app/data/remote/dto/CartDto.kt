package md.slaider.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CartItemOutDto(
    @SerialName("product_id") val productId: String,
    val quantity: Int,
)

@Serializable
data class CartSetQuantityRequestDto(
    val quantity: Int,
)
