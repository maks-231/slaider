package md.slaider.app.data.cart

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.local.catalog.CatalogDao
import md.slaider.app.data.model.User
import md.slaider.app.data.remote.SlaiderApi
import md.slaider.app.data.remote.dto.CartItemOutDto
import md.slaider.app.data.remote.dto.CartSetQuantityRequestDto
import org.junit.Assert.assertEquals
import org.junit.Test

class CartRepositoryTest {

    private val cartDao = mockk<CartDao>(relaxed = true)
    private val catalogDao = mockk<CatalogDao> {
        every { observeAllProducts() } returns flowOf(emptyList())
    }
    private val api = mockk<SlaiderApi>()
    private val authRepository = mockk<AuthRepository>()

    private fun repository(currentUser: MutableStateFlow<User?>): CartRepository {
        every { authRepository.currentUser } returns currentUser
        return CartRepository(cartDao, catalogDao, api, authRepository)
    }

    private val sampleUser = User(id = "u1", name = "Ion", email = "ion@example.com", phone = "+37360000000")

    @Test
    fun setQuantity_whenLoggedOut_writesDirectlyToDaoWithoutTouchingApi() = runTest {
        val repository = repository(MutableStateFlow(null))

        repository.setQuantity("sku-1", 3)

        coVerify { cartDao.upsert(CartItemEntity("sku-1", 3)) }
        coVerify(exactly = 0) { api.setCartItemQuantity(any(), any()) }
    }

    @Test
    fun setQuantity_whenLoggedOutAndQuantityIsZeroOrLess_deletesFromDao() = runTest {
        val repository = repository(MutableStateFlow(null))

        repository.setQuantity("sku-1", 0)

        coVerify { cartDao.deleteById("sku-1") }
    }

    @Test
    fun setQuantity_whenLoggedIn_callsApiThenReplacesDaoFromResponse() = runTest {
        val repository = repository(MutableStateFlow(sampleUser))
        val response = listOf(CartItemOutDto(productId = "sku-1", quantity = 5))
        coEvery { api.setCartItemQuantity("sku-1", CartSetQuantityRequestDto(5)) } returns response

        repository.setQuantity("sku-1", 5)

        coVerify { api.setCartItemQuantity("sku-1", CartSetQuantityRequestDto(5)) }
        coVerify { cartDao.replaceAll(response.map { it.toEntity() }) }
    }

    @Test
    fun setQuantity_whenLoggedInAndApiFails_leavesDaoUntouched() = runTest {
        val repository = repository(MutableStateFlow(sampleUser))
        coEvery { api.setCartItemQuantity(any(), any()) } throws RuntimeException("network down")

        repository.setQuantity("sku-1", 5)

        coVerify(exactly = 0) { cartDao.replaceAll(any()) }
    }

    @Test
    fun clear_whenLoggedIn_callsApiClearAndAlwaysClearsDaoRegardlessOfApiOutcome() = runTest {
        val repository = repository(MutableStateFlow(sampleUser))
        coEvery { api.clearCart() } throws RuntimeException("network down")

        repository.clear()

        coVerify { api.clearCart() }
        coVerify { cartDao.clear() }
    }

    @Test
    fun clear_whenLoggedOut_onlyClearsDaoWithoutCallingApi() = runTest {
        val repository = repository(MutableStateFlow(null))

        repository.clear()

        coVerify(exactly = 0) { api.clearCart() }
        coVerify { cartDao.clear() }
    }

    @Test
    fun addToCart_sumsWithExistingQuantity() = runTest {
        val repository = repository(MutableStateFlow(null))
        coEvery { cartDao.find("sku-1") } returns CartItemEntity("sku-1", 2)

        repository.addToCart("sku-1", 3)

        coVerify { cartDao.upsert(CartItemEntity("sku-1", 5)) }
    }

    @Test
    fun snapshotLocalItems_returnsCurrentDaoContents() = runTest {
        val repository = repository(MutableStateFlow(null))
        val items = listOf(CartItemEntity("sku-1", 2))
        every { cartDao.observeAll() } returns flowOf(items)

        assertEquals(items, repository.snapshotLocalItems())
    }

    @Test
    fun mergeLocalIntoAccount_doesNothingForEmptySnapshot() = runTest {
        // Logged-out here deliberately — mergeLocalIntoAccount() itself has no
        // login check (callers only invoke it right after a successful login),
        // and a logged-in currentUser would make the init block's own reactive
        // refreshFromServer() call api.getCart() too, confounding this exact-
        // call-count assertion with an unrelated, legitimate call.
        val repository = repository(MutableStateFlow(null))

        repository.mergeLocalIntoAccount(emptyList())

        coVerify(exactly = 0) { api.getCart() }
    }

    @Test
    fun mergeLocalIntoAccount_sumsLocalAndServerQuantitiesBeforeSendingToApi() = runTest {
        val repository = repository(MutableStateFlow(sampleUser))
        coEvery { api.getCart() } returns listOf(CartItemOutDto("sku-1", 4))
        coEvery { api.setCartItemQuantity(any(), any()) } returns emptyList()

        repository.mergeLocalIntoAccount(listOf(CartItemEntity("sku-1", 2)))

        coVerify { api.setCartItemQuantity("sku-1", CartSetQuantityRequestDto(6)) }
    }

    @Test
    fun mergeLocalIntoAccount_sendsLocalQuantityAsIsWhenProductAbsentServerSide() = runTest {
        val repository = repository(MutableStateFlow(sampleUser))
        coEvery { api.getCart() } returns emptyList()
        coEvery { api.setCartItemQuantity(any(), any()) } returns emptyList()

        repository.mergeLocalIntoAccount(listOf(CartItemEntity("sku-1", 2)))

        coVerify { api.setCartItemQuantity("sku-1", CartSetQuantityRequestDto(2)) }
    }

    // These three rely on CartRepository's internal init-block coroutine, which
    // runs on a hardcoded real Dispatchers.IO (not injectable) — runBlocking
    // (real time) rather than runTest (virtual time) so coVerify's timeout
    // polling actually gives that background coroutine real wall-clock time
    // to run, instead of virtual time fast-forwarding past it.
    @Test
    fun constructingRepositoryWhileAlreadyLoggedIn_onlyRefreshesAndNeverAutoMerges() = runBlocking {
        val serverItems = listOf(CartItemOutDto("sku-1", 9))
        coEvery { api.getCart() } returns serverItems

        repository(MutableStateFlow(sampleUser))

        coVerify(timeout = 2000) { cartDao.replaceAll(serverItems.map { it.toEntity() }) }
        coVerify(exactly = 0) { api.setCartItemQuantity(any(), any()) }
    }

    @Test
    fun startingLoggedOut_neverClearsLocalCartOnConstruction() = runBlocking {
        repository(MutableStateFlow(null))
        delay(300)

        coVerify(exactly = 0) { cartDao.clear() }
    }

    @Test
    fun transitioningFromLoggedInToLoggedOut_clearsLocalCart() = runBlocking {
        coEvery { api.getCart() } returns emptyList()
        val userFlow = MutableStateFlow<User?>(sampleUser)
        val repository = repository(userFlow)
        coVerify(timeout = 2000) { cartDao.replaceAll(emptyList()) }

        userFlow.value = null

        coVerify(timeout = 2000) { cartDao.clear() }
    }
}
