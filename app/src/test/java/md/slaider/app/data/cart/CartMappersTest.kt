package md.slaider.app.data.cart

import md.slaider.app.data.remote.dto.CartItemOutDto
import org.junit.Assert.assertEquals
import org.junit.Test

class CartMappersTest {

    @Test
    fun cartItemOutDto_toEntity_copiesProductIdAndQuantity() {
        val dto = CartItemOutDto(productId = "sku-1", quantity = 3)
        val entity = dto.toEntity()
        assertEquals("sku-1", entity.productId)
        assertEquals(3, entity.quantity)
    }
}
