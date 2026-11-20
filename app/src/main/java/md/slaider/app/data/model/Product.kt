package md.slaider.app.data.model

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
    val subcategory: String?,
    val title: String,
    val priceLei: Int?,
    val availability: Availability,
    val stockQuantity: Int?,
    val sku: String,
    val specs: List<ProductSpec> = emptyList(),
    val description: String?,
    val imageUrl: String?,
)
