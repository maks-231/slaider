package md.slaider.app.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import md.slaider.app.ui.account.AccountStubScreen
import md.slaider.app.ui.cart.CartScreen
import md.slaider.app.ui.catalog.CatalogScreen
import md.slaider.app.ui.checkout.CheckoutScreen
import md.slaider.app.ui.orderconfirmed.OrderConfirmedScreen
import md.slaider.app.ui.productdetail.ProductDetailScreen
import md.slaider.app.ui.productlist.ProductListScreen

@Composable
fun SlaiderNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in Destinations.bottomBarRoutes

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                SlaiderBottomNavBar(navController)
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destinations.CATALOG,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destinations.CATALOG) {
                CatalogScreen(
                    onCategoryClick = { categoryId ->
                        navController.navigate(Destinations.productList(categoryId))
                    },
                    onProductClick = { productId ->
                        navController.navigate(Destinations.productDetail(productId))
                    },
                )
            }

            composable(
                route = Destinations.PRODUCT_LIST_PATTERN,
                arguments = listOf(navArgument("categoryId") { type = NavType.StringType }),
            ) {
                ProductListScreen(
                    onBack = { navController.popBackStack() },
                    onProductClick = { productId ->
                        navController.navigate(Destinations.productDetail(productId))
                    },
                )
            }

            composable(
                route = Destinations.PRODUCT_DETAIL_PATTERN,
                arguments = listOf(navArgument("productId") { type = NavType.StringType }),
            ) {
                ProductDetailScreen(
                    onBack = { navController.popBackStack() },
                    onProductClick = { productId ->
                        // No launchSingleTop here: it matches by route *pattern*, so
                        // navigating product -> related product (same pattern, different
                        // id) would silently no-op instead of pushing the new product.
                        navController.navigate(Destinations.productDetail(productId))
                    },
                )
            }

            composable(Destinations.CART) {
                CartScreen(
                    onCheckout = { navController.navigate(Destinations.CHECKOUT) },
                    onBrowseCatalog = {
                        navController.navigate(Destinations.CATALOG) {
                            popUpTo(Destinations.CATALOG) { inclusive = true }
                        }
                    },
                )
            }

            composable(Destinations.CHECKOUT) {
                CheckoutScreen(
                    onBack = { navController.popBackStack() },
                    onOrderConfirmed = {
                        navController.navigate(Destinations.ORDER_CONFIRMED) {
                            popUpTo(Destinations.CART) { inclusive = true }
                        }
                    },
                )
            }

            composable(Destinations.ORDER_CONFIRMED) {
                OrderConfirmedScreen(
                    onReturnToCatalog = {
                        navController.navigate(Destinations.CATALOG) {
                            popUpTo(Destinations.CATALOG) { inclusive = true }
                        }
                    },
                )
            }

            composable(Destinations.ACCOUNT) {
                AccountStubScreen()
            }
        }
    }
}
