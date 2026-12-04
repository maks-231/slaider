package md.slaider.app.data.order

import md.slaider.app.data.model.OrderStatus
import md.slaider.app.data.remote.dto.OrderItemOutDto
import md.slaider.app.data.remote.dto.OrderOutDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrderMappersTest {

    @Test
    fun orderItemOutDto_toDomain_copiesAllFields() {
        val dto = OrderItemOutDto(productId = "sku-1", title = "Товар", priceLei = 50, quantity = 2)
        val domain = dto.toDomain()
        assertEquals("Товар", domain.title)
        assertEquals(50, domain.priceLei)
        assertEquals(2, domain.quantity)
    }

    private fun sampleOrderDto(status: String = "PENDING", deliveryAddress: String? = null) = OrderOutDto(
        id = 42,
        status = status,
        deliveryLabel = "Доставка по Бельцам",
        paymentLabel = "Наличными при получении",
        contactName = "Ion",
        contactPhone = "+37360000000",
        deliveryAddress = deliveryAddress,
        clarifyAddressWithOperator = false,
        totalLei = 100,
        createdAt = "2026-12-03T12:00:00",
        items = listOf(OrderItemOutDto(productId = "sku-1", title = "Товар", priceLei = 50, quantity = 2)),
    )

    @Test
    fun orderOutDto_toDomain_parsesKnownStatus() {
        val domain = sampleOrderDto(status = "DELIVERED").toDomain()
        assertEquals(OrderStatus.DELIVERED, domain.status)
    }

    @Test
    fun orderOutDto_toDomain_fallsBackToPendingForUnknownStatus() {
        val domain = sampleOrderDto(status = "SOME_FUTURE_STATUS").toDomain()
        assertEquals(OrderStatus.PENDING, domain.status)
    }

    @Test
    fun orderOutDto_toDomain_preservesNullDeliveryAddress() {
        val domain = sampleOrderDto(deliveryAddress = null).toDomain()
        assertNull(domain.deliveryAddress)
    }

    @Test
    fun orderOutDto_toDomain_mapsItemsList() {
        val domain = sampleOrderDto().toDomain()
        assertEquals(1, domain.items.size)
        assertEquals("Товар", domain.items.first().title)
    }
}
