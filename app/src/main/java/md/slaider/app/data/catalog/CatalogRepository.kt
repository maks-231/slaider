package md.slaider.app.data.catalog

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import md.slaider.app.data.local.catalog.CatalogDao
import md.slaider.app.data.model.Category
import md.slaider.app.data.model.Product
import md.slaider.app.data.remote.SlaiderApi

@Singleton
class CatalogRepository @Inject constructor(
    private val api: SlaiderApi,
    private val dao: CatalogDao,
) {

    val categories: Flow<List<Category>> =
        dao.observeCategories().map { entities -> entities.map { it.toDomain() } }

    suspend fun refreshCategories() {
        val dtos = api.getCategories()
        dao.replaceCategories(dtos.map { it.toEntity() })
    }

    fun productsByCategory(categoryId: String): Flow<List<Product>> =
        dao.observeProductsByCategory(categoryId).map { entities -> entities.map { it.toDomain() } }

    suspend fun refreshCategoryProducts(categoryId: String) {
        val dtos = api.getCategoryProducts(categoryId)
        dao.replaceProductsForCategory(categoryId, dtos.map { it.toEntity() })
    }

    fun product(productId: String): Flow<Product?> =
        dao.observeProduct(productId).map { it?.toDomain() }

    suspend fun refreshProduct(productId: String) {
        val dto = api.getProduct(productId)
        dao.upsertProduct(dto.toEntity())
    }

    suspend fun relatedProducts(categoryId: String, excludeProductId: String): List<Product> =
        dao.relatedProducts(categoryId, excludeProductId).map { it.toDomain() }

    /** Re-fetches categories plus every category that currently has cached
     * products — needed after a language switch, since CategoryEntity/
     * ProductEntity have no language column, so Room just holds text in
     * whichever language last answered. Without this, a screen already in
     * the back stack (not currently composed) would keep showing the old
     * language until something else happened to trigger a refresh. */
    suspend fun refetchAllCached() {
        refreshCategories()
        val categoryIds = dao.observeAllProducts().first().map { it.categoryId }.distinct()
        categoryIds.forEach { refreshCategoryProducts(it) }
    }

    /** Tries the live search API first (richer, covers uncached categories); falls back
     * to whatever's already cached locally if the backend is unreachable. */
    suspend fun search(query: String): List<Product> {
        return try {
            val dtos = api.search(query)
            dao.upsertProducts(dtos.map { it.toEntity() })
            dtos.map { it.toEntity().toDomain() }
        } catch (_: Exception) {
            dao.searchProducts(query).map { it.toDomain() }
        }
    }
}
