package md.slaider.app.ui.productlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.ui.common.ProductGridCard
import md.slaider.app.ui.common.toIllustrationRes
import md.slaider.app.ui.theme.SlaiderBackground
import md.slaider.app.ui.theme.SlaiderBorder
import md.slaider.app.ui.theme.SlaiderTextPrimary
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun ProductListScreen(
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    viewModel: ProductListViewModel = hiltViewModel(),
) {
    val selectedBrands by viewModel.selectedBrands.collectAsState()
    val selectedSubcategories by viewModel.selectedSubcategories.collectAsState()
    val selectedCapacities by viewModel.selectedCapacities.collectAsState()
    val selectedTypes by viewModel.selectedTypes.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val products by viewModel.displayedProducts.collectAsState()
    val category by viewModel.category.collectAsState()
    val brands by viewModel.brands.collectAsState()
    val subcategories by viewModel.subcategories.collectAsState()
    val capacities by viewModel.capacities.collectAsState()
    val types by viewModel.types.collectAsState()
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 24.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 0.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
            }
            category?.icon?.let { icon ->
                Image(
                    painter = painterResource(icon.toIllustrationRes()),
                    contentDescription = null,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
            Text(
                text = category?.title ?: "",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Text(
            text = "Главная / ${category?.title ?: ""}",
            style = MaterialTheme.typography.bodySmall,
            color = SlaiderTextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )

        if (subcategories.size > 1 || brands.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                if (subcategories.size > 1) {
                    MultiSelectDropdown(
                        label = "Категория",
                        options = subcategories,
                        selected = selectedSubcategories,
                        onToggle = viewModel::onSubcategoryToggled,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (brands.size > 1) {
                    MultiSelectDropdown(
                        label = "Бренд",
                        options = brands,
                        selected = selectedBrands,
                        onToggle = viewModel::onBrandToggled,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (capacities.size > 1 || types.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
                if (types.size > 1) {
                    MultiSelectDropdown(
                        label = "Тип",
                        options = types,
                        selected = selectedTypes,
                        onToggle = viewModel::onTypeToggled,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (capacities.size > 1) {
                    MultiSelectDropdown(
                        label = "Объём",
                        options = capacities,
                        selected = selectedCapacities,
                        onToggle = viewModel::onCapacityToggled,
                        modifier = Modifier.weight(1f),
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
                OutlinedButton(
                    onClick = { sortMenuExpanded = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SlaiderTextPrimary),
                    border = BorderStroke(1.dp, SlaiderBorder),
                ) {
                    Text(
                        text = "Сортировка: ${sortOption.label}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                    containerColor = SlaiderBackground,
                ) {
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

@Composable
private fun MultiSelectDropdown(
    label: String,
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val summary = when {
        selected.isEmpty() -> "Все"
        else -> selected.joinToString(", ")
    }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SlaiderTextPrimary),
            border = BorderStroke(1.dp, SlaiderBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "$label: $summary",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = SlaiderBackground,
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    leadingIcon = {
                        Checkbox(
                            checked = option in selected,
                            onCheckedChange = { onToggle(option) },
                        )
                    },
                    onClick = { onToggle(option) },
                )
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
