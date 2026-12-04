package md.slaider.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class PriceFormatTest {

    @Test
    fun formatLei_leavesSmallNumberUngrouped() {
        assertEquals("35 Lei", formatLei(35))
    }

    @Test
    fun formatLei_groupsThousands() {
        assertEquals("1 234 Lei", formatLei(1234))
    }

    @Test
    fun formatLei_groupsMillions() {
        assertEquals("12 345 678 Lei", formatLei(12345678))
    }

    @Test
    fun formatLei_handlesZero() {
        assertEquals("0 Lei", formatLei(0))
    }
}
