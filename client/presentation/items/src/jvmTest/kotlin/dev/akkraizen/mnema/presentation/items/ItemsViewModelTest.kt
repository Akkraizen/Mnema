package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.model.PasswordHistoryEntry
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.NumberKind
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.DocumentKind
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.YearlyDate
import dev.akkraizen.mnema.core.model.TotpAlgorithm
import dev.akkraizen.mnema.core.testing.FakeClipboard
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.SecretClipboard
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ItemsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val time = FakeTimeProvider(nowMillis = 59_000)
    private val clipboard = FakeClipboard()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.prepare(): Pair<VaultSession, ItemsViewModel> {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val model = ItemsViewModel(session, SecretClipboard(clipboard, backgroundScope), TotpGenerator(crypto), time)
        return session to model
    }

    @Test
    fun `favorites and tags are set from the detail`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val bank = session.addItem(Login("Bank"))
        model.onIntent(ItemsIntent.SetFavorite(bank.id, true))
        model.onIntent(ItemsIntent.SetTags(bank.id, "money, Work ,money"))
        val summary = model.state.value.items.single()
        assertTrue(summary.favorite)
        assertEquals(listOf("money", "Work"), summary.tags)
        model.onIntent(ItemsIntent.Search("work"))
        assertEquals(listOf(bank.id), model.state.value.items.map { it.id })
        model.onIntent(ItemsIntent.Search(""))

        model.onIntent(ItemsIntent.SelectTab("TAG:Work"))
        assertEquals("LOGIN", model.state.value.tab)
        model.onIntent(ItemsIntent.Open(bank.id))
        assertEquals(listOf("money", "Work"), model.state.value.detail!!.tags)
        model.onIntent(ItemsIntent.SetFavorite(bank.id, false))
        assertEquals(false, model.state.value.detail!!.favorite)
        model.onIntent(ItemsIntent.SelectTab(ItemTab.FAVORITES_KEY))
        model.onIntent(ItemsIntent.Open(bank.id))
        assertEquals("LOGIN", model.state.value.tab)
    }

    @Test
    fun `search filters the list`() = runTest(dispatcher) {
        val (session, model) = prepare()
        session.addItem(Login("Bank", username = "owner"))
        session.addItem(Login("Forum", username = "nick"))
        assertEquals(listOf("Bank", "Forum"), model.state.value.items.map { it.title })
        model.onIntent(ItemsIntent.Search("nick"))
        assertEquals(listOf("Forum"), model.state.value.items.map { it.title })
        assertEquals(2, model.state.value.totalCount)
    }

    @Test
    fun `secrets stay hidden until the owner shows them, without a password prompt`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val item = session.addItem(Login("Mail", username = "owner", password = Secret.fromText("hunter-2")))
        model.onIntent(ItemsIntent.Open(item.id))
        val passwordField = FieldId(FieldKey.PASSWORD)
        val hidden = model.state.value.detail!!.fields.single { it.id == passwordField }
        assertNull(hidden.value)
        assertEquals(8, hidden.secretLength)

        model.onIntent(ItemsIntent.Reveal(passwordField))
        assertEquals("hunter-2", model.state.value.detail!!.fields.single { it.id == passwordField }.value)

        model.onIntent(ItemsIntent.Hide(passwordField))
        assertNull(model.state.value.detail!!.fields.single { it.id == passwordField }.value)

        model.onIntent(ItemsIntent.Reveal(passwordField))
        model.onIntent(ItemsIntent.Close)
        model.onIntent(ItemsIntent.Open(item.id))
        assertNull(model.state.value.detail!!.fields.single { it.id == passwordField }.value)
    }

    @Test
    fun `copying a secret uses the clipboard without revealing it`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val item = session.addItem(RecoveryCodes("Codes", listOf(Secret.fromText("aaaa"), Secret.fromText("bbbb"))))
        model.onIntent(ItemsIntent.Open(item.id))
        model.onIntent(ItemsIntent.Copy(FieldId(FieldKey.RECOVERY_CODE, 1)))
        assertEquals("bbbb", clipboard.content)
        assertEquals(ItemsMessage.COPIED, model.state.value.message)
        assertTrue(model.state.value.detail!!.fields.none { it.revealed && it.secret })
    }

    @Test
    fun `totp codes are shown and copied`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val totp = Totp(Secret.fromText("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"), TotpAlgorithm.SHA1, digits = 8)
        val item = session.addItem(Login("2FA", totp = totp))
        model.onIntent(ItemsIntent.Open(item.id))
        assertEquals("94287082", model.state.value.detail!!.totp!!.code)
        assertEquals(1, model.state.value.detail!!.totp!!.secondsRemaining)
        model.onIntent(ItemsIntent.CopyTotp)
        assertEquals("94287082", clipboard.content)
        model.onIntent(ItemsIntent.Close)
        assertNull(model.state.value.detail)
    }

    @Test
    fun `deleting closes the item and locking clears the selection`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val first = session.addItem(Login("One"))
        val second = session.addItem(Login("Two"))
        model.onIntent(ItemsIntent.Open(first.id))
        model.onIntent(ItemsIntent.Delete(first.id))
        assertNull(model.state.value.detail)
        assertEquals(ItemsMessage.DELETED, model.state.value.message)
        model.onIntent(ItemsIntent.Open(second.id))
        model.onIntent(ItemsIntent.Lock)
        assertNull(model.state.value.detail)
        assertTrue(model.state.value.items.isEmpty())
    }

    @Test
    fun `logins are the starting section and the chosen one is kept while the owner searches`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val item = session.addItem(Login("Mail", username = "owner"))
        assertEquals("LOGIN", model.state.value.tab)
        model.onIntent(ItemsIntent.SelectTab("PHONE"))
        model.onIntent(ItemsIntent.Search("nothing"))
        assertEquals("PHONE", model.state.value.tab)
        model.onIntent(ItemsIntent.SelectTab("ALL"))
        assertEquals("LOGIN", model.state.value.tab)
        model.onIntent(ItemsIntent.SelectTab("CARD"))
        model.onIntent(ItemsIntent.Open(item.id))
        model.onIntent(ItemsIntent.Close)
        assertEquals("LOGIN", model.state.value.tab)
    }

    @Test
    fun `servers and licenses show their fields and hide their keys`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val server = session.addItem(Server("VPS", host = "vps.example.test", port = 22, username = "admin", privateKey = Secret.fromText("ssh-key"), passphrase = Secret.fromText("key-phrase"), providerUrl = "https://hosting.example.test"))
        val license = session.addItem(License("Editor", product = "Example Editor", key = Secret.fromText("AAAA-BBBB"), url = "https://editor.example.test"))
        assertEquals(mapOf("VPS" to "admin@vps.example.test", "Editor" to "Example Editor"), model.state.value.items.associate { it.title to it.subtitle })
        model.onIntent(ItemsIntent.Open(server.id))
        val serverFields = model.state.value.detail!!.fields
        assertEquals(listOf(FieldKey.HOST, FieldKey.PORT, FieldKey.USERNAME, FieldKey.PRIVATE_KEY, FieldKey.PASSPHRASE, FieldKey.PROVIDER_URL), serverFields.map { it.id.key })
        assertNull(serverFields.single { it.id.key == FieldKey.PRIVATE_KEY }.value)
        assertNull(serverFields.single { it.id.key == FieldKey.PASSPHRASE }.value)
        model.onIntent(ItemsIntent.Open(license.id))
        assertEquals("https://editor.example.test", model.state.value.detail!!.fields.single { it.id.key == FieldKey.URL }.value)
        model.onIntent(ItemsIntent.Copy(FieldId(FieldKey.LICENSE_KEY, 0)))
        assertEquals("AAAA-BBBB", clipboard.content)
        assertTrue(model.state.value.detail!!.fields.none { it.revealed && it.secret })
    }

    @Test
    fun `an identity document shows its fields and hides its number`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val document = session.addItem(
            IdentityDocument(
                "Passport",
                kind = DocumentKind.PASSPORT,
                number = Secret.fromText("00 00 000000"),
                holder = "Owner Name",
                issuer = "Example Office",
                issuedAtMillis = dev.akkraizen.mnema.core.common.CalendarDate(2016, 12, 10).toEpochMillisUtc(),
                expiresAtMillis = dev.akkraizen.mnema.core.common.CalendarDate(2026, 12, 10).toEpochMillisUtc(),
            ),
        )
        assertEquals("Owner Name", model.state.value.items.single().subtitle)
        model.onIntent(ItemsIntent.Open(document.id))
        val fields = model.state.value.detail!!.fields
        assertEquals(
            listOf(FieldKey.DOCUMENT_KIND, FieldKey.DOCUMENT_NUMBER, FieldKey.FULL_NAME, FieldKey.ISSUER, FieldKey.ISSUED_ON, FieldKey.EXPIRES_ON),
            fields.map { it.id.key },
        )
        assertEquals("PASSPORT", fields[0].value)
        assertNull(fields[1].value)
        assertEquals("10.12.2016", fields[4].value)
        assertEquals("10.12.2026", fields[5].value)
        model.onIntent(ItemsIntent.Copy(FieldId(FieldKey.DOCUMENT_NUMBER, 0)))
        assertEquals("00 00 000000", clipboard.content)
    }

    @Test
    fun `previous passwords are listed masked after the notes`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val login = session.addItem(
            Login("Site", password = Secret.fromText("now"), passwordHistory = listOf(PasswordHistoryEntry(Secret.fromText("before"), 1))),
        )
        model.onIntent(ItemsIntent.Open(login.id))
        val previous = model.state.value.detail!!.fields.last()
        assertEquals(FieldKey.PREVIOUS_PASSWORD, previous.id.key)
        assertNull(previous.value)
        model.onIntent(ItemsIntent.Copy(previous.id))
        assertEquals("before", clipboard.content)
    }

    @Test
    fun `a number shows its kind and status`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val number = session.addItem(PhoneNumber("Telegram", "+10000000000", kind = NumberKind.FRAGMENT, status = NumberStatus.ROTATING, noExpiry = true))
        model.onIntent(ItemsIntent.Open(number.id))
        val fields = model.state.value.detail!!.fields
        assertEquals(listOf(FieldKey.NUMBER, FieldKey.NUMBER_KIND, FieldKey.NUMBER_STATUS, FieldKey.TERM), fields.map { it.id.key })
        assertEquals("FRAGMENT", fields[1].value)
        assertEquals("ROTATING", fields[2].value)
    }

    @Test
    fun `terms show as without expiry or as a yearly date`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val forever = session.addItem(License("Forever", noExpiry = true))
        val yearly = session.addItem(Server("Domain", yearly = YearlyDate(3, 5)))
        model.onIntent(ItemsIntent.Open(forever.id))
        assertEquals(listOf(FieldKey.TERM), model.state.value.detail!!.fields.map { it.id.key })
        model.onIntent(ItemsIntent.Open(yearly.id))
        val field = model.state.value.detail!!.fields.single()
        assertEquals(FieldKey.EXPIRES_YEARLY, field.id.key)
        assertEquals("05.03", field.value)
        val monthly = session.addItem(Server("Hosting", monthly = MonthlyDate(7)))
        model.onIntent(ItemsIntent.Open(monthly.id))
        val monthlyField = model.state.value.detail!!.fields.single()
        assertEquals(FieldKey.EXPIRES_MONTHLY, monthlyField.id.key)
        assertEquals("7", monthlyField.value)
    }

    @Test
    fun `a deletion can be undone and selected items change together`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val first = session.addItem(Login("One", urls = listOf("https://www.Mail.example.test/inbox")))
        val second = session.addItem(Login("Two"))
        val third = session.addItem(Login("Three"))
        assertEquals("mail.example.test", model.state.value.items.first { it.id == first.id }.domain)

        model.onIntent(ItemsIntent.ToggleSelected(first.id))
        model.onIntent(ItemsIntent.ToggleSelected(second.id))
        assertTrue(model.state.value.selecting)
        model.onIntent(ItemsIntent.FavoriteSelected(true))
        model.onIntent(ItemsIntent.SelectAll(listOf(first.id, second.id)))
        model.onIntent(ItemsIntent.TagSelected("work"))
        assertEquals(ItemsMessage.UPDATED, model.state.value.message)
        assertFalse(model.state.value.selecting)
        assertTrue(model.state.value.items.filter { it.id != third.id }.all { it.favorite && it.tags == listOf("work") })

        model.onIntent(ItemsIntent.SelectAll(listOf(first.id, second.id)))
        model.onIntent(ItemsIntent.DeleteSelected)
        assertEquals(ItemsMessage.DELETED, model.state.value.message)
        assertEquals(2, model.state.value.deletedCount)
        assertEquals(listOf(third.id), model.state.value.items.map { it.id })
        model.onIntent(ItemsIntent.UndoDelete)
        assertEquals(ItemsMessage.RESTORED, model.state.value.message)
        assertEquals(3, model.state.value.items.size)
        assertEquals(0, model.state.value.deletedCount)
    }

    @Test
    fun `shift selection adds the range from the last toggled item`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val ids = listOf("A", "B", "C", "D", "E").map { session.addItem(Login(it)).id }

        model.onIntent(ItemsIntent.ToggleSelected(ids[1]))
        model.onIntent(ItemsIntent.SelectRange(ids[3], ids))
        assertEquals(setOf(ids[1], ids[2], ids[3]), model.state.value.selected)
        model.onIntent(ItemsIntent.SelectRange(ids[0], ids))
        assertEquals(setOf(ids[0], ids[1], ids[2], ids[3]), model.state.value.selected)

        model.onIntent(ItemsIntent.ClearSelection)
        model.onIntent(ItemsIntent.SelectRange(ids[4], ids))
        assertEquals(setOf(ids[4]), model.state.value.selected)
    }

    @Test
    fun `selected items lose a tag and leave favorites together`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val first = session.addItem(Login("One"))
        val second = session.addItem(Login("Two"))
        session.setTags(first.id, listOf("work", "home"))
        session.setTags(second.id, listOf("Work"))
        session.setFavorite(first.id, true)

        model.onIntent(ItemsIntent.SelectAll(listOf(first.id, second.id)))
        assertEquals(listOf("home", "work"), model.state.value.selectedTags)
        assertFalse(model.state.value.selectedFavorite)
        model.onIntent(ItemsIntent.FavoriteSelected(true))
        model.onIntent(ItemsIntent.SelectAll(listOf(first.id, second.id)))
        assertTrue(model.state.value.selectedFavorite)

        model.onIntent(ItemsIntent.UntagSelected("WORK"))
        assertEquals(ItemsMessage.UPDATED, model.state.value.message)
        assertFalse(model.state.value.selecting)
        assertEquals(mapOf(first.id to listOf("home"), second.id to emptyList()), model.state.value.items.associate { it.id to it.tags })

        model.onIntent(ItemsIntent.SelectAll(listOf(first.id, second.id)))
        model.onIntent(ItemsIntent.FavoriteSelected(false))
        assertTrue(model.state.value.items.none { it.favorite })
    }

    @Test
    fun `a filter is kept until cleared and the clipboard countdown ends when cleared`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val item = session.addItem(Login("Mail", password = Secret.fromText("secret"), passwordChangedAtMillis = 0))
        model.onIntent(ItemsIntent.Filter(ItemFilter(ItemFilterKind.WEAK, setOf(item.id))))
        assertEquals(ItemFilterKind.WEAK, model.state.value.filter?.kind)
        model.onIntent(ItemsIntent.Filter(null))
        assertNull(model.state.value.filter)

        model.onIntent(ItemsIntent.Open(item.id))
        assertEquals(0L, model.state.value.detail?.passwordAgeDays)
        model.onIntent(ItemsIntent.Copy(model.state.value.detail!!.fields.first { it.secret }.id))
        assertEquals(1L, model.state.value.clipboard?.copy)
        model.onIntent(ItemsIntent.ClearClipboard)
        assertNull(model.state.value.clipboard)
    }

    @Test
    fun `the palette copies a password or username without opening the item`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val item = session.addItem(Login("Mail", username = "owner", password = Secret.fromText("hunter2")))
        model.onIntent(ItemsIntent.CopyPassword(item.id))
        assertEquals("hunter2", clipboard.content)
        assertNull(model.state.value.detail)
        model.onIntent(ItemsIntent.CopyUsername(item.id))
        assertEquals("owner", clipboard.content)
        assertEquals(ItemsMessage.COPIED, model.state.value.message)
    }

    @Test
    fun `copying credentials marks the item used, other fields do not`() = runTest(dispatcher) {
        val (session, model) = prepare()
        val item = session.addItem(Login("Mail", username = "owner", password = Secret.fromText("hunter2"), urls = listOf("https://mail.example.test")))
        fun lastUsed() = ((session.state.value as VaultState.Unlocked).items.single().payload as Login).lastUsedAtMillis
        model.onIntent(ItemsIntent.Open(item.id))
        model.onIntent(ItemsIntent.Copy(FieldId(FieldKey.URL)))
        assertNull(lastUsed())
        model.onIntent(ItemsIntent.Copy(FieldId(FieldKey.PASSWORD)))
        assertEquals(time.nowMillis, lastUsed())
    }
}
