package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.ThemeMode
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BrowserServiceTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private fun password(text: String) = SecretChars.copyOf(text.toCharArray())

    @Test
    fun `pairing needs approval and only the token holder gets logins of the page domain`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(password("master password"))
        val mail = session.addItem(Login("Почта", username = "owner", password = Secret.fromText("p1"), urls = listOf("https://mail.example.test"), totp = Totp(Secret.fromText("JBSWY3DPEHPK3PXP"))))
        val bank = session.addItem(Login("Банк", username = "me", password = Secret.fromText("p2"), urls = listOf("https://bank.example.test")))
        val settings = InMemorySettingsStore()
        val service = BrowserService(session, SettingsBrowserClientStore(settings), crypto, TotpGenerator(crypto), time)

        val pending = assertIs<BrowserResponse.PairPending>(service.handle(BrowserRequest.Pair("Firefox")))
        assertEquals(6, pending.code.length)
        assertEquals("Firefox", service.pendingPairing.value?.name)
        assertEquals(BrowserResponse.Failure(BrowserError.BUSY), service.handle(BrowserRequest.Pair("Other")))
        assertIs<BrowserResponse.PairPending>(service.handle(BrowserRequest.PairStatus(pending.requestId)))
        service.approve(pending.requestId)
        val approved = assertIs<BrowserResponse.PairApproved>(service.handle(BrowserRequest.PairStatus(pending.requestId)))
        assertEquals(BrowserResponse.PairDenied, service.handle(BrowserRequest.PairStatus(pending.requestId)))
        assertTrue(settings.read("browser.clients")!!.contains(approved.clientId))
        assertTrue(!settings.read("browser.clients")!!.contains(approved.token))
        val token = approved.token

        assertEquals(BrowserResponse.Status(paired = true, locked = false), service.handle(BrowserRequest.Status(token)))
        assertEquals(BrowserResponse.Failure(BrowserError.NOT_PAIRED), service.handle(BrowserRequest.Logins("forged", "https://mail.example.test")))
        val logins = assertIs<BrowserResponse.Logins>(service.handle(BrowserRequest.Logins(token, "https://mail.example.test/inbox")))
        assertEquals(listOf(LoginSummary(mail.id.value, "Почта", "owner", true)), logins.logins)
        assertEquals(BrowserResponse.Failure(BrowserError.NOT_FOUND), service.handle(BrowserRequest.Credentials(token, "https://mail.example.test", bank.id.value)))
        val credentials = assertIs<BrowserResponse.Credentials>(service.handle(BrowserRequest.Credentials(token, "https://mail.example.test", mail.id.value)))
        assertEquals("p1", credentials.password!!.read { it.concatToString() })
        val used = (session.state.value as VaultState.Unlocked).items.associate { it.id to (it.payload as Login).lastUsedAtMillis }
        assertEquals(time.nowMillis, used[mail.id])
        assertNull(used[bank.id])
        val code = assertIs<BrowserResponse.Totp>(service.handle(BrowserRequest.TotpCode(token, "https://mail.example.test", mail.id.value)))
        assertEquals(6, code.code.length)
        assertEquals(BrowserResponse.Failure(BrowserError.INVALID), service.handle(BrowserRequest.Logins(token, "file:///etc/passwd")))

        session.lock()
        assertEquals(BrowserResponse.Failure(BrowserError.LOCKED), service.handle(BrowserRequest.Logins(token, "https://mail.example.test")))
        session.unlock(password("master password"))

        val restarted = BrowserService(session, SettingsBrowserClientStore(settings), crypto, TotpGenerator(crypto), time)
        assertIs<BrowserResponse.Logins>(restarted.handle(BrowserRequest.Logins(token, "https://mail.example.test")))
        restarted.revoke(approved.clientId)
        assertEquals(BrowserResponse.Failure(BrowserError.NOT_PAIRED), restarted.handle(BrowserRequest.Logins(token, "https://mail.example.test")))
    }

    @Test
    fun `saving creates a login, updates a changed password and ignores an unchanged one`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(password("master password"))
        val service = BrowserService(session, SettingsBrowserClientStore(InMemorySettingsStore()), crypto, TotpGenerator(crypto), time)
        val pending = service.handle(BrowserRequest.Pair("Firefox")) as BrowserResponse.PairPending
        service.approve(pending.requestId)
        val token = (service.handle(BrowserRequest.PairStatus(pending.requestId)) as BrowserResponse.PairApproved).token

        assertEquals(BrowserResponse.Saved(created = true, updated = false), service.handle(BrowserRequest.Save(token, "https://www.forum.example.test/login", "nick", password("one"))))
        assertEquals(BrowserResponse.Saved(created = false, updated = false), service.handle(BrowserRequest.Save(token, "https://forum.example.test/", "nick", password("one"))))
        assertEquals(BrowserResponse.Saved(created = false, updated = true), service.handle(BrowserRequest.Save(token, "https://forum.example.test/", "nick", password("two"))))
        val login = (session.state.value as VaultState.Unlocked).items.single().payload as Login
        assertEquals("forum.example.test", login.title)
        assertEquals(listOf("https://www.forum.example.test"), login.urls)
        assertEquals("two", login.password!!.read { it.concatToString() })
        assertEquals(BrowserResponse.Failure(BrowserError.INVALID), service.handle(BrowserRequest.Save(token, "https://forum.example.test/", "nick", password(""))))

        val lookalike = assertIs<BrowserResponse.Logins>(service.handle(BrowserRequest.Logins(token, "https://forum.examp1e.test/login")))
        assertEquals(emptyList(), lookalike.logins)
        assertEquals("forum.example.test", lookalike.lookalike)
        assertNull(assertIs<BrowserResponse.Logins>(service.handle(BrowserRequest.Logins(token, "https://forum.example.test/"))).lookalike)
        assertEquals(BrowserResponse.Failure(BrowserError.LOOKALIKE), service.handle(BrowserRequest.Save(token, "https://forum.examp1e.test/", "nick", password("three"))))
        assertEquals(1, (session.state.value as VaultState.Unlocked).items.size)
    }

    @Test
    fun `a mailbox fills its address and password and saving updates it in place`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(password("master password"))
        val mailbox = session.addItem(EmailAddress("Почта", "owner@example.test", urls = listOf("https://mail.example.test"), password = Secret.fromText("one")))
        val service = BrowserService(session, SettingsBrowserClientStore(InMemorySettingsStore()), crypto, TotpGenerator(crypto), time)
        val pending = service.handle(BrowserRequest.Pair("Firefox")) as BrowserResponse.PairPending
        service.approve(pending.requestId)
        val token = (service.handle(BrowserRequest.PairStatus(pending.requestId)) as BrowserResponse.PairApproved).token

        val logins = assertIs<BrowserResponse.Logins>(service.handle(BrowserRequest.Logins(token, "https://mail.example.test/inbox")))
        assertEquals(listOf(LoginSummary(mailbox.id.value, "Почта", "owner@example.test", false)), logins.logins)
        val credentials = assertIs<BrowserResponse.Credentials>(service.handle(BrowserRequest.Credentials(token, "https://mail.example.test", mailbox.id.value)))
        assertEquals("owner@example.test", credentials.username)
        assertEquals("one", credentials.password!!.read { it.concatToString() })
        assertEquals(BrowserResponse.Failure(BrowserError.NOT_FOUND), service.handle(BrowserRequest.TotpCode(token, "https://mail.example.test", mailbox.id.value)))

        assertEquals(BrowserResponse.Saved(created = false, updated = true), service.handle(BrowserRequest.Save(token, "https://mail.example.test/", "Owner@example.test", password("two"))))
        val saved = (session.state.value as VaultState.Unlocked).items.single().payload as EmailAddress
        assertEquals("two", saved.password!!.read { it.concatToString() })
        assertEquals("owner@example.test", saved.address)
        assertEquals(1_700_000_000_000, saved.passwordChangedAtMillis)
    }

    @Test
    fun `pairing is refused while locked and a denied request tells the browser`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(password("master password"))
        val service = BrowserService(session, SettingsBrowserClientStore(InMemorySettingsStore()), crypto, TotpGenerator(crypto), time)
        val pending = service.handle(BrowserRequest.Pair("Firefox")) as BrowserResponse.PairPending
        service.deny(pending.requestId)
        assertEquals(BrowserResponse.PairDenied, service.handle(BrowserRequest.PairStatus(pending.requestId)))
        session.lock()
        assertEquals(BrowserResponse.Failure(BrowserError.LOCKED), service.handle(BrowserRequest.Pair("Firefox")))
        assertEquals(BrowserResponse.Status(paired = false, locked = true), service.handle(BrowserRequest.Status(null)))
    }

    @Test
    fun `a paired browser gets the app theme even while the vault is locked`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(password("master password"))
        val theme = BrowserTheme(ThemeMode.DARK, mapOf(ThemeRole.PRIMARY to 0x3D64D8), mapOf(ThemeRole.PRIMARY to 0xB3C5FF))
        val service = BrowserService(session, SettingsBrowserClientStore(InMemorySettingsStore()), crypto, TotpGenerator(crypto), time) { theme }
        val pending = service.handle(BrowserRequest.Pair("Firefox")) as BrowserResponse.PairPending
        service.approve(pending.requestId)
        val token = (service.handle(BrowserRequest.PairStatus(pending.requestId)) as BrowserResponse.PairApproved).token
        session.lock()

        assertEquals(BrowserResponse.Theme(theme), service.handle(BrowserRequest.Theme(token)))
        assertEquals(BrowserResponse.Failure(BrowserError.NOT_PAIRED), service.handle(BrowserRequest.Theme("forged")))
        val plain = BrowserService(session, SettingsBrowserClientStore(InMemorySettingsStore()), crypto, TotpGenerator(crypto), time)
        assertEquals(BrowserResponse.Failure(BrowserError.NOT_PAIRED), plain.handle(BrowserRequest.Theme(token)))
    }

    @Test
    fun `a paired browser reports its extension version, which survives a restart`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(password("master password"))
        val settings = InMemorySettingsStore()
        val service = BrowserService(session, SettingsBrowserClientStore(settings), crypto, TotpGenerator(crypto), time)
        val pending = assertIs<BrowserResponse.PairPending>(service.handle(BrowserRequest.Pair("Firefox")))
        service.approve(pending.requestId)
        val token = assertIs<BrowserResponse.PairApproved>(service.handle(BrowserRequest.PairStatus(pending.requestId))).token

        assertEquals(BrowserResponse.Status(paired = false, locked = false), service.handle(BrowserRequest.Status("forged", "9.9.9")))
        assertNull(service.clients.value.single().extensionVersion)
        service.handle(BrowserRequest.Status(token, "not a version"))
        assertNull(service.clients.value.single().extensionVersion)
        assertEquals(BrowserResponse.Status(paired = true, locked = false), service.handle(BrowserRequest.Status(token, "1.4.0")))
        assertEquals("1.4.0", service.clients.value.single().extensionVersion)

        val restarted = BrowserService(session, SettingsBrowserClientStore(settings), crypto, TotpGenerator(crypto), time)
        restarted.load()
        assertEquals("1.4.0", restarted.clients.value.single().extensionVersion)
        assertEquals("Firefox", restarted.clients.value.single().name)
    }

    @Test
    fun `clients stored before extension versions were tracked still load`() = runTest(dispatcher) {
        val settings = InMemorySettingsStore()
        settings.write("browser.clients", "id1|digest|1|2|Firefox Developer Edition")
        val client = SettingsBrowserClientStore(settings).load().single()
        assertEquals("Firefox Developer Edition", client.name)
        assertNull(client.extensionVersion)
    }
}
