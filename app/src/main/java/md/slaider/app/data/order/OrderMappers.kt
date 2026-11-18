package md.slaider.app.data.order

import md.slaider.app.data.model.Order
import md.slaider.app.data.model.OrderLineItem
import md.slaider.app.data.model.OrderStatus
import md.slaider.app.data.remote.dto.OrderItemOutDto
import md.slaider.app.data.remote.dto.OrderOutDto

fun OrderItemOutDto.toDomain() = OrderLineItem(
    title = title,
    priceLei = priceLei,
    quantity = quantity,
)

fun OrderOutDto.toDomain() = Order(
    id = id,
    status = runCatching { OrderStatus.valueOf(status) }.getOrDefault(OrderStatus.PENDING),
    deliveryLabel = deliveryLabel,
    paymentLabel = paymentLabel,
    contactName = contactName,
    contactPhone = contactPhone,
    deliveryAddress = deliveryAddress,
    clarifyAddressWithOperator = clarifyAddressWithOperator,
    totalLei = totalLei,
    createdAt = createdAt,
    items = items.map { it.toDomain() },
)
