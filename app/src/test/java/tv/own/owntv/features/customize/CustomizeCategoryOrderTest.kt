package tv.own.owntv.features.customize

import org.junit.Assert.assertEquals
import org.junit.Test
import tv.own.owntv.core.customize.MoveKind
import tv.own.owntv.core.customize.SectionCustomizations
import tv.own.owntv.core.customize.mergeCategoryPositions
import tv.own.owntv.core.customize.moveBlock
import tv.own.owntv.core.database.entity.CategoryEntity
import tv.own.owntv.core.model.MediaType

class CustomizeCategoryOrderTest {

    private fun cat(id: Long, name: String) = CategoryEntity(id = id, sourceId = 1, mediaType = MediaType.LIVE, name = name)
    private fun key(name: String) = "1:$name"

    private fun listing(cats: List<CategoryEntity>, cust: SectionCustomizations, alphabetical: Boolean = false) =
        categoryListing(cats, emptyList(), cust, alphabetical) { null }

    /** What Customize's ▲ saves, applied to [cust]. */
    private fun moveUp(cats: List<CategoryEntity>, cust: SectionCustomizations, name: String, alphabetical: Boolean = false): SectionCustomizations {
        val rail = listing(cats, cust, alphabetical).railKeys
        val index = rail.indexOf(key(name))
        val reordered = moveBlock(rail, index, index, MoveKind.UP)!!
        return cust.copy(categoryPositions = mergeCategoryPositions(cust.categoryPositions, reordered, setOf(key(name))))
    }

    @Test
    fun `a hidden category does not count in a move`() {
        val cats = listOf(cat(1, "H"), cat(2, "A"), cat(3, "B"), cat(4, "C"))
        val cust = SectionCustomizations(hiddenCategories = setOf(key("H")))
        assertEquals(listOf("A", "B", "C").map(::key), listing(cats, cust).railKeys)

        val moved = moveUp(cats, cust, "C")
        assertEquals(listOf("A", "C", "B").map(::key), listing(cats, moved).railKeys)
        assertEquals(listOf("H", "A", "C", "B").map(::key), listing(cats, moved).rows.map { it.key })
    }

    @Test
    fun `the list and a move follow the A-Z sort`() {
        val cats = listOf(cat(1, "Zeta"), cat(2, "alpha"), cat(3, "Mid"))
        val cust = SectionCustomizations()
        assertEquals(listOf("alpha", "Mid", "Zeta").map(::key), listing(cats, cust, alphabetical = true).rows.map { it.key })

        val moved = moveUp(cats, cust, "Zeta", alphabetical = true)
        assertEquals(listOf("alpha", "Zeta", "Mid").map(::key), listing(cats, moved, alphabetical = true).railKeys)
    }

    @Test
    fun `a hidden category stays after the category it follows`() {
        val cats = listOf(cat(1, "A"), cat(2, "H"), cat(3, "B"), cat(4, "C"))
        val cust = SectionCustomizations(hiddenCategories = setOf(key("H")), categoryPositions = mapOf(key("C") to 0))
        val result = listing(cats, cust)
        assertEquals(listOf("C", "A", "B").map(::key), result.railKeys)
        assertEquals(listOf("C", "A", "H", "B").map(::key), result.rows.map { it.key })
    }

    @Test
    fun `a hidden category with none before it leads`() {
        val cats = listOf(cat(1, "H"), cat(2, "A"))
        val cust = SectionCustomizations(hiddenCategories = setOf(key("H")))
        assertEquals(listOf("H", "A").map(::key), listing(cats, cust).rows.map { it.key })
    }
}
