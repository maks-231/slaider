package md.slaider.app.data.local.catalog

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {

    @Upsert
    suspend fun upsertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    /** Full replace, not a plain upsert — otherwise categories removed from a fresh
     * API response would linger in Room forever (same staleness bug as the backend
     * scraper's merge-only upsert). */
    @Transaction
    suspend fun replaceCategories(categories: List<CategoryEntity>) {
        deleteAllCategories()
        upsertCategories(categories)
    }

    @Query("SELECT * FROM categories ORDER BY CASE WHEN id = 'phones' THEN 0 ELSE 1 END, title")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Upsert
    suspend fun upsertProducts(products: List<ProductEntity>)

    @Upsert
    suspend fun upsertProduct(product: ProductEntity)

    @Query("DELETE FROM products WHERE categoryId = :categoryId")
    suspend fun deleteProductsByCategory(categoryId: String)

    /** Full replace for a category's products — see replaceCategories() for why a plain
     * upsert isn't enough. */
    @Transaction
    suspend fun replaceProductsForCategory(categoryId: String, products: List<ProductEntity>) {
        deleteProductsByCategory(categoryId)
        upsertProducts(products)
    }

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
