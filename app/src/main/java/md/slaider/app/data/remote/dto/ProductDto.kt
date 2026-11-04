package md.slaider.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProductDto(
    val id: String,
    @SerialName("category_id") val categoryId: String,
    val brand: String?,
    val title: String,
    @SerialName("price_lei") val priceLei: Int?,
    val availability: String,
    @SerialName("stock_quantity") val stockQuantity: Int?,
    val description: String?,
    @SerialName("image_url") val imageUrl: String?,
    @SerialName("source_url") val sourceUrl: String,
)
