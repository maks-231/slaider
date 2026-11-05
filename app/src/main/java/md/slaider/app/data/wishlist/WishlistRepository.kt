package md.slaider.app.data.wishlist

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.model.Product
import md.slaider.app.data.remote.SlaiderApi

@Singleton
class WishlistRepository @Inject constructor(
    private val api: SlaiderApi,
    private val authRepository: AuthRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _wishlist = MutableStateFlow<List<Product>>(emptyList())
    val wishlist: StateFlow<List<Product>> = _wishlist.asStateFlow()

    init {
        scope.launch {
            authRepository.currentUser.collectLatest { user ->
                if (user != null) {
                    refresh()
                } else {
                    _wishlist.value = emptyList()
                }
            }
        }
    }

    suspend fun refresh() {
        runCatching { api.getWishlist().map { it.toDomain() } }
            .onSuccess { _wishlist.value = it }
    }

    suspend fun add(productId: String): Result<Unit> =
        runCatching {
            api.addToWishlist(productId)
            refresh()
        }

    suspend fun remove(productId: String): Result<Unit> =
        runCatching {
            api.removeFromWishlist(productId)
            refresh()
        }

    suspend fun toggle(productId: String): Result<Unit> {
        val isWishlisted = _wishlist.value.any { it.id == productId }
        return if (isWishlisted) remove(productId) else add(productId)
    }
}
