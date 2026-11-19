package md.slaider.app.ui.nav

object Destinations {
    const val CATALOG = "catalog"
    const val ACCOUNT = "account"
    const val CART = "cart"
    const val CHECKOUT = "checkout"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val WISHLIST = "wishlist"
    const val ORDER_HISTORY = "orderHistory"
    const val TERMS = "terms"

    const val PRODUCT_LIST_PATTERN = "productList/{categoryId}"
    fun productList(categoryId: String) = "productList/$categoryId"

    const val PRODUCT_DETAIL_PATTERN = "productDetail/{productId}"
    fun productDetail(productId: String) = "productDetail/$productId"

    const val ORDER_CONFIRMED_PATTERN = "orderConfirmed/{orderId}"
    fun orderConfirmed(orderId: Int) = "orderConfirmed/$orderId"

    const val ORDER_DETAIL_PATTERN = "orderDetail/{orderId}"
    fun orderDetail(orderId: Int) = "orderDetail/$orderId"

    /** Routes on which the bottom tab bar is shown. */
    val bottomBarRoutes = setOf(CATALOG, PRODUCT_LIST_PATTERN, CART, ACCOUNT)
}
