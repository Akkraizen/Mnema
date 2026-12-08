package dev.akkraizen.mnema.ui.items

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.presentation.items.ItemSummary
import kotlin.test.Test
import kotlin.test.assertEquals

class ItemRowActionTest {
    private val id = ItemId.parse("00000000-0000-4000-8000-00000000000a")

    @Test
    fun `a login offers copying its username and password`() {
        val login = ItemSummary(id, ItemType.LOGIN, "Bank", "owner")
        assertEquals(
            listOf(
                ItemRowAction.OPEN,
                ItemRowAction.COPY_USERNAME,
                ItemRowAction.COPY_PASSWORD,
                ItemRowAction.FAVORITE_ADD,
                ItemRowAction.SELECT,
                ItemRowAction.DELETE,
            ),
            ItemRowAction.of(login, selected = false),
        )
    }

    @Test
    fun `a login without a username offers only the password`() {
        val login = ItemSummary(id, ItemType.LOGIN, "Bank", "")
        assertEquals(false, ItemRowAction.COPY_USERNAME in ItemRowAction.of(login, selected = false))
        assertEquals(true, ItemRowAction.COPY_PASSWORD in ItemRowAction.of(login, selected = false))
    }

    @Test
    fun `an item without credentials offers no copying`() {
        val note = ItemSummary(id, ItemType.NOTE, "Note", "text")
        val actions = ItemRowAction.of(note, selected = false)
        assertEquals(false, ItemRowAction.COPY_USERNAME in actions)
        assertEquals(false, ItemRowAction.COPY_PASSWORD in actions)
    }

    @Test
    fun `a favorite selected item offers removing from favorites and no selecting`() {
        val login = ItemSummary(id, ItemType.LOGIN, "Bank", "owner", favorite = true)
        val actions = ItemRowAction.of(login, selected = true)
        assertEquals(true, ItemRowAction.FAVORITE_REMOVE in actions)
        assertEquals(false, ItemRowAction.FAVORITE_ADD in actions)
        assertEquals(false, ItemRowAction.SELECT in actions)
    }
}
