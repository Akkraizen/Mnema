package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ItemTabTest {
    private fun summary(n: Int, type: ItemType) = ItemSummary(ItemId.parse("00000000-0000-4000-8000-${n.toString().padStart(12, '0')}"), type, "Item $n", "")

    private val items = listOf(summary(1, ItemType.PHONE), summary(2, ItemType.LOGIN), summary(3, ItemType.LOGIN), summary(4, ItemType.RECOVERY_CODES))

    @Test
    fun `security filters only count and show items of the current section`() {
        val logins = ItemTab.of(items).first()
        val phones = ItemTab.of(items).single { it.type == ItemType.PHONE }
        val weak = ItemFilter(ItemFilterKind.WEAK, setOf(items[0].id, items[1].id))
        val reused = ItemFilter(ItemFilterKind.REUSED, setOf(items[0].id))
        assertEquals(listOf(ItemFilter(ItemFilterKind.WEAK, setOf(items[1].id))), ItemFilter.scoped(listOf(weak, reused), logins))
        assertEquals(listOf(weak.copy(ids = setOf(items[0].id)), reused), ItemFilter.scoped(listOf(weak, reused), phones))
        val narrowed = logins.narrowedTo(weak.within(logins))
        assertEquals(listOf("Item 2"), narrowed.items.map { it.title })
        assertEquals(ItemType.LOGIN, narrowed.type)
        assertEquals(ItemTabKind.FILTER, narrowed.kind)
    }

    @Test
    fun `every type gets a section in the type order and logins come first`() {
        val sections = ItemTab.of(items)
        assertEquals(ItemType.entries, sections.map { it.type })
        assertEquals(ItemType.LOGIN, sections.first().type)
        assertEquals(listOf("Item 2", "Item 3"), sections.first().items.map { it.title })
        assertEquals(ItemType.entries.map { it.name }, sections.map { it.key })
        assertTrue(sections.single { it.type == ItemType.CARD }.items.isEmpty())
    }

    @Test
    fun `favorites follow the type sections and tags make no sections`() {
        val marked = listOf(
            summary(5, ItemType.CARD).copy(favorite = true, tags = listOf("Work")),
            summary(6, ItemType.LOGIN).copy(tags = listOf("work", "Banks")),
            summary(7, ItemType.NOTE),
        )
        val sections = ItemTab.of(marked)
        assertEquals(ItemType.entries.size + 1, sections.size)
        val collections = sections.drop(ItemType.entries.size)
        assertEquals(listOf(ItemTab.FAVORITES_KEY), collections.map { it.key })
        assertEquals(listOf("Item 5"), collections[0].items.map { it.title })
        assertTrue(ItemTab.collectionsOf(items).isEmpty())
        assertEquals("LOGIN", ItemTab.normalizeKey("TAG:Work"))
        assertEquals("FAVORITES", ItemTab.normalizeKey("FAVORITES"))
        assertEquals("LOGIN", ItemTab.normalizeKey("TAG:"))
    }

    @Test
    fun `an unknown key falls back to logins`() {
        assertEquals(ItemType.LOGIN, ItemTab.typeOf("ALL"))
        assertEquals(ItemType.CARD, ItemTab.typeOf("CARD"))
        assertEquals("LOGIN", ItemTab.DEFAULT_KEY)
    }
}
