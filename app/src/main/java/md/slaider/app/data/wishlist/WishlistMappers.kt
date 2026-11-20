package md.slaider.app.data.wishlist

import md.slaider.app.data.model.Availability
import md.slaider.app.data.model.Product
import md.slaider.app.data.remote.dto.ProductDto

fun ProductDto.toDomain() = Product(
    id = id,
    categoryId = categoryId,
    brand = brand,
    subcategory = subcategory,
    title = title,
    priceLei = priceLei,
    availability = runCatching { Availability.valueOf(availability) }.getOrDefault(Availability.ON_ORDER),
    stockQuantity = stockQuantity,
    sku = id,
    description = description,
    imageUrl = imageUrl,
)
