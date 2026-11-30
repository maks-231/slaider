package md.slaider.app.ui.cart

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.ui.common.ProductImage
import md.slaider.app.data.cart.CartLineItem
import md.slaider.app.ui.common.AvailabilityBadge
import md.slaider.app.ui.common.formatLei
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.theme.SlaiderBorder
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun CartScreen(
    onCheckout: () -> Unit,
    onBrowseCatalog: () -> Unit,
    viewModel: CartViewModel = hiltViewModel(),
) {
    val items by viewModel.lineItems.collectAsState()
    val total by viewModel.totalLei.collectAsState()
    val count by viewModel.itemCount.collectAsState()

    Scaffold(
        bottomBar = {
            if (items.isNotEmpty()) {
                CartSummaryBar(total = total, onCheckout = onCheckout)
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 20.dp)) {
            Text(
                text = loc(ru = "Корзина", ro = "Coș"),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = 24.dp, bottom = 16.dp),
            )

            if (items.isEmpty()) {
                EmptyCart(onBrowseCatalog)
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(items, key = { it.product.id }) { line ->
                        CartLineRow(
                            line = line,
                            onIncrement = { viewModel.increment(line.product.id, line.quantity) },
                            onDecrement = { viewModel.decrement(line.product.id, line.quantity) },
                            onRemove = { viewModel.remove(line.product.id) },
                        )
                        HorizontalDivider(color = SlaiderBorder)
                    }
                }
                PromoCodeField()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${loc(ru = "Товары", ro = "Produse")} ($count)", style = MaterialTheme.typography.bodyMedium)
                    Text(formatLei(total), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun EmptyCart(onBrowseCatalog: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.ShoppingCart,
            contentDescription = null,
            tint = SlaiderTextSecondary,
            modifier = Modifier.size(48.dp),
        )
        Text(
            loc(ru = "Корзина пуста", ro = "Coșul este gol"),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
        )
        OutlinedButton(onClick = onBrowseCatalog) {
            Text(loc(ru = "Перейти в каталог", ro = "Mergi la catalog"))
        }
    }
}

@Composable
private fun CartLineRow(
    line: CartLineItem,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ProductImage(
            model = line.product.imageUrl,
            contentDescription = line.product.title,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(64.dp),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = line.product.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                OutlinedIconButton(onClick = onDecrement, modifier = Modifier.size(32.dp)) {
                    Text("−")
                }
                Text(line.quantity.toString())
                OutlinedIconButton(onClick = onIncrement, modifier = Modifier.size(32.dp)) {
                    Text("+")
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = loc(ru = "Удалить", ro = "Șterge"), tint = SlaiderTextSecondary)
            }
            Spacer(Modifier.height(8.dp))
            Text(formatLei(line.subtotalLei), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PromoCodeField() {
    var promoCode by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val notSupportedText = loc(
        ru = "Промокоды пока не поддерживаются в этой версии приложения",
        ro = "Codurile promoționale nu sunt încă suportate în această versiune a aplicației",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        OutlinedTextField(
            value = promoCode,
            onValueChange = { promoCode = it; message = null },
            placeholder = { Text(loc(ru = "Промокод", ro = "Cod promoțional")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = loc(ru = "Применить", ro = "Aplică"),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .clickable {
                    message = notSupportedText
                },
        )
    }
    if (message != null) {
        Text(
            text = message.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = SlaiderTextSecondary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun CartSummaryBar(total: Int, onCheckout: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth().padding(20.dp),
    ) {
        Column {
            Text(loc(ru = "Итого", ro = "Total"), style = MaterialTheme.typography.bodySmall, color = SlaiderTextSecondary)
            Text(formatLei(total), style = MaterialTheme.typography.titleLarge)
        }
        Button(
            onClick = onCheckout,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(loc(ru = "Оформить заказ", ro = "Finalizează comanda"))
        }
    }
}
