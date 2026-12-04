package md.slaider.app.data.wishlist

import md.slaider.app.data.model.Availability
import md.slaider.app.data.remote.dto.ProductDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WishlistMappersTest {

    private fun sampleDto(priceLei: Int? = 100, availability: String = "IN_STOCK") = ProductDto(
        id = "sku-1",
        categoryId = "laptops",
        brand = "Acer",
        subcategory = "Ноутбуки",
        title = "Acer Aspire",
        priceLei = priceLei,
        availability = availability,
        stockQuantity = 3,
        description = "Описание",
        imageUrl = "https://example.com/image.jpg",
    )

    @Test
    fun productDto_toDomain_usesIdAsSku() {
        val domain = sampleDto().toDomain()
        assertEquals("sku-1", domain.sku)
    }

    @Test
    fun productDto_toDomain_preservesNullPrice() {
        val domain = sampleDto(priceLei = null).toDomain()
        assertNull(domain.priceLei)
    }

    @Test
    fun productDto_toDomain_fallsBackToOnOrderForUnknownAvailability() {
        val domain = sampleDto(availability = "GARBAGE").toDomain()
        assertEquals(Availability.ON_ORDER, domain.availability)
    }
}
