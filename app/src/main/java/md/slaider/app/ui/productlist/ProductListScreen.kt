package md.slaider.app.ui.productlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlin.math.roundToInt
import md.slaider.app.ui.common.ProductGridCard
import md.slaider.app.ui.common.toIllustrationRes
import md.slaider.app.ui.strings.LocalAppLanguage
import md.slaider.app.ui.strings.loc
import md.slaider.app.data.settings.AppLanguage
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
    val capacityRange by viewModel.capacityRange.collectAsState()
    val priceRange by viewModel.priceRange.collectAsState()
    val selectedTypes by viewModel.selectedTypes.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val products by viewModel.displayedProducts.collectAsState()
    val category by viewModel.category.collectAsState()
    val brands by viewModel.brands.collectAsState()
    val subcategories by viewModel.subcategories.collectAsState()
    val capacities by viewModel.capacities.collectAsState()
    val priceBounds by viewModel.priceBounds.collectAsState()
    val types by viewModel.types.collectAsState()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var filtersExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // Taps that land on an actual control (filter button, dropdown, slider,
            // product card) are consumed by that control's own clickable/drag detector
            // before reaching here, so this only fires for genuine "outside" taps.
            .pointerInput(filtersExpanded) {
                if (filtersExpanded) {
                    detectTapGestures(onTap = { filtersExpanded = false })
                }
            }
            .padding(horizontal = 20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 24.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 0.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = loc(ru = "Назад", ro = "Înapoi"))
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
            text = "${loc(ru = "Главная", ro = "Acasă")} / ${category?.title ?: ""}",
            style = MaterialTheme.typography.bodySmall,
            color = SlaiderTextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )

        val hasPriceRange = priceBounds.first < priceBounds.last
        val hasFilters = subcategories.size > 1 || brands.size > 1 || types.size > 1 ||
            capacities.size > 1 || hasPriceRange
        if (hasFilters) {
            val activeFilterCount = selectedSubcategories.size + selectedBrands.size +
                selectedTypes.size + (if (capacityRange != null) 1 else 0) +
                (if (priceRange != null) 1 else 0)
            val chevronRotation by animateFloatAsState(
                targetValue = if (filtersExpanded) 180f else 0f,
                label = "filtersChevron",
            )
            OutlinedButton(
                onClick = { filtersExpanded = !filtersExpanded },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SlaiderTextPrimary),
                border = BorderStroke(1.dp, SlaiderBorder),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Text(
                    text = if (activeFilterCount > 0) {
                        "${loc(ru = "Фильтры", ro = "Filtre")} ($activeFilterCount)"
                    } else {
                        loc(ru = "Фильтры", ro = "Filtre")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp).rotate(chevronRotation),
                )
            }
            AnimatedVisibility(
                visible = filtersExpanded,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (subcategories.size > 1 || brands.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) {
                            if (subcategories.size > 1) {
                                MultiSelectDropdown(
                                    label = loc(ru = "Категория", ro = "Categorie"),
                                    options = subcategories,
                                    selected = selectedSubcategories,
                                    onToggle = viewModel::onSubcategoryToggled,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (brands.size > 1) {
                                MultiSelectDropdown(
                                    label = loc(ru = "Бренд", ro = "Brand"),
                                    options = brands,
                                    selected = selectedBrands,
                                    onToggle = viewModel::onBrandToggled,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    if (types.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) {
                            MultiSelectDropdown(
                                label = loc(ru = "Тип", ro = "Tip"),
                                options = types,
                                selected = selectedTypes,
                                onToggle = viewModel::onTypeToggled,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (capacities.size > 1) {
                        CapacityRangeSlider(
                            capacities = capacities,
                            selectedRange = capacityRange,
                            onRangeChange = viewModel::onCapacityRangeChanged,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }

                    if (hasPriceRange) {
                        PriceRangeSlider(
                            bounds = priceBounds,
                            selectedRange = priceRange,
                            onRangeChange = viewModel::onPriceRangeChanged,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }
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
                        text = "${loc(ru = "Сортировка", ro = "Sortare")}: ${sortOption.displayLabel()}",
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
                            text = { Text(option.displayLabel()) },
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
                text = loc(ru = "Пока нет товаров в этой категории", ro = "Momentan nu sunt produse în această categorie"),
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
        selected.isEmpty() -> loc(ru = "Все", ro = "Toate")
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

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CapacityRangeSlider(
    capacities: List<String>,
    selectedRange: ClosedFloatingPointRange<Float>?,
    onRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxIndex = (capacities.size - 1).toFloat()
    val range = selectedRange ?: 0f..maxIndex
    val startLabel = capacities.getOrNull(range.start.roundToInt()) ?: capacities.first()
    val endLabel = capacities.getOrNull(range.endInclusive.roundToInt()) ?: capacities.last()
    Column(modifier = modifier) {
        Text(
            text = "${loc(ru = "Объём", ro = "Capacitate")}: " +
                if (startLabel == endLabel) startLabel else "$startLabel – $endLabel",
            style = MaterialTheme.typography.bodySmall,
            color = SlaiderTextSecondary,
        )
        RangeSlider(
            value = range,
            onValueChange = onRangeChange,
            valueRange = 0f..maxIndex,
            steps = (capacities.size - 2).coerceAtLeast(0),
            track = { sliderState -> CapacitySliderTrack(sliderState) },
            startThumb = { CapacitySliderThumb() },
            endThumb = { CapacitySliderThumb() },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PriceRangeSlider(
    bounds: IntRange,
    selectedRange: ClosedFloatingPointRange<Float>?,
    onRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val minPrice = bounds.first.toFloat()
    val maxPrice = bounds.last.toFloat()
    val range = selectedRange ?: minPrice..maxPrice
    Column(modifier = modifier) {
        Text(
            text = "${loc(ru = "Цена", ro = "Preț")}: ${range.start.roundToInt()} – ${range.endInclusive.roundToInt()} Lei",
            style = MaterialTheme.typography.bodySmall,
            color = SlaiderTextSecondary,
        )
        RangeSlider(
            value = range,
            onValueChange = onRangeChange,
            valueRange = minPrice..maxPrice,
            track = { sliderState -> CapacitySliderTrack(sliderState) },
            startThumb = { CapacitySliderThumb() },
            endThumb = { CapacitySliderThumb() },
        )
    }
}

// Small filled circle instead of Material3's default tall capsule handle.
@Composable
private fun CapacitySliderThumb() {
    Box(
        modifier = Modifier
            .size(14.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
    )
}

// Material3's default RangeSlider track draws a tick dot per step — with 40+ distinct
// capacity values that reads as visual noise, not a scale. A plain two-tone pill (same
// look regardless of how many steps exist) reads cleaner while snapping still works via
// the `steps` passed to RangeSlider itself.
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CapacitySliderTrack(sliderState: RangeSliderState) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = SlaiderBorder
    Canvas(modifier = Modifier.fillMaxWidth().height(4.dp)) {
        val y = size.height / 2f
        val strokeWidth = size.height
        drawLine(
            color = inactiveColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        val valueRange = sliderState.valueRange
        val span = (valueRange.endInclusive - valueRange.start).takeIf { it != 0f } ?: 1f
        val startFraction = (sliderState.activeRangeStart - valueRange.start) / span
        val endFraction = (sliderState.activeRangeEnd - valueRange.start) / span
        drawLine(
            color = activeColor,
            start = Offset(size.width * startFraction, y),
            end = Offset(size.width * endFraction, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun pluralProducts(count: Int): String {
    if (LocalAppLanguage.current == AppLanguage.RO) {
        return if (count == 1) "produs" else "produse"
    }
    val mod10 = count % 10
    val mod100 = count % 100
    return when {
        mod10 == 1 && mod100 != 11 -> "товар"
        mod10 in 2..4 && mod100 !in 12..14 -> "товара"
        else -> "товаров"
    }
}
