package md.slaider.app.ui.checkout

import org.junit.Assert.assertEquals
import org.junit.Test

class CheckoutOptionsTest {

    // DeliveryOption/PaymentOption.title/.description are sent verbatim to the
    // backend as Order.delivery_label/payment_label and shown in the RU-only
    // admin panel + emails — they must stay these exact Russian strings
    // regardless of the app's current UI language. The language-aware text
    // customers actually see lives in the separate displayTitle()/
    // displayDescription() @Composable extensions, not here. Regression test
    // for exactly the bug class CLAUDE.md documents being carefully avoided.

    @Test
    fun deliveryOption_titles_areFixedRussianStrings() {
        assertEquals("Самовывоз — Бельцы, ул. Alexandru cel Bun 42", DeliveryOption.PICKUP.title)
        assertEquals("Доставка по Бельцам", DeliveryOption.DELIVERY_BALTI.title)
        assertEquals("Доставка по Кишинёву", DeliveryOption.DELIVERY_CHISINAU.title)
        assertEquals("Курьер SlaideR (север Молдовы)", DeliveryOption.COURIER_SLAIDER.title)
        assertEquals("Nova Poshta", DeliveryOption.NOVA_POSHTA.title)
    }

    @Test
    fun paymentOption_titles_areFixedRussianStrings() {
        assertEquals("Наличными при получении", PaymentOption.CASH.title)
        assertEquals("Картой при получении", PaymentOption.CARD.title)
    }

    @Test
    fun deliveryOption_entries_allHaveNonBlankTitleAndDescription() {
        DeliveryOption.entries.forEach {
            assert(it.title.isNotBlank()) { "${it.name} has a blank title" }
            assert(it.description.isNotBlank()) { "${it.name} has a blank description" }
        }
    }
}
