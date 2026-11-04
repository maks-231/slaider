package md.slaider.app.data.model

import androidx.annotation.DrawableRes

enum class Availability {
    IN_STOCK,
    ON_ORDER,
}

data class ProductSpec(
    val label: String,
    val value: String,
)

data class Product(
    val id: String,
    val categoryId: String,
    val brand: String?,
    val title: String,
    val listTitle: String,
    val priceLei: Int,
    val availability: Availability,
    val stockQuantity: Int?,
    val sku: String,
    val specs: List<ProductSpec>,
    val description: String,
    @DrawableRes val imageRes: Int,
)
