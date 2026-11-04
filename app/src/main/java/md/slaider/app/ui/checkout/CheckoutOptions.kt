package md.slaider.app.ui.checkout

enum class DeliveryOption(val title: String, val description: String) {
    PICKUP(
        "Самовывоз — Бельцы, ул. Alexandru cel Bun 42",
        "Пн–Пт 9:00–18:00, Сб 9:00–15:00",
    ),
    DELIVERY_BALTI(
        "Доставка по Бельцам",
        "Бесплатно от 1000 Lei, иначе до 50 Lei",
    ),
    DELIVERY_CHISINAU(
        "Доставка по Кишинёву",
        "Вт, Чт. Бесплатно от 2000 Lei",
    ),
    COURIER_SLAIDER(
        "Курьер SlaideR (север Молдовы)",
        "Бесплатно от 2000 Lei, иначе до 50 Lei",
    ),
    NOVA_POSHTA(
        "Nova Poshta",
        "По всей Молдове, 48ч, от 150 Lei",
    ),
}

enum class PaymentOption(val title: String, val description: String?) {
    CASH("Наличными при получении", null),
    BANK_TRANSFER("Банковский перевод", "Реквизиты придут после подтверждения заявки"),
}
