package md.slaider.app.data.local.catalog

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val brand: String?,
    val subcategory: String?,
    val title: String,
    val priceLei: Int?,
    val availability: String,
    val stockQuantity: Int?,
    val description: String?,
    val imageUrl: String?,
)
