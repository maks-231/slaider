package md.slaider.app.ui.common

import md.slaider.app.data.model.CategoryIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CategoryIconMapperTest {

    @Test
    fun toImageVector_isDefinedForEveryCategoryIcon() {
        CategoryIcon.entries.forEach { icon ->
            assertNotNull("toImageVector() returned null for $icon", icon.toImageVector())
        }
    }

    @Test
    fun toIllustrationRes_isDefinedForEveryCategoryIcon() {
        CategoryIcon.entries.forEach { icon ->
            val resId = icon.toIllustrationRes()
            assert(resId != 0) { "toIllustrationRes() returned 0 for $icon" }
        }
    }

    @Test
    fun toIllustrationRes_mapsEachCategoryIconToADistinctDrawable() {
        val resIds = CategoryIcon.entries.map { it.toIllustrationRes() }
        assertEquals(resIds.size, resIds.toSet().size)
    }
}
