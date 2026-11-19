package md.slaider.app.data.cart

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.catalog.toDomain
import md.slaider.app.data.local.catalog.CatalogDao
import md.slaider.app.data.remote.SlaiderApi
import md.slaider.app.data.remote.dto.CartSetQuantityRequestDto

@Singleton
class CartRepository @Inject constructor(
    private val cartDao: CartDao,
    private val catalogDao: CatalogDao,
    private val api: SlaiderApi,
    private val authRepository: AuthRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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

    init {
        // Refresh (GET + replace) is idempotent — safe to run on every
        // non-null emission, including cold-start session restoration and
        // redundant re-fires (e.g. a profile update also touches currentUser).
        // Clear is guarded to only fire on a genuine logout *transition* —
        // not on "being logged out when the app happens to start" — so a
        // guest's locally-persisted cart doesn't get wiped on every launch.
        // The one thing deliberately NOT handled here is merging a guest
        // cart into an account: that's not idempotent (summing quantities
        // twice would double them), so it only happens via the explicit
        // mergeLocalIntoAccount() call from LoginViewModel/RegisterViewModel
        // right after a genuine login/register action — never inferred from
        // this reactive stream, which can't tell a fresh login apart from a
        // cold-start session restore.
        scope.launch {
            var previousUserId: String? = null
            var seenFirst = false
            authRepository.currentUser.collectLatest { user ->
                if (user != null) {
                    refreshFromServer()
                } else if (seenFirst && previousUserId != null) {
                    cartDao.clear()
                }
                previousUserId = user?.id
                seenFirst = true
            }
        }
    }

    private suspend fun refreshFromServer() {
        runCatching { api.getCart() }
            .onSuccess { items -> cartDao.replaceAll(items.map { it.toEntity() }) }
    }

    suspend fun snapshotLocalItems(): List<CartItemEntity> = cartDao.observeAll().first()

    suspend fun mergeLocalIntoAccount(localSnapshot: List<CartItemEntity>) {
        if (localSnapshot.isEmpty()) return

        runCatching {
            val serverQuantities = api.getCart().associate { it.productId to it.quantity }
            for (local in localSnapshot) {
                val combined = (serverQuantities[local.productId] ?: 0) + local.quantity
                api.setCartItemQuantity(local.productId, CartSetQuantityRequestDto(combined))
            }
            api.getCart()
        }.onSuccess { items -> cartDao.replaceAll(items.map { it.toEntity() }) }
    }

    suspend fun addToCart(productId: String, quantity: Int) {
        val existing = cartDao.find(productId)
        val newQuantity = (existing?.quantity ?: 0) + quantity
        setQuantity(productId, newQuantity)
    }

    suspend fun setQuantity(productId: String, quantity: Int) {
        if (authRepository.currentUser.value == null) {
            if (quantity <= 0) {
                cartDao.deleteById(productId)
            } else {
                cartDao.upsert(CartItemEntity(productId, quantity))
            }
            return
        }

        runCatching { api.setCartItemQuantity(productId, CartSetQuantityRequestDto(quantity)) }
            .onSuccess { items -> cartDao.replaceAll(items.map { it.toEntity() }) }
    }

    suspend fun remove(productId: String) {
        setQuantity(productId, 0)
    }

    suspend fun clear() {
        if (authRepository.currentUser.value != null) {
            runCatching { api.clearCart() }
        }
        // Unconditional regardless of the network outcome above — checkout
        // already required a successful order-placement round trip right
        // before this call, so the local cart should empty either way.
        cartDao.clear()
    }
}
