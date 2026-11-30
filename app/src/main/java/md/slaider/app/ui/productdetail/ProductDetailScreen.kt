package md.slaider.app.ui.productdetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import md.slaider.app.data.model.Product
import md.slaider.app.data.model.ProductSpec
import md.slaider.app.ui.common.AvailabilityBadge
import md.slaider.app.ui.common.ProductImage
import md.slaider.app.ui.common.formatLeiOrAsk
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.theme.SlaiderBorder
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun ProductDetailScreen(
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: ProductDetailViewModel = hiltViewModel(),
) {
    val product by viewModel.product.collectAsState()
    val relatedProducts by viewModel.relatedProducts.collectAsState()
    val quantity by viewModel.quantity.collectAsState()
    val isWishlisted by viewModel.isWishlisted.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val addedToCartText = loc(ru = "Добавлено в корзину", ro = "Adăugat în coș")

    LaunchedEffect(Unit) {
        viewModel.addedToCartEvent.collect {
            scope.launch { snackbarHostState.showSnackbar(addedToCartText) }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.navigateToLoginEvent.collect { onNavigateToLogin() }
    }

    if (product == null) {
        Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
            Text(loc(ru = "Загрузка...", ro = "Se încarcă..."), color = SlaiderTextSecondary)
        }
        return
    }
    val current = product!!

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AddToCartBar(
                quantity = quantity,
                onIncrement = viewModel::incrementQuantity,
                onDecrement = viewModel::decrementQuantity,
                onAddToCart = viewModel::addToCart,
            )
        },
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
                ) {
                    val backText = loc(ru = "Назад", ro = "Înapoi")
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = backText)
                    }
                    Text(backText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = viewModel::onWishlistClick) {
                        Icon(
                            imageVector = if (isWishlisted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isWishlisted) {
                                loc(ru = "Убрать из отложенных", ro = "Elimină din favorite")
                            } else {
                                loc(ru = "В отложенные", ro = "Adaugă la favorite")
                            },
                            tint = if (isWishlisted) MaterialTheme.colorScheme.error else SlaiderTextSecondary,
                        )
                    }
                }
                ProductImage(
                    model = current.imageUrl,
                    contentDescription = current.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.4f),
                )
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        "${loc(ru = "Код товара", ro = "Cod produs")}: ${current.sku}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlaiderTextSecondary,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 12.dp),
                    ) {
                        Text(formatLeiOrAsk(current.priceLei), style = MaterialTheme.typography.headlineSmall)
                        AvailabilityBadge(current.availability, current.stockQuantity)
                    }

                    if (current.specs.isNotEmpty()) {
                        SectionTitle(loc(ru = "Характеристики", ro = "Caracteristici"))
                        current.specs.forEach { spec -> SpecRow(spec) }
                    }

                    if (!current.description.isNullOrBlank()) {
                        SectionTitle(loc(ru = "Описание", ro = "Descriere"))
                        Text(
                            text = current.description.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlaiderTextSecondary,
                            modifier = Modifier.padding(bottom = 16.dp),
                        )
                    }
                }
            }

            if (relatedProducts.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        SectionTitle(loc(ru = "Похожие товары", ro = "Produse similare"))
                    }
                }
                items(relatedProducts, key = { "related-${it.id}" }) { related ->
                    RelatedProductRow(
                        product = related,
                        onClick = { onProductClick(related.id) },
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun RelatedProductRow(product: Product, onClick: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProductImage(
                model = product.imageUrl,
                contentDescription = product.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(64.dp),
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = product.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                AvailabilityBadge(
                    product.availability,
                    product.stockQuantity,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(formatLeiOrAsk(product.priceLei), style = MaterialTheme.typography.titleMedium)
        }
        HorizontalDivider(color = SlaiderBorder)
    }
}

@Composable
private fun SpecRow(spec: ProductSpec) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(spec.label, style = MaterialTheme.typography.bodyMedium, color = SlaiderTextSecondary)
        Text(spec.value, style = MaterialTheme.typography.bodyMedium)
    }
    HorizontalDivider(color = SlaiderBorder)
}

@Composable
private fun AddToCartBar(
    quantity: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onAddToCart: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedIconButton(onClick = onDecrement, modifier = Modifier.size(40.dp)) {
                Text("−")
            }
            Text(quantity.toString(), style = MaterialTheme.typography.titleMedium)
            OutlinedIconButton(onClick = onIncrement, modifier = Modifier.size(40.dp)) {
                Text("+")
            }
        }
        Button(
            onClick = onAddToCart,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(loc(ru = "Добавить в корзину", ro = "Adaugă în coș"))
        }
    }
}
