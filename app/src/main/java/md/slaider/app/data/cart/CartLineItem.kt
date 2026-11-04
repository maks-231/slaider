package md.slaider.app.data.cart

import md.slaider.app.data.model.Product

data class CartLineItem(
    val product: Product,
    val quantity: Int,
) {
    val subtotalLei: Int get() = (product.priceLei ?: 0) * quantity
}
