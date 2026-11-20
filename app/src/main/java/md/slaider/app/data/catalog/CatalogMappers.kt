package md.slaider.app.data.catalog

import md.slaider.app.data.local.catalog.CategoryEntity
import md.slaider.app.data.local.catalog.ProductEntity
import md.slaider.app.data.model.Availability
import md.slaider.app.data.model.Category
import md.slaider.app.data.model.CategoryIcon
import md.slaider.app.data.model.Product
import md.slaider.app.data.remote.dto.CategoryDto
import md.slaider.app.data.remote.dto.ProductDto

fun CategoryDto.toEntity() = CategoryEntity(id = id, title = title, icon = icon)

fun CategoryEntity.toDomain() = Category(
    id = id,
    title = title,
    icon = runCatching { CategoryIcon.valueOf(icon) }.getOrDefault(CategoryIcon.DESKTOPS),
)

fun ProductDto.toEntity() = ProductEntity(
    id = id,
    categoryId = categoryId,
    brand = brand,
    subcategory = subcategory,
    title = title,
    priceLei = priceLei,
    availability = availability,
    stockQuantity = stockQuantity,
    description = description,
    imageUrl = imageUrl,
)

fun ProductEntity.toDomain() = Product(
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
