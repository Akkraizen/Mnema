package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupAndMatchingTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @Test
    fun `a backup restores only with the master password`() = runTest(dispatcher) {
        val source = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        source.create(SecretChars.copyOf("master password".toCharArray()))
        source.addItems(listOf(ImportedItem(Login("Почта", password = Secret.fromText("p1"))), ImportedItem(Login("Банк"))))
        val backup = source.exportBackup()
        assertFalse(backup.decodeToString(throwOnInvalidSequence = false).contains("Почта"))

        val target = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        target.load()
        assertFailsWith<VaultException.WrongPassword> { target.restoreBackup(backup, SecretChars.copyOf("wrong".toCharArray())) }
        target.restoreBackup(backup, SecretChars.copyOf("master password".toCharArray()))
        assertEquals(listOf("Банк", "Почта"), (target.state.value as VaultState.Unlocked).items.map { it.payload.title })
        assertFailsWith<VaultException.Corrupted> { VaultBackup.decode(byteArrayOf(1, 2, 3)) }
        val tampered = backup.copyOf().also { it[it.size - 3] = (it[it.size - 3].toInt() xor 1).toByte() }
        val third = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        third.load()
        assertFailsWith<VaultException.Corrupted> { third.restoreBackup(tampered, SecretChars.copyOf("master password".toCharArray())) }
    }

    @Test
    fun `logins match sites and apps`() {
        fun item(n: Int, vararg urls: String) = Item(ItemId.parse("00112233-4455-6677-8899-00000000000$n"), Login("L$n", urls = urls.toList()), 0, 0)
        val items = listOf(item(1, "https://accounts.example.org/login"), item(2, "androidapp://org.example.app"), item(3, "example.net"))
        assertEquals(listOf("L1"), LoginMatcher.matching(items, "www.example.org", null).map { it.payload.title })
        assertEquals(listOf("L1"), LoginMatcher.matching(items, "accounts.example.org", null).map { it.payload.title })
        assertEquals(listOf("L2"), LoginMatcher.matching(items, null, "org.example.app").map { it.payload.title })
        assertEquals(listOf("L3"), LoginMatcher.matching(items, "login.example.net", null).map { it.payload.title })
        assertTrue(LoginMatcher.matching(items, "example.org.evil.test", null).isEmpty())
        assertTrue(LoginMatcher.matching(items, "notexample.org", null).isEmpty())
    }

    @Test
    fun `mailboxes match their provider sites and fill the address and password`() {
        val mailbox = EmailAddress("Mail", "owner@example.test", urls = listOf("https://mail.example.test"), password = Secret.fromText("generated"))
        val items = listOf(
            Item(ItemId.parse("00112233-4455-6677-8899-000000000001"), mailbox, 0, 0),
            Item(ItemId.parse("00112233-4455-6677-8899-000000000002"), EmailAddress("Other", "other@example.test"), 0, 0),
            Item(ItemId.parse("00112233-4455-6677-8899-000000000003"), PhoneNumber("Phone", "+10000000001"), 0, 0),
        )
        val matched = LoginMatcher.matching(items, "mail.example.test", null).single().payload
        assertEquals("owner@example.test", AutofillFields.username(matched))
        assertEquals("login@example.test", AutofillFields.username(Login("Shop", email = "login@example.test", phone = "+10000000006")))
        assertEquals("+10000000006", AutofillFields.username(Login("Shop", phone = "+10000000006")))
        assertEquals("name", AutofillFields.username(Login("Shop", username = "name", email = "login@example.test")))
        assertEquals("generated", AutofillFields.password(matched)!!.read { it.concatToString() })
        assertNull(AutofillFields.totp(matched))
        val changed = AutofillFields.withPassword(matched, Secret.fromText("next"), 5) as EmailAddress
        assertEquals("next", changed.password!!.read { it.concatToString() })
        assertNull(AutofillFields.withPassword(items[2].payload, Secret.fromText("next"), 5))
    }
}
