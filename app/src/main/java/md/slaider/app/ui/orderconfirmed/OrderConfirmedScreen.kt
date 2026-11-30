package md.slaider.app.ui.orderconfirmed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import md.slaider.app.data.model.Order
import md.slaider.app.ui.common.formatLei
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.theme.SlaiderSuccessBg
import md.slaider.app.ui.theme.SlaiderSuccessIcon
import md.slaider.app.ui.theme.SlaiderSurfaceMuted
import md.slaider.app.ui.theme.SlaiderTextSecondary

@Composable
fun OrderConfirmedScreen(
    onReturnToCatalog: () -> Unit,
    onNavigateToOrderHistory: () -> Unit,
    viewModel: OrderConfirmedViewModel = hiltViewModel(),
) {
    val order by viewModel.order.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(SlaiderSuccessBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = SlaiderSuccessIcon,
                modifier = Modifier.size(36.dp),
            )
        }

        Text(
            text = loc(ru = "Заявка принята!", ro = "Cerere acceptată!"),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 24.dp),
        )

        if (order != null) {
            Text(
                text = "${loc(ru = "Заявка", ro = "Cererea")} №${order!!.id}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Text(
            text = loc(
                ru = "Наш менеджер свяжется с вами в ближайшее время, чтобы подтвердить детали заказа и оплату.",
                ro = "Managerul nostru vă va contacta în curând pentru a confirma detaliile comenzii și plata.",
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = SlaiderTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )

        order?.let { current ->
            OrderSummaryCard(current, modifier = Modifier.padding(top = 24.dp))
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onReturnToCatalog,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(loc(ru = "Вернуться в каталог", ro = "Înapoi la catalog"))
        }
        OutlinedButton(
            onClick = onNavigateToOrderHistory,
            modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp).height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(loc(ru = "Мои заказы", ro = "Comenzile mele"))
        }
    }
}

@Composable
private fun OrderSummaryCard(order: Order, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SlaiderSurfaceMuted)
            .padding(16.dp),
    ) {
        // deliveryLabel/paymentLabel are what was actually recorded on the order and
        // shown to the store (always RU, see CheckoutOptions.kt) — intentionally not
        // localized here, this is the same record the store's admin panel shows.
        SummaryRow(loc(ru = "Товары", ro = "Produse"), "${order.items.sumOf { it.quantity }} ${loc(ru = "шт.", ro = "buc.")}")
        SummaryRow(loc(ru = "Доставка", ro = "Livrare"), order.deliveryLabel)
        SummaryRow(loc(ru = "Оплата", ro = "Plată"), order.paymentLabel)
        SummaryRow(loc(ru = "Итого", ro = "Total"), formatLei(order.totalLei))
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
