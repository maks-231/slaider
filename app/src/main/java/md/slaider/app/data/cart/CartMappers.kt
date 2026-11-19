package md.slaider.app.data.cart

import md.slaider.app.data.remote.dto.CartItemOutDto

fun CartItemOutDto.toEntity() = CartItemEntity(
    productId = productId,
    quantity = quantity,
)
