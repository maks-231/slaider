package md.slaider.app.ui.checkout

import androidx.compose.runtime.Composable
import md.slaider.app.ui.strings.loc

// `title`/`description` below are RU and intentionally stay that way — they're sent to
// the backend as-is (CheckoutViewModel.confirmOrder() -> Order.delivery_label/payment_label)
// and shown in the store's RU-only admin panel and emails. The `displayXxx()` extensions
// below are the customer-facing, language-aware versions used only in CheckoutScreen's UI.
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

@Composable
fun DeliveryOption.displayTitle(): String = when (this) {
    DeliveryOption.PICKUP -> loc(ru = title, ro = "Ridicare personală — Bălți, str. Alexandru cel Bun 42")
    DeliveryOption.DELIVERY_BALTI -> loc(ru = title, ro = "Livrare în Bălți")
    DeliveryOption.DELIVERY_CHISINAU -> loc(ru = title, ro = "Livrare în Chișinău")
    DeliveryOption.COURIER_SLAIDER -> loc(ru = title, ro = "Curier SlaideR (nordul Moldovei)")
    DeliveryOption.NOVA_POSHTA -> loc(ru = title, ro = "Nova Poshta")
}

@Composable
fun DeliveryOption.displayDescription(): String = when (this) {
    DeliveryOption.PICKUP -> loc(ru = description, ro = "Lun–Vin 9:00–18:00, Sâm 9:00–15:00")
    DeliveryOption.DELIVERY_BALTI -> loc(ru = description, ro = "Gratuit de la 1000 Lei, altfel până la 50 Lei")
    DeliveryOption.DELIVERY_CHISINAU -> loc(ru = description, ro = "Mar, Joi. Gratuit de la 2000 Lei")
    DeliveryOption.COURIER_SLAIDER -> loc(ru = description, ro = "Gratuit de la 2000 Lei, altfel până la 50 Lei")
    DeliveryOption.NOVA_POSHTA -> loc(ru = description, ro = "În toată Moldova, 48h, de la 150 Lei")
}

enum class PaymentOption(val title: String, val description: String?) {
    CASH("Наличными при получении", null),
    CARD("Картой при получении", null),
}

@Composable
fun PaymentOption.displayTitle(): String = when (this) {
    PaymentOption.CASH -> loc(ru = title, ro = "Numerar la primire")
    PaymentOption.CARD -> loc(ru = title, ro = "Card la primire")
}
