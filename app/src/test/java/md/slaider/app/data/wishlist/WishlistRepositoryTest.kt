package md.slaider.app.data.wishlist

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.model.User
import md.slaider.app.data.remote.SlaiderApi
import md.slaider.app.data.remote.dto.ProductDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WishlistRepositoryTest {

    private val api = mockk<SlaiderApi>()
    private val authRepository = mockk<AuthRepository>()
    private val sampleUser = User(id = "u1", name = "Ion", email = "ion@example.com", phone = "+37360000000")

    private fun productDto(id: String = "sku-1") = ProductDto(
        id = id,
        categoryId = "laptops",
        brand = "Acer",
        subcategory = "Ноутбуки",
        title = "Acer Aspire",
        priceLei = 100,
        availability = "IN_STOCK",
        stockQuantity = 3,
        description = null,
        imageUrl = null,
    )

    // The init block's own reactive collectLatest runs on a hardcoded real
    // Dispatchers.IO coroutine, racing against whatever the test does right
    // after construction. A brief real-time wait here lets its first (for a
    // null currentUser: harmless, _wishlist.value = emptyList()) pass settle
    // before handing the repository to the test, so it can't later clobber
    // whatever the test's own explicit refresh()/add()/remove() just set.
    private fun repository(currentUser: MutableStateFlow<User?>): WishlistRepository {
        every { authRepository.currentUser } returns currentUser
        val repository = WishlistRepository(api, authRepository)
        runBlocking { delay(100) }
        return repository
    }

    @Test
    fun refresh_onSuccess_populatesWishlist() = runTest {
        coEvery { api.getWishlist() } returns listOf(productDto())
        val repository = repository(MutableStateFlow(null))

        repository.refresh()

        assertEquals(1, repository.wishlist.value.size)
        assertEquals("sku-1", repository.wishlist.value.first().id)
    }

    @Test
    fun refresh_onFailure_leavesWishlistUnchanged() = runTest {
        coEvery { api.getWishlist() } throws RuntimeException("network down")
        val repository = repository(MutableStateFlow(null))

        repository.refresh()

        assertTrue(repository.wishlist.value.isEmpty())
    }

    @Test
    fun add_callsApiThenRefetches() = runTest {
        coEvery { api.addToWishlist("sku-1") } returns Unit
        coEvery { api.getWishlist() } returns listOf(productDto())
        val repository = repository(MutableStateFlow(null))

        val result = repository.add("sku-1")

        assertTrue(result.isSuccess)
        coVerify { api.addToWishlist("sku-1") }
        assertEquals(1, repository.wishlist.value.size)
    }

    @Test
    fun remove_callsApiThenRefetches() = runTest {
        coEvery { api.removeFromWishlist("sku-1") } returns Unit
        coEvery { api.getWishlist() } returns emptyList()
        val repository = repository(MutableStateFlow(null))

        val result = repository.remove("sku-1")

        assertTrue(result.isSuccess)
        coVerify { api.removeFromWishlist("sku-1") }
    }

    @Test
    fun add_onApiFailure_returnsFailureResult() = runTest {
        coEvery { api.addToWishlist("sku-1") } throws RuntimeException("network down")
        val repository = repository(MutableStateFlow(null))

        val result = repository.add("sku-1")

        assertTrue(result.isFailure)
    }

    @Test
    fun toggle_addsWhenNotAlreadyWishlisted() = runTest {
        coEvery { api.getWishlist() } returns emptyList()
        coEvery { api.addToWishlist("sku-1") } returns Unit
        val repository = repository(MutableStateFlow(null))

        repository.toggle("sku-1")

        coVerify { api.addToWishlist("sku-1") }
        coVerify(exactly = 0) { api.removeFromWishlist(any()) }
    }

    @Test
    fun toggle_removesWhenAlreadyWishlisted() = runTest {
        coEvery { api.getWishlist() } returns listOf(productDto("sku-1"))
        coEvery { api.removeFromWishlist("sku-1") } returns Unit
        val repository = repository(MutableStateFlow(null))
        repository.refresh()

        repository.toggle("sku-1")

        coVerify { api.removeFromWishlist("sku-1") }
        coVerify(exactly = 0) { api.addToWishlist(any()) }
    }

    @Test
    fun constructingRepositoryWhileLoggedIn_refreshesFromServer() = runBlocking {
        coEvery { api.getWishlist() } returns listOf(productDto())

        val repository = repository(MutableStateFlow(sampleUser))

        delay(300)
        assertEquals(1, repository.wishlist.value.size)
    }

    @Test
    fun transitioningToLoggedOut_clearsWishlist() = runBlocking {
        coEvery { api.getWishlist() } returns listOf(productDto())
        val userFlow = MutableStateFlow<User?>(sampleUser)
        val repository = repository(userFlow)
        delay(300)
        assertEquals(1, repository.wishlist.value.size)

        userFlow.value = null
        delay(300)

        assertTrue(repository.wishlist.value.isEmpty())
    }
}
