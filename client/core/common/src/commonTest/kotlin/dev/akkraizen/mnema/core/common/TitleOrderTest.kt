package dev.akkraizen.mnema.core.common

import kotlin.test.Test
import kotlin.test.assertEquals

class TitleOrderTest {
    @Test
    fun `cyrillic titles come first, then latin, then the rest`() {
        val titles = listOf("Wi-Fi дома", "банк", "Telegram", "2FA", "Ёлка", "Аптека", "ебэй", "amazon")
        assertEquals(listOf("Аптека", "банк", "ебэй", "Ёлка", "amazon", "Telegram", "Wi-Fi дома", "2FA"), titles.sortedWith(TitleOrder))
    }
}
