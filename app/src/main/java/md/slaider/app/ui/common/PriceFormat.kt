package md.slaider.app.ui.common

import androidx.compose.runtime.Composable
import md.slaider.app.ui.strings.loc

fun formatLei(amount: Int): String {
    val grouped = amount.toString()
        .reversed()
        .chunked(3)
        .joinToString(" ")
        .reversed()
    return "$grouped Lei"
}

@Composable
fun formatLeiOrAsk(amount: Int?): String =
    if (amount == null) loc(ru = "Цена по запросу", ro = "Preț la cerere") else formatLei(amount)
