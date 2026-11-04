package md.slaider.app.data.local.catalog

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {

    @Upsert
    suspend fun upsertCategories(categories: List<CategoryEntity>)

    @Query("SELECT * FROM categories ORDER BY title")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Upsert
    suspend fun upsertProducts(products: List<ProductEntity>)

    @Upsert
    suspend fun upsertProduct(product: ProductEntity)

    @Query("SELECT * FROM products WHERE categoryId = :categoryId")
    fun observeProductsByCategory(categoryId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :productId")
    fun observeProduct(productId: String): Flow<ProductEntity?>

    @Query(
        "SELECT * FROM products WHERE categoryId = :categoryId AND id != :excludeId LIMIT :limit",
    )
    suspend fun relatedProducts(categoryId: String, excludeId: String, limit: Int = 6): List<ProductEntity>

    @Query("SELECT * FROM products WHERE title LIKE '%' || :query || '%' LIMIT 50")
    suspend fun searchProducts(query: String): List<ProductEntity>
}
