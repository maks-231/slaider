package md.slaider.app.data.order

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.cart.CartLineItem
import md.slaider.app.data.model.Availability
import md.slaider.app.data.model.Product
import md.slaider.app.data.model.User
import md.slaider.app.data.remote.SlaiderApi
import md.slaider.app.data.remote.dto.OrderCreateRequestDto
import md.slaider.app.data.remote.dto.OrderItemCreateDto
import md.slaider.app.data.remote.dto.OrderItemOutDto
import md.slaider.app.data.remote.dto.OrderOutDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderRepositoryTest {

    private val api = mockk<SlaiderApi>()
    private val authRepository = mockk<AuthRepository>()

    private fun repository(currentUser: MutableStateFlow<User?> = MutableStateFlow(null)): OrderRepository {
        every { authRepository.currentUser } returns currentUser
        val repository = OrderRepository(api, authRepository)
        runBlocking { delay(100) }
        return repository
    }

    private fun orderDto(id: Int = 1) = OrderOutDto(
        id = id,
        status = "PENDING",
        deliveryLabel = "Доставка по Бельцам",
        paymentLabel = "Наличными при получении",
        contactName = "Ion",
        contactPhone = "+37360000000",
        deliveryAddress = null,
        clarifyAddressWithOperator = false,
        totalLei = 100,
        createdAt = "2026-12-03T12:00:00",
        items = listOf(OrderItemOutDto("sku-1", "Товар", 100, 1)),
    )

    private fun sampleProduct() = Product(
        id = "sku-1",
        categoryId = "laptops",
        brand = "Acer",
        subcategory = "Ноутбуки",
        title = "Acer Aspire",
        priceLei = 100,
        availability = Availability.IN_STOCK,
        stockQuantity = 3,
        sku = "sku-1",
        description = null,
        imageUrl = null,
    )

    @Test
    fun getOrder_returnsMappedDomainOrder() = runTest {
        coEvery { api.getOrder(1) } returns orderDto(1)
        val repository = repository()

        val result = repository.getOrder(1)

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()?.id)
    }

    @Test
    fun getOrder_onApiFailure_returnsFailureResult() = runTest {
        coEvery { api.getOrder(1) } throws RuntimeException("not found")
        val repository = repository()

        val result = repository.getOrder(1)

        assertTrue(result.isFailure)
    }

    @Test
    fun placeOrder_sendsOneCreateDtoPerLineItemWithProductIdAndQuantity() = runTest {
        coEvery { api.createOrder(any()) } returns orderDto()
        coEvery { api.getOrders() } returns emptyList()
        val repository = repository()
        val items = listOf(CartLineItem(product = sampleProduct(), quantity = 3))

        repository.placeOrder(
            deliveryMethod = "DELIVERY_BALTI",
            deliveryLabel = "Доставка по Бельцам",
            paymentMethod = "CASH",
            paymentLabel = "Наличными при получении",
            contactName = "Ion",
            contactPhone = "+37360000000",
            deliveryAddress = null,
            clarifyAddressWithOperator = false,
            items = items,
        )

        coVerify {
            api.createOrder(
                OrderCreateRequestDto(
                    deliveryMethod = "DELIVERY_BALTI",
                    deliveryLabel = "Доставка по Бельцам",
                    paymentMethod = "CASH",
                    paymentLabel = "Наличными при получении",
                    contactName = "Ion",
                    contactPhone = "+37360000000",
                    deliveryAddress = null,
                    clarifyAddressWithOperator = false,
                    items = listOf(OrderItemCreateDto(productId = "sku-1", quantity = 3)),
                ),
            )
        }
    }

    @Test
    fun placeOrder_onSuccess_refetchesOrderList() = runTest {
        coEvery { api.createOrder(any()) } returns orderDto()
        coEvery { api.getOrders() } returns listOf(orderDto())
        val repository = repository()

        repository.placeOrder(
            deliveryMethod = "PICKUP",
            deliveryLabel = "Самовывоз",
            paymentMethod = "CASH",
            paymentLabel = "Наличными при получении",
            contactName = "Ion",
            contactPhone = "+37360000000",
            deliveryAddress = null,
            clarifyAddressWithOperator = false,
            items = listOf(CartLineItem(product = sampleProduct(), quantity = 1)),
        )

        assertEquals(1, repository.orders.value.size)
    }

    @Test
    fun placeOrder_onApiFailure_returnsFailureResultWithoutRefetching() = runTest {
        coEvery { api.createOrder(any()) } throws RuntimeException("network down")
        val repository = repository()

        val result = repository.placeOrder(
            deliveryMethod = "PICKUP",
            deliveryLabel = "Самовывоз",
            paymentMethod = "CASH",
            paymentLabel = "Наличными при получении",
            contactName = "Ion",
            contactPhone = "+37360000000",
            deliveryAddress = null,
            clarifyAddressWithOperator = false,
            items = listOf(CartLineItem(product = sampleProduct(), quantity = 1)),
        )

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { api.getOrders() }
    }
}
