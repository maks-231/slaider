package md.slaider.app.ui.productlist

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOptionTest {

    @Test
    fun sortOption_labels_areFixedRussianStrings() {
        assertEquals("Сначала дешевле", SortOption.PRICE_ASC.label)
        assertEquals("Сначала дороже", SortOption.PRICE_DESC.label)
    }
}
