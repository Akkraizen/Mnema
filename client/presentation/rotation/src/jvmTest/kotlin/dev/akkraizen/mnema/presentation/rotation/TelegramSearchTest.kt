package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.model.ItemId
import kotlin.test.Test
import kotlin.test.assertEquals

class TelegramSearchTest {
    private val main = ItemId.parse("00000000-0000-4000-8000-000000000001")
    private val work = ItemId.parse("00000000-0000-4000-8000-000000000002")
    private val spare = ItemId.parse("00000000-0000-4000-8000-000000000003")

    @Test
    fun `accounts are found by title or number`() {
        val state = TelegramUiState(
            accounts = listOf(
                TelegramAccountView(main, "Telegram main", phone = "+79001112233"),
                TelegramAccountView(work, "Telegram work", phone = "+79004445566", number = "Rented number"),
            ),
        )
        assertEquals(listOf(work), state.copy(query = "rented").shownAccounts.map { it.accountId })
        assertEquals(listOf(main), state.copy(query = "1112").shownAccounts.map { it.accountId })
        assertEquals(2, state.copy(query = " ").shownAccounts.size)
    }

    @Test
    fun `new choices exclude tracked accounts and follow their own query`() {
        val state = TelegramUiState(
            accounts = listOf(TelegramAccountView(main, "Telegram main")),
            choices = listOf(AccountChoice(main, "Telegram main", ""), AccountChoice(work, "Work", "boss"), AccountChoice(spare, "Spare", "")),
            query = "main",
            choiceQuery = "BOSS",
        )
        assertEquals(listOf(work, spare), state.newChoices.map { it.id })
        assertEquals(listOf(work), state.shownChoices.map { it.id })
    }
}
