package md.slaider.app.ui.nav

import app.cash.turbine.test
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import md.slaider.app.data.cart.CartLineItem
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.data.model.Availability
import md.slaider.app.data.model.Product
import md.slaider.app.testutil.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BottomNavViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val cartRepository = mockk<CartRepository>()

    private fun product(id: String) = Product(
        id = id,
        categoryId = "laptops",
        brand = null,
        subcategory = null,
        title = "Товар $id",
        priceLei = 100,
        availability = Availability.IN_STOCK,
        stockQuantity = 1,
        sku = id,
        description = null,
        imageUrl = null,
    )

    @Test
    fun cartItemCount_isZeroForEmptyCart() = runTest(mainDispatcherRule.dispatcher) {
        every { cartRepository.lineItems } returns MutableStateFlow(emptyList())
        val viewModel = BottomNavViewModel(cartRepository)

        viewModel.cartItemCount.test {
            assertEquals(0, awaitItem())
        }
    }

    @Test
    fun cartItemCount_sumsQuantitiesAcrossLineItems() = runTest(mainDispatcherRule.dispatcher) {
        val items = listOf(
            CartLineItem(product = product("sku-1"), quantity = 2),
            CartLineItem(product = product("sku-2"), quantity = 3),
        )
        every { cartRepository.lineItems } returns MutableStateFlow(items)
        val viewModel = BottomNavViewModel(cartRepository)

        viewModel.cartItemCount.test {
            assertEquals(5, awaitItem())
        }
    }

    @Test
    fun cartItemCount_updatesWhenCartChanges() = runTest(mainDispatcherRule.dispatcher) {
        val lineItemsFlow = MutableStateFlow(listOf(CartLineItem(product = product("sku-1"), quantity = 1)))
        every { cartRepository.lineItems } returns lineItemsFlow
        val viewModel = BottomNavViewModel(cartRepository)

        viewModel.cartItemCount.test {
            assertEquals(1, awaitItem())
            lineItemsFlow.value = listOf(CartLineItem(product = product("sku-1"), quantity = 4))
            assertEquals(4, awaitItem())
        }
    }
}
