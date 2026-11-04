package md.slaider.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import md.slaider.app.data.model.Availability
import md.slaider.app.ui.theme.SlaiderInStockBg
import md.slaider.app.ui.theme.SlaiderInStockText
import md.slaider.app.ui.theme.SlaiderOnOrderBg
import md.slaider.app.ui.theme.SlaiderOnOrderText

fun availabilityLabel(availability: Availability, stockQuantity: Int?): String = when (availability) {
    Availability.IN_STOCK -> if (stockQuantity != null) "В наличии · $stockQuantity шт." else "В наличии"
    Availability.ON_ORDER -> "Под заказ"
}

@Composable
fun AvailabilityBadge(
    availability: Availability,
    stockQuantity: Int? = null,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = when (availability) {
        Availability.IN_STOCK -> SlaiderInStockBg to SlaiderInStockText
        Availability.ON_ORDER -> SlaiderOnOrderBg to SlaiderOnOrderText
    }
    Text(
        text = availabilityLabel(availability, stockQuantity),
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
