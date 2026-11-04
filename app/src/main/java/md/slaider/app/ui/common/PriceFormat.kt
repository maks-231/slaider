package md.slaider.app.ui.common

fun formatLei(amount: Int): String {
    val grouped = amount.toString()
        .reversed()
        .chunked(3)
        .joinToString(" ")
        .reversed()
    return "$grouped Lei"
}

fun formatLeiOrAsk(amount: Int?): String =
    if (amount == null) "Цена по запросу" else formatLei(amount)
