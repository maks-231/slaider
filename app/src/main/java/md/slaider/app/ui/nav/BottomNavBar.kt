package md.slaider.app.ui.nav

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import md.slaider.app.R
import md.slaider.app.ui.strings.loc

private data class BottomNavTab(
    val route: String,
    val labelRu: String,
    val labelRo: String,
    @DrawableRes val icon: Int,
)

private val tabs = listOf(
    BottomNavTab(Destinations.CATALOG, "Каталог", "Catalog", R.drawable.nav_catalog),
    BottomNavTab(Destinations.CART, "Корзина", "Coș", R.drawable.nav_cart),
    BottomNavTab(Destinations.ACCOUNT, "Аккаунт", "Cont", R.drawable.nav_account),
)

@Composable
fun SlaiderBottomNavBar(
    navController: NavHostController,
    viewModel: BottomNavViewModel = hiltViewModel(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val cartItemCount by viewModel.cartItemCount.collectAsState()

    NavigationBar {
        tabs.forEach { tab ->
            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
            val label = loc(ru = tab.labelRu, ro = tab.labelRo)
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    val icon = @Composable {
                        Image(
                            painter = painterResource(tab.icon),
                            contentDescription = label,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    if (tab.route == Destinations.CART && cartItemCount > 0) {
                        BadgedBox(badge = { Badge { Text(cartItemCount.toString()) } }) { icon() }
                    } else {
                        icon()
                    }
                },
                label = { Text(label) },
            )
        }
    }
}
