package md.slaider.app.ui.orderhistory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.data.model.Order
import md.slaider.app.data.model.OrderLineItem
import md.slaider.app.ui.common.OrderStatusBadge
import md.slaider.app.ui.common.formatLei
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.theme.SlaiderBorder
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun OrderDetailScreen(
    onBack: () -> Unit,
    viewModel: OrderDetailViewModel = hiltViewModel(),
) {
    val order by viewModel.order.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = loc(ru = "Назад", ro = "Înapoi"))
            }
            Text(loc(ru = "Заказ", ro = "Comandă"), style = MaterialTheme.typography.titleLarge)
        }

        val current = order ?: return@Column

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${loc(ru = "Заявка", ro = "Cererea")} №${current.id}", style = MaterialTheme.typography.titleMedium)
            OrderStatusBadge(current.status)
        }

        SectionTitle(loc(ru = "Товары", ro = "Produse"))
        LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
            items(current.items) { item ->
                ItemRow(item)
                HorizontalDivider(color = SlaiderBorder)
            }
        }

        // deliveryLabel/paymentLabel are the store-facing record (always RU, see
        // CheckoutOptions.kt) — not localized here, same reasoning as OrderConfirmedScreen.
        SectionTitle(loc(ru = "Доставка и оплата", ro = "Livrare și plată"))
        SummaryRow(loc(ru = "Способ получения", ro = "Mod de primire"), current.deliveryLabel)
        addressText(current)?.let { SummaryRow(loc(ru = "Адрес", ro = "Adresă"), it) }
        SummaryRow(loc(ru = "Способ оплаты", ro = "Mod de plată"), current.paymentLabel)
        SummaryRow(loc(ru = "Контакт", ro = "Contact"), "${current.contactName}, ${current.contactPhone}")
        SummaryRow(loc(ru = "Итого", ro = "Total"), formatLei(current.totalLei))

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun addressText(order: Order): String? = when {
    order.deliveryAddress != null && order.clarifyAddressWithOperator ->
        "${order.deliveryAddress} (${loc(ru = "уточнит оператор", ro = "va fi precizat de operator")})"
    order.deliveryAddress != null -> order.deliveryAddress
    order.clarifyAddressWithOperator -> loc(ru = "Уточнит оператор по телефону", ro = "Va fi precizat de operator prin telefon")
    else -> null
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
private fun ItemRow(item: OrderLineItem) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(item.title, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${item.quantity} × ${formatLei(item.priceLei)}",
                style = MaterialTheme.typography.bodySmall,
                color = SlaiderTextSecondary,
            )
        }
        Text(formatLei(item.priceLei * item.quantity), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlaiderTextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
