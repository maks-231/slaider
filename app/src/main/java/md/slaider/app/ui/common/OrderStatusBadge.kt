package md.slaider.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import md.slaider.app.data.model.OrderStatus
import md.slaider.app.ui.strings.loc
import md.slaider.app.ui.theme.SlaiderCancelledBg
import md.slaider.app.ui.theme.SlaiderCancelledText
import md.slaider.app.ui.theme.SlaiderInStockBg
import md.slaider.app.ui.theme.SlaiderInStockText
import md.slaider.app.ui.theme.SlaiderPendingBg
import md.slaider.app.ui.theme.SlaiderPendingText

@Composable
fun orderStatusLabel(status: OrderStatus): String = when (status) {
    OrderStatus.PENDING -> loc(ru = "В обработке", ro = "În procesare")
    OrderStatus.DELIVERED -> loc(ru = "Доставлен", ro = "Livrat")
    OrderStatus.CANCELLED -> loc(ru = "Отменён", ro = "Anulat")
}

@Composable
fun OrderStatusBadge(status: OrderStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        OrderStatus.PENDING -> SlaiderPendingBg to SlaiderPendingText
        OrderStatus.DELIVERED -> SlaiderInStockBg to SlaiderInStockText
        OrderStatus.CANCELLED -> SlaiderCancelledBg to SlaiderCancelledText
    }
    Text(
        text = orderStatusLabel(status),
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
