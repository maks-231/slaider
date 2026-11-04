package md.slaider.app.data.cart

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import md.slaider.app.data.catalog.toDomain
import md.slaider.app.data.local.catalog.CatalogDao

@Singleton
class CartRepository @Inject constructor(
    private val cartDao: CartDao,
    private val catalogDao: CatalogDao,
) {

    val lineItems: Flow<List<CartLineItem>> = combine(
        cartDao.observeAll(),
        catalogDao.observeAllProducts(),
    ) { cartEntities, productEntities ->
        val productsById = productEntities.associateBy { it.id }
        cartEntities.mapNotNull { entity ->
            productsById[entity.productId]?.toDomain()?.let { product ->
                CartLineItem(product = product, quantity = entity.quantity)
            }
        }
    }

    suspend fun addToCart(productId: String, quantity: Int) {
        val existing = cartDao.find(productId)
        val newQuantity = (existing?.quantity ?: 0) + quantity
        cartDao.upsert(CartItemEntity(productId, newQuantity))
    }

    suspend fun setQuantity(productId: String, quantity: Int) {
        if (quantity <= 0) {
            cartDao.deleteById(productId)
        } else {
            cartDao.upsert(CartItemEntity(productId, quantity))
        }
    }

    suspend fun remove(productId: String) {
        cartDao.deleteById(productId)
    }

    suspend fun clear() {
        cartDao.clear()
    }
}
