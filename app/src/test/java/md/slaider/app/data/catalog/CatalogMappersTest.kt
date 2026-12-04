package md.slaider.app.data.catalog

import md.slaider.app.data.local.catalog.CategoryEntity
import md.slaider.app.data.local.catalog.ProductEntity
import md.slaider.app.data.model.Availability
import md.slaider.app.data.model.CategoryIcon
import md.slaider.app.data.remote.dto.CategoryDto
import md.slaider.app.data.remote.dto.ProductDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogMappersTest {

    @Test
    fun categoryDto_toEntity_copiesAllFields() {
        val dto = CategoryDto(id = "laptops", title = "Ноутбуки", icon = "LAPTOPS")
        val entity = dto.toEntity()
        assertEquals("laptops", entity.id)
        assertEquals("Ноутбуки", entity.title)
        assertEquals("LAPTOPS", entity.icon)
    }

    @Test
    fun categoryEntity_toDomain_parsesKnownIcon() {
        val entity = CategoryEntity(id = "audio", title = "Аудио", icon = "AUDIO")
        val domain = entity.toDomain()
        assertEquals(CategoryIcon.AUDIO, domain.icon)
    }

    @Test
    fun categoryEntity_toDomain_fallsBackToDesktopsForUnknownIcon() {
        val entity = CategoryEntity(id = "mystery", title = "???", icon = "NOT_A_REAL_ICON")
        val domain = entity.toDomain()
        assertEquals(CategoryIcon.DESKTOPS, domain.icon)
    }

    private fun sampleProductDto(
        priceLei: Int? = 100,
        imageUrl: String? = "https://example.com/image.jpg",
        availability: String = "IN_STOCK",
    ) = ProductDto(
        id = "sku-1",
        categoryId = "laptops",
        brand = "Acer",
        subcategory = "Ноутбуки",
        title = "Acer Aspire",
        priceLei = priceLei,
        availability = availability,
        stockQuantity = 3,
        description = "Описание",
        imageUrl = imageUrl,
    )

    @Test
    fun productDto_toEntity_preservesNullPrice() {
        val entity = sampleProductDto(priceLei = null).toEntity()
        assertNull(entity.priceLei)
    }

    @Test
    fun productDto_toEntity_preservesNullImageUrl() {
        val entity = sampleProductDto(imageUrl = null).toEntity()
        assertNull(entity.imageUrl)
    }

    @Test
    fun productEntity_toDomain_parsesKnownAvailability() {
        val entity = sampleProductDto(availability = "ON_ORDER").toEntity()
        val domain = entity.toDomain()
        assertEquals(Availability.ON_ORDER, domain.availability)
    }

    @Test
    fun productEntity_toDomain_fallsBackToOnOrderForUnknownAvailability() {
        val entity = sampleProductDto(availability = "GARBAGE").toEntity()
        val domain = entity.toDomain()
        assertEquals(Availability.ON_ORDER, domain.availability)
    }

    @Test
    fun productEntity_toDomain_usesIdAsSku() {
        val entity = sampleProductDto().toEntity()
        val domain = entity.toDomain()
        assertEquals(entity.id, domain.sku)
    }
}
