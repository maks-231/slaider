package md.slaider.app.ui.orderhistory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.data.model.Order
import md.slaider.app.ui.common.OrderStatusBadge
import md.slaider.app.ui.common.formatLei
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.theme.SlaiderBorder
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun OrderHistoryScreen(
    onBack: () -> Unit,
    onOrderClick: (Int) -> Unit,
    viewModel: OrderHistoryViewModel = hiltViewModel(),
) {
    val orders by viewModel.orders.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = loc(ru = "Назад", ro = "Înapoi"))
            }
            Text(loc(ru = "История заказов", ro = "Istoricul comenzilor"), style = MaterialTheme.typography.titleLarge)
        }

        if (orders.isEmpty()) {
            EmptyOrderHistory()
        } else {
            LazyColumn {
                items(orders, key = { it.id }) { order ->
                    OrderRow(order = order, onClick = { onOrderClick(order.id) })
                    HorizontalDivider(color = SlaiderBorder)
                }
            }
        }
    }
}

@Composable
private fun EmptyOrderHistory() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.ReceiptLong,
            contentDescription = null,
            tint = SlaiderTextSecondary,
            modifier = Modifier.size(48.dp),
        )
        Text(
            loc(ru = "У вас пока нет заказов", ro = "Nu aveți încă nicio comandă"),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun OrderRow(order: Order, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${loc(ru = "Заказ", ro = "Comanda")} №${order.id}", style = MaterialTheme.typography.titleMedium)
            OrderStatusBadge(order.status)
        }
        Text(
            text = formatOrderDate(order.createdAt),
            style = MaterialTheme.typography.bodySmall,
            color = SlaiderTextSecondary,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = order.items.joinToString(", ") { it.title },
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(formatLei(order.totalLei), style = MaterialTheme.typography.titleMedium)
            Text(
                "${loc(ru = "Подробнее", ro = "Detalii")} →",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun formatOrderDate(iso: String): String {
    val datePart = iso.substringBefore("T")
    val (year, month, day) = datePart.split("-").let { Triple(it[0], it.getOrElse(1) { "" }, it.getOrElse(2) { "" }) }
    return if (month.isNotEmpty() && day.isNotEmpty()) "$day.$month.$year" else datePart
}
