package md.slaider.app.ui.productlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.ui.common.ProductGridCard
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun ProductListScreen(
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    viewModel: ProductListViewModel = hiltViewModel(),
) {
    val selectedBrand by viewModel.selectedBrand.collectAsState()
    val selectedSubcategory by viewModel.selectedSubcategory.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val products by viewModel.displayedProducts.collectAsState()
    val category by viewModel.category.collectAsState()
    val brands by viewModel.brands.collectAsState()
    val subcategories by viewModel.subcategories.collectAsState()
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 24.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 0.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
            }
            Text(
                text = category?.title ?: "",
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Text(
            text = "Главная / ${category?.title ?: ""}",
            style = MaterialTheme.typography.bodySmall,
            color = SlaiderTextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )

        if (subcategories.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 16.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedSubcategory == null,
                        onClick = { viewModel.onSubcategorySelected(null) },
                        label = { Text("Все") },
                    )
                }
                items(subcategories) { subcategory ->
                    FilterChip(
                        selected = selectedSubcategory == subcategory,
                        onClick = { viewModel.onSubcategorySelected(subcategory) },
                        label = { Text(subcategory) },
                    )
                }
            }
        }

        if (brands.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedBrand == null,
                        onClick = { viewModel.onBrandSelected(null) },
                        label = { Text("Все") },
                    )
                }
                items(brands) { brand ->
                    FilterChip(
                        selected = selectedBrand == brand,
                        onClick = { viewModel.onBrandSelected(brand) },
                        label = { Text(brand) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${products.size} ${pluralProducts(products.size)}",
                style = MaterialTheme.typography.bodySmall,
                color = SlaiderTextSecondary,
            )
            Box {
                Text(
                    text = "Сортировка: ${sortOption.label} ▾",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { sortMenuExpanded = true },
                )
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                    SortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                viewModel.onSortSelected(option)
                                sortMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }

        if (products.isEmpty()) {
            Text(
                text = "Пока нет товаров в этой категории",
                style = MaterialTheme.typography.bodyMedium,
                color = SlaiderTextSecondary,
                modifier = Modifier.padding(top = 24.dp),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(products, key = { it.id }) { product ->
                    ProductGridCard(product = product, onClick = { onProductClick(product.id) })
                }
            }
        }
    }
}

private fun pluralProducts(count: Int): String {
    val mod10 = count % 10
    val mod100 = count % 100
    return when {
        mod10 == 1 && mod100 != 11 -> "товар"
        mod10 in 2..4 && mod100 !in 12..14 -> "товара"
        else -> "товаров"
    }
}
