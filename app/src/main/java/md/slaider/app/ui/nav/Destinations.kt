package md.slaider.app.ui.nav

object Destinations {
    const val CATALOG = "catalog"
    const val ACCOUNT = "account"
    const val CART = "cart"
    const val CHECKOUT = "checkout"
    const val ORDER_CONFIRMED = "orderConfirmed"

    const val PRODUCT_LIST_PATTERN = "productList/{categoryId}"
    fun productList(categoryId: String) = "productList/$categoryId"

    const val PRODUCT_DETAIL_PATTERN = "productDetail/{productId}"
    fun productDetail(productId: String) = "productDetail/$productId"

    /** Routes on which the bottom tab bar is shown. */
    val bottomBarRoutes = setOf(CATALOG, PRODUCT_LIST_PATTERN, CART, ACCOUNT)
}
