package md.slaider.app.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import md.slaider.app.ui.account.AccountScreen
import md.slaider.app.ui.auth.LoginScreen
import md.slaider.app.ui.auth.RegisterScreen
import md.slaider.app.ui.cart.CartScreen
import md.slaider.app.ui.catalog.CatalogScreen
import md.slaider.app.ui.checkout.CheckoutScreen
import md.slaider.app.ui.legal.TermsScreen
import md.slaider.app.ui.orderconfirmed.OrderConfirmedScreen
import md.slaider.app.ui.orderhistory.OrderDetailScreen
import md.slaider.app.ui.orderhistory.OrderHistoryScreen
import md.slaider.app.ui.productdetail.ProductDetailScreen
import md.slaider.app.ui.productlist.ProductListScreen
import md.slaider.app.ui.strings.AppLanguageViewModel
import md.slaider.app.ui.strings.LocalAppLanguage
import md.slaider.app.ui.wishlist.WishlistScreen

@Composable
fun SlaiderNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in Destinations.bottomBarRoutes

    val languageViewModel: AppLanguageViewModel = hiltViewModel()
    val language by languageViewModel.language.collectAsState()

    CompositionLocalProvider(LocalAppLanguage provides language) {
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
                    onNavigateToLogin = { navController.navigate(Destinations.LOGIN) },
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
                    onOrderConfirmed = { orderId ->
                        navController.navigate(Destinations.orderConfirmed(orderId)) {
                            popUpTo(Destinations.CART) { inclusive = true }
                        }
                    },
                    onNavigateToLogin = { navController.navigate(Destinations.LOGIN) },
                )
            }

            composable(
                route = Destinations.ORDER_CONFIRMED_PATTERN,
                arguments = listOf(navArgument("orderId") { type = NavType.IntType }),
            ) {
                OrderConfirmedScreen(
                    onReturnToCatalog = {
                        navController.navigate(Destinations.CATALOG) {
                            popUpTo(Destinations.CATALOG) { inclusive = true }
                        }
                    },
                    onNavigateToOrderHistory = {
                        navController.navigate(Destinations.ORDER_HISTORY) {
                            popUpTo(Destinations.CATALOG)
                        }
                    },
                )
            }

            composable(Destinations.ORDER_HISTORY) {
                OrderHistoryScreen(
                    onBack = { navController.popBackStack() },
                    onOrderClick = { orderId ->
                        navController.navigate(Destinations.orderDetail(orderId))
                    },
                )
            }

            composable(
                route = Destinations.ORDER_DETAIL_PATTERN,
                arguments = listOf(navArgument("orderId") { type = NavType.IntType }),
            ) {
                OrderDetailScreen(onBack = { navController.popBackStack() })
            }

            composable(Destinations.ACCOUNT) {
                AccountScreen(
                    onNavigateToLogin = { navController.navigate(Destinations.LOGIN) },
                    onNavigateToRegister = { navController.navigate(Destinations.REGISTER) },
                    onNavigateToWishlist = { navController.navigate(Destinations.WISHLIST) },
                    onNavigateToOrderHistory = { navController.navigate(Destinations.ORDER_HISTORY) },
                )
            }

            composable(Destinations.WISHLIST) {
                WishlistScreen(
                    onBack = { navController.popBackStack() },
                    onProductClick = { productId ->
                        navController.navigate(Destinations.productDetail(productId))
                    },
                )
            }

            composable(Destinations.LOGIN) {
                LoginScreen(
                    onLoggedIn = { navController.popBackStack() },
                    onNavigateToRegister = {
                        navController.navigate(Destinations.REGISTER) {
                            popUpTo(Destinations.LOGIN) { inclusive = true }
                        }
                    },
                )
            }

            composable(Destinations.REGISTER) {
                RegisterScreen(
                    onRegistered = { navController.popBackStack(Destinations.ACCOUNT, inclusive = false) },
                    onNavigateToLogin = {
                        navController.navigate(Destinations.LOGIN) {
                            popUpTo(Destinations.REGISTER) { inclusive = true }
                        }
                    },
                    onNavigateToTerms = { navController.navigate(Destinations.TERMS) },
                )
            }

            composable(Destinations.TERMS) {
                TermsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
    }
}
