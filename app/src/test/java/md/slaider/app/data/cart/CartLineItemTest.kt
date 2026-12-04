package md.slaider.app.data.cart

import md.slaider.app.data.model.Availability
import md.slaider.app.data.model.Product
import org.junit.Assert.assertEquals
import org.junit.Test

class CartLineItemTest {

    private fun product(priceLei: Int?) = Product(
        id = "sku-1",
        categoryId = "laptops",
        brand = "Acer",
        subcategory = "Ноутбуки",
        title = "Acer Aspire",
        priceLei = priceLei,
        availability = Availability.IN_STOCK,
        stockQuantity = 3,
        sku = "sku-1",
        description = null,
        imageUrl = null,
    )

    @Test
    fun subtotalLei_multipliesPriceByQuantity() {
        val item = CartLineItem(product = product(priceLei = 50), quantity = 3)
        assertEquals(150, item.subtotalLei)
    }

    @Test
    fun subtotalLei_isZeroWhenPriceIsNull() {
        val item = CartLineItem(product = product(priceLei = null), quantity = 3)
        assertEquals(0, item.subtotalLei)
    }
}
