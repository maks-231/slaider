package md.slaider.app.data.cart

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import md.slaider.app.data.sample.SampleCatalog

@Singleton
class CartRepository @Inject constructor(
    private val cartDao: CartDao,
) {

    val lineItems: Flow<List<CartLineItem>> = cartDao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            SampleCatalog.productById(entity.productId)?.let { product ->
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
