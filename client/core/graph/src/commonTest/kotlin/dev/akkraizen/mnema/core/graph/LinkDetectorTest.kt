package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.Secret
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LinkDetectorTest {
    private var counter = 0

    private fun item(payload: ItemPayload) = Item(ItemId.parse("00000000-0000-4000-8000-${(++counter).toString().padStart(12, '0')}"), payload, 0, 0)

    private val mail = item(Login("Почта", username = "Owner@Example.test", urls = listOf("https://mail.example.test"), notes = Secret.fromText("Резерв: backup@example.test, телефон 8 (000) 000-00-02")))
    private val backup = item(EmailAddress("Резервная почта", address = "backup@example.test"))
    private val phone = item(PhoneNumber("Основной номер", number = "+7 000 000-00-02"))
    private val rented = item(PhoneNumber("Аренда", number = "+7 000 000-00-01"))
    private val cloud = item(Login("Облако", username = "owner@example.test", urls = listOf("https://cloud.example.test")))
    private val telegram = item(Login("Telegram", username = "+7 (000) 000-00-01"))
    private val codes = item(RecoveryCodes("Коды восстановления почты"))
    private val forum = item(Login("Форум", username = "nick", urls = listOf("https://forum.example.test")))
    private val googleCodes = item(RecoveryCodes("Google backup codes"))
    private val google = item(Login("Аккаунт", username = "me", urls = listOf("https://accounts.google.com")))
    private val items = listOf(mail, backup, phone, rented, cloud, telegram, codes, forum, googleCodes, google)

    @Test
    fun `a login email and phone reveal links`() {
        val shop = item(Login("Магазин", username = "buyer", email = "backup@example.test", phone = "8 000 000-00-01"))
        val found = LinkDetector.suggest(listOf(backup, rented, shop), AccountGraph.EMPTY).toSet()
        assertEquals(setOf(GraphEdge(shop.id, backup.id, EdgeType.USES_EMAIL), GraphEdge(shop.id, rented.id, EdgeType.USES_NUMBER)), found)
    }

    @Test
    fun `usernames, notes and recovery code titles reveal links`() {
        val found = LinkDetector.suggest(items, AccountGraph.EMPTY).toSet()
        val expected = setOf(
            GraphEdge(cloud.id, mail.id, EdgeType.USES_EMAIL),
            GraphEdge(telegram.id, rented.id, EdgeType.USES_NUMBER),
            GraphEdge(mail.id, backup.id, EdgeType.RECOVERS_WITH),
            GraphEdge(mail.id, phone.id, EdgeType.RECOVERS_WITH),
            GraphEdge(mail.id, codes.id, EdgeType.RECOVERS_WITH),
            GraphEdge(google.id, googleCodes.id, EdgeType.RECOVERS_WITH),
        )
        assertEquals(expected, found)
    }

    @Test
    fun `pairs that are already linked are not suggested again`() {
        val graph = AccountGraph(listOf(GraphEdge(cloud.id, mail.id, EdgeType.SIGNS_IN_WITH), GraphEdge(mail.id, codes.id, EdgeType.RECOVERS_WITH)))
        val found = LinkDetector.suggest(items, graph)
        assertTrue(found.none { it.from == cloud.id && it.to == mail.id })
        assertTrue(found.none { it.from == mail.id && it.to == codes.id })
        assertTrue(found.any { it.from == telegram.id })
    }

    @Test
    fun `a login is not taken for a mailbox only because it shares the domain`() {
        val found = LinkDetector.suggest(listOf(cloud, item(Login("Ещё", username = "owner@example.test", urls = listOf("https://shop.example.test")))), AccountGraph.EMPTY)
        assertTrue(found.isEmpty())
    }

    @Test
    fun `hidden suggestions are not offered again`() {
        val graph = AccountGraph.EMPTY.dismiss(GraphEdge(telegram.id, rented.id, EdgeType.USES_NUMBER))
        assertTrue(LinkDetector.suggest(items, graph).none { it.from == telegram.id && it.to == rented.id })
    }
}
