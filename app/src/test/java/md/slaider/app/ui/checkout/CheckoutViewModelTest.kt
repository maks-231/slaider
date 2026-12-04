package md.slaider.app.ui.checkout

import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.cart.CartLineItem
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.data.model.Availability
import md.slaider.app.data.model.Order
import md.slaider.app.data.model.OrderStatus
import md.slaider.app.data.model.Product
import md.slaider.app.data.model.User
import md.slaider.app.data.order.OrderRepository
import md.slaider.app.testutil.MainDispatcherRule
import md.slaider.app.ui.strings.UiError
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class CheckoutViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val cartRepository = mockk<CartRepository>()
    private val orderRepository = mockk<OrderRepository>()
    private val authRepository = mockk<AuthRepository>()

    private val sampleUser = User(id = "u1", name = "Ion", email = "ion@example.com", phone = "+37360000000")

    private fun sampleProduct() = Product(
        id = "sku-1",
        categoryId = "laptops",
        brand = null,
        subcategory = null,
        title = "Товар",
        priceLei = 100,
        availability = Availability.IN_STOCK,
        stockQuantity = 1,
        sku = "sku-1",
        description = null,
        imageUrl = null,
    )

    private fun sampleOrder(id: Int = 1) = Order(
        id = id,
        status = OrderStatus.PENDING,
        deliveryLabel = "Доставка по Бельцам",
        paymentLabel = "Наличными при получении",
        contactName = "Ion",
        contactPhone = "+37360000000",
        deliveryAddress = null,
        clarifyAddressWithOperator = false,
        totalLei = 100,
        createdAt = "2026-12-03T12:00:00",
        items = emptyList(),
    )

    // lineItems/totalLei/itemCount/canSubmit are all WhileSubscribed-shared
    // StateFlows; confirmOrder() calls lineItems.first(), a transient
    // subscribe-then-immediately-cancel collection that can race the
    // WhileSubscribed start-up machinery. Keeping a standing background
    // collector alive for the test's whole lifetime (via TestScope's
    // backgroundScope, auto-cancelled when the test ends) sidesteps that
    // entirely by guaranteeing the upstream sharing is already live before
    // confirmOrder() ever calls .first() on it.
    private fun TestScope.viewModel(
        currentUser: User? = sampleUser,
        lineItems: List<CartLineItem> = emptyList(),
    ): CheckoutViewModel {
        every { authRepository.currentUser } returns MutableStateFlow(currentUser)
        every { cartRepository.lineItems } returns MutableStateFlow(lineItems)
        val viewModel = CheckoutViewModel(cartRepository, orderRepository, authRepository)
        backgroundScope.launch { viewModel.lineItems.collect {} }
        return viewModel
    }

    // Regression test for the bug documented in CLAUDE.md: the init block emits
    // on a MutableSharedFlow with viewModelScope.launch, which runs on
    // Dispatchers.Main.immediate — with replay = 0 a collector that attaches
    // even slightly after init (the realistic case: the Composable's
    // LaunchedEffect only starts after composition) would silently miss the
    // event entirely. replay = 1 must survive a collector subscribing after
    // the event was emitted.
    @Test
    fun navigateToLoginEvent_firesFromInit_andIsStillReceivedByALateCollector() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(currentUser = null)
        advanceUntilIdle()

        viewModel.navigateToLoginEvent.test {
            awaitItem()
        }
    }

    @Test
    fun navigateToLoginEvent_doesNotFireWhenAlreadyLoggedInAtInit() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(currentUser = sampleUser)
        advanceUntilIdle()

        viewModel.navigateToLoginEvent.test {
            expectNoEvents()
        }
    }

    @Test
    fun whenLoggedInAtInit_prefillsContactNameAndPhoneFromAccount() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(currentUser = sampleUser)
        advanceUntilIdle()

        assertEquals("Ion", viewModel.contactName.value)
        assertEquals("+37360000000", viewModel.contactPhone.value)
    }

    @Test
    fun confirmOrder_onSuccess_clearsCartAndEmitsOrderConfirmedEvent() = runTest(mainDispatcherRule.dispatcher) {
        val items = listOf(CartLineItem(product = sampleProduct(), quantity = 1))
        val viewModel = viewModel(lineItems = items)
        advanceUntilIdle()
        coEvery { orderRepository.placeOrder(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.success(sampleOrder(id = 7))
        coEvery { cartRepository.clear() } returns Unit

        viewModel.orderConfirmedEvent.test {
            viewModel.confirmOrder()
            assertEquals(7, awaitItem())
        }
        coVerify { cartRepository.clear() }
    }

    @Test
    fun confirmOrder_withEmptyCart_doesNothing() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(lineItems = emptyList())
        advanceUntilIdle()

        viewModel.confirmOrder()
        advanceUntilIdle()

        coVerify(exactly = 0) { orderRepository.placeOrder(any(), any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun confirmOrder_on401Failure_emitsNavigateToLoginInsteadOfGenericError() = runTest(mainDispatcherRule.dispatcher) {
        val items = listOf(CartLineItem(product = sampleProduct(), quantity = 1))
        val viewModel = viewModel(currentUser = sampleUser, lineItems = items)
        advanceUntilIdle()
        viewModel.navigateToLoginEvent.test { expectNoEvents() }
        val unauthorized = HttpException(Response.error<Any>(401, "".toResponseBody("application/json".toMediaType())))
        coEvery { orderRepository.placeOrder(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.failure(unauthorized)

        viewModel.navigateToLoginEvent.test {
            viewModel.confirmOrder()
            awaitItem()
        }
        assertNull(viewModel.errorMessage.value)
    }

    @Test
    fun confirmOrder_onGenericFailure_setsOrderSubmitFailedError() = runTest(mainDispatcherRule.dispatcher) {
        val items = listOf(CartLineItem(product = sampleProduct(), quantity = 1))
        val viewModel = viewModel(lineItems = items)
        advanceUntilIdle()
        coEvery { orderRepository.placeOrder(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.failure(RuntimeException("network down"))

        viewModel.confirmOrder()
        advanceUntilIdle()

        assertEquals(UiError.ORDER_SUBMIT_FAILED, viewModel.errorMessage.value)
    }

    @Test
    fun confirmOrder_onFailure_doesNotClearCart() = runTest(mainDispatcherRule.dispatcher) {
        val items = listOf(CartLineItem(product = sampleProduct(), quantity = 1))
        val viewModel = viewModel(lineItems = items)
        advanceUntilIdle()
        coEvery { orderRepository.placeOrder(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.failure(RuntimeException("network down"))

        viewModel.confirmOrder()
        advanceUntilIdle()

        coVerify(exactly = 0) { cartRepository.clear() }
    }

    @Test
    fun confirmOrder_sendsTrimmedBlankAddressAsNull() = runTest(mainDispatcherRule.dispatcher) {
        val items = listOf(CartLineItem(product = sampleProduct(), quantity = 1))
        val viewModel = viewModel(lineItems = items)
        advanceUntilIdle()
        viewModel.onDeliveryAddressChange("   ")
        coEvery { orderRepository.placeOrder(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.success(sampleOrder())
        coEvery { cartRepository.clear() } returns Unit

        viewModel.confirmOrder()
        advanceUntilIdle()

        coVerify {
            orderRepository.placeOrder(
                any(), any(), any(), any(), any(), any(),
                deliveryAddress = isNull(),
                clarifyAddressWithOperator = any(),
                items = any(),
            )
        }
    }
}
