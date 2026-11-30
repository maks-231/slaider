package md.slaider.app.ui.wishlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.data.model.Product
import md.slaider.app.ui.common.AvailabilityBadge
import md.slaider.app.ui.common.ProductImage
import md.slaider.app.ui.common.formatLeiOrAsk
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.theme.SlaiderBorder
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun WishlistScreen(
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    viewModel: WishlistViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = loc(ru = "Назад", ro = "Înapoi"))
            }
            Text(loc(ru = "Отложенные товары", ro = "Produse favorite"), style = MaterialTheme.typography.titleLarge)
        }

        if (items.isEmpty()) {
            EmptyWishlist()
        } else {
            LazyColumn {
                items(items, key = { it.id }) { product ->
                    WishlistRow(
                        product = product,
                        onClick = { onProductClick(product.id) },
                        onAddToCart = { viewModel.addToCart(product.id) },
                        onRemove = { viewModel.remove(product.id) },
                    )
                    HorizontalDivider(color = SlaiderBorder)
                }
            }
        }
    }
}

@Composable
private fun EmptyWishlist() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            tint = SlaiderTextSecondary,
            modifier = Modifier.size(48.dp),
        )
        Text(
            loc(ru = "Список отложенных товаров пуст", ro = "Lista de produse favorite este goală"),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun WishlistRow(
    product: Product,
    onClick: () -> Unit,
    onAddToCart: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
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
                modifier = Modifier.clickable(onClick = onClick),
            )
            AvailabilityBadge(
                product.availability,
                product.stockQuantity,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                formatLeiOrAsk(product.priceLei),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
            Button(
                onClick = onAddToCart,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text(loc(ru = "В корзину", ro = "În coș"))
            }
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Outlined.Close, contentDescription = loc(ru = "Убрать из отложенных", ro = "Elimină din favorite"), tint = SlaiderTextSecondary)
        }
    }
}
