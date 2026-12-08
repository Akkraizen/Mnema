package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.rotation.EmailAliasException
import dev.akkraizen.mnema.core.rotation.EmailAliasGateway
import dev.akkraizen.mnema.core.rotation.EmailAliasService
import dev.akkraizen.mnema.core.rotation.EmailAliases
import dev.akkraizen.mnema.core.rotation.WorkflowDocuments
import dev.akkraizen.mnema.core.generator.CharacterClass
import dev.akkraizen.mnema.core.generator.PassphraseGenerator
import dev.akkraizen.mnema.core.generator.PasswordGenerator
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.DocumentKind
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.RecoveryHintKind
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import dev.akkraizen.mnema.core.testing.InMemoryGraphStorage
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.common.CalendarDate
import kotlin.test.assertFalse
import kotlin.test.assertNull
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.YearlyDate
import dev.akkraizen.mnema.core.model.TotpAlgorithm
import dev.akkraizen.mnema.core.testing.FakeClipboard
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.SecretClipboard
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class EditorViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val time = FakeTimeProvider(nowMillis = 1_000_000)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.session(): VaultSession {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        return session
    }

    private fun editor(session: VaultSession, graphs: GraphStorage = InMemoryGraphStorage()) =
        EditorViewModel(session, graphs, PasswordGenerator(crypto), TotpGenerator(crypto), time)

    private fun items(session: VaultSession) = (session.state.value as VaultState.Unlocked).items

    private fun EditorViewModel.set(field: EditorField, value: String) = onIntent(EditorIntent.Change(field, value))

    @Test
    fun `recovery links and hints are saved with a new login`() = runTest(dispatcher) {
        val session = session()
        val mailbox = session.addItem(EmailAddress("Backup mail", "backup@example.test"))
        val codes = session.addItem(RecoveryCodes("Codes"))
        val graphs = InMemoryGraphStorage()
        val model = editor(session, graphs)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        assertEquals(listOf(mailbox.id, codes.id), model.state.value.recoveryCandidates.map { it.id })
        model.set(EditorField.TITLE, "Shop")
        model.onIntent(EditorIntent.LinkRecovery(mailbox.id))
        model.onIntent(EditorIntent.LinkRecovery(codes.id))
        model.onIntent(EditorIntent.AddRecoveryHint(RecoveryHintKind.SECURITY_QUESTION))
        model.onIntent(EditorIntent.AddRecoveryHint(RecoveryHintKind.OTHER))
        model.onIntent(EditorIntent.ChangeRecoveryHint(0, " generated answer "))
        assertTrue(model.state.value.recoveryCandidates.isEmpty())
        model.onIntent(EditorIntent.Save)
        val saved = assertNotNull(model.state.value.saved)
        val login = items(session).single { it.id == saved }.payload as Login
        assertEquals(listOf(RecoveryHintKind.SECURITY_QUESTION), login.recoveryHints.map { it.kind })
        assertEquals("generated answer", login.recoveryHints.single().text.read { it.concatToString() })
        assertEquals(
            setOf(GraphEdge(saved, mailbox.id, EdgeType.RECOVERS_WITH), GraphEdge(saved, codes.id, EdgeType.RECOVERS_WITH)),
            graphs.graph.value.edges,
        )
    }

    @Test
    fun `unlinking a recovery item removes only that edge`() = runTest(dispatcher) {
        val session = session()
        val login = session.addItem(Login("Shop"))
        val mailbox = session.addItem(EmailAddress("Mail", "owner@example.test"))
        val phone = session.addItem(PhoneNumber("Phone", "+10000000001"))
        val other = session.addItem(Login("Other"))
        val kept = GraphEdge(login.id, phone.id, EdgeType.USES_NUMBER)
        val unrelated = GraphEdge(login.id, other.id, EdgeType.SIGNS_IN_WITH)
        val graphs = InMemoryGraphStorage(AccountGraph(listOf(GraphEdge(login.id, mailbox.id, EdgeType.USES_EMAIL), kept, unrelated)))
        val model = editor(session, graphs)
        model.onIntent(EditorIntent.StartEditing(login.id))
        assertEquals(listOf(mailbox.id, phone.id), model.state.value.recoveryLinks.map { it.to })
        assertFalse(model.state.value.dirty)
        model.onIntent(EditorIntent.UnlinkRecovery(mailbox.id))
        assertTrue(model.state.value.dirty)
        assertTrue(mailbox.id in model.state.value.recoveryCandidates.map { it.id })
        model.onIntent(EditorIntent.Save)
        assertNotNull(model.state.value.saved)
        assertEquals(setOf(kept, unrelated), graphs.graph.value.edges)
    }

    @Test
    fun `a new login signs in with another service without a password`() = runTest(dispatcher) {
        val session = session()
        val google = session.addItem(Login("Google", "owner@example.test"))
        val mailbox = session.addItem(EmailAddress("Mail", "owner@example.test"))
        session.addItem(PhoneNumber("Phone", "+10000000001"))
        val graphs = InMemoryGraphStorage()
        val model = editor(session, graphs)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        assertEquals(listOf(google.id, mailbox.id), model.state.value.signInCandidates.map { it.id })
        model.set(EditorField.TITLE, "Forum")
        model.onIntent(EditorIntent.LinkSignIn(google.id))
        model.onIntent(EditorIntent.LinkRecovery(google.id))
        assertEquals(listOf(mailbox.id), model.state.value.signInCandidates.map { it.id })
        assertTrue(model.state.value.dirty)
        model.onIntent(EditorIntent.Save)
        val saved = assertNotNull(model.state.value.saved)
        assertNull((items(session).single { it.id == saved }.payload as Login).password)
        assertEquals(
            setOf(GraphEdge(saved, google.id, EdgeType.SIGNS_IN_WITH), GraphEdge(saved, google.id, EdgeType.RECOVERS_WITH)),
            graphs.graph.value.edges,
        )
    }

    @Test
    fun `sign in links load separately and unlinking keeps recovery edges`() = runTest(dispatcher) {
        val session = session()
        val login = session.addItem(Login("Forum"))
        val google = session.addItem(Login("Google"))
        val apple = session.addItem(Login("Apple"))
        val phone = session.addItem(PhoneNumber("Phone", "+10000000001"))
        val recovery = GraphEdge(login.id, google.id, EdgeType.RECOVERS_WITH)
        val number = GraphEdge(login.id, phone.id, EdgeType.USES_NUMBER)
        val appleSignIn = GraphEdge(login.id, apple.id, EdgeType.SIGNS_IN_WITH)
        val graphs = InMemoryGraphStorage(AccountGraph(listOf(GraphEdge(login.id, google.id, EdgeType.SIGNS_IN_WITH), recovery, number, appleSignIn)))
        val model = editor(session, graphs)
        model.onIntent(EditorIntent.StartEditing(login.id))
        assertEquals(listOf(apple.id, google.id), model.state.value.signInLinks.map { it.to })
        assertEquals(listOf(google.id, phone.id), model.state.value.recoveryLinks.map { it.to })
        assertTrue(model.state.value.signInCandidates.isEmpty())
        assertFalse(model.state.value.dirty)
        model.onIntent(EditorIntent.UnlinkSignIn(google.id))
        assertEquals(listOf(google.id), model.state.value.signInCandidates.map { it.id })
        model.onIntent(EditorIntent.Save)
        assertNotNull(model.state.value.saved)
        assertEquals(setOf(recovery, number, appleSignIn), graphs.graph.value.edges)
    }

    @Test
    fun `only logins and mailboxes can be sign in services`() = runTest(dispatcher) {
        val session = session()
        val phone = session.addItem(PhoneNumber("Phone", "+10000000001"))
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.onIntent(EditorIntent.LinkSignIn(phone.id))
        assertTrue(model.state.value.signInLinks.isEmpty())
        assertFalse(model.state.value.dirty)
    }

    @Test
    fun `a mailbox keeps its provider sites and password`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.EMAIL))
        assertTrue(EditorField.URLS in model.state.value.fields)
        assertTrue(EditorField.PASSWORD in model.state.value.fields)
        model.set(EditorField.EMAIL_ADDRESS, "owner@example.test")
        model.set(EditorField.URLS, " https://mail.example.test \n\nhttps://accounts.example.test")
        model.set(EditorField.PASSWORD, "generated password")
        assertTrue(model.state.value.valueOf(EditorField.TITLE).isNotBlank())
        assertNotNull(model.state.value.password)
        model.onIntent(EditorIntent.Save)
        val saved = assertNotNull(model.state.value.saved)
        val mailbox = items(session).single { it.id == saved }.payload as EmailAddress
        assertEquals(listOf("https://mail.example.test", "https://accounts.example.test"), mailbox.urls)
        assertEquals("generated password", mailbox.password!!.read { it.concatToString() })
        assertEquals(1_000_000, mailbox.passwordChangedAtMillis)
        model.onIntent(EditorIntent.StartEditing(saved))
        assertEquals("generated password", model.state.value.valueOf(EditorField.PASSWORD))
        assertEquals("https://mail.example.test\nhttps://accounts.example.test", model.state.value.valueOf(EditorField.URLS))
        assertFalse(model.state.value.dirty)
    }

    @Test
    fun `a legacy sms flag becomes an sms method on the next save`()= runTest(dispatcher) {
        val session = session()
        val login = session.addItem(Login("Old", smsTwoFactor = true))
        val model = editor(session)
        model.onIntent(EditorIntent.StartEditing(login.id))
        assertEquals(setOf(TwoFactorMethod.SMS), model.state.value.twoFactor)
        model.onIntent(EditorIntent.Save)
        val saved = items(session).single().payload as Login
        assertFalse(saved.smsTwoFactor)
        assertEquals(setOf(TwoFactorMethod.SMS), saved.twoFactor)
    }

    @Test
    fun `a stored totp secret implies an authenticator`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.TOTP_SECRET, "JBSWY3DPEHPK3PXP")
        assertTrue(model.state.value.authenticatorImplied)
        assertTrue(TwoFactorMethod.AUTHENTICATOR in model.state.value.effectiveTwoFactor)
    }

    @Test
    fun `hint drafts never print their text`() {
        assertFalse(RecoveryHintDraft(RecoveryHintKind.OTHER, "generated-hint").toString().contains("generated-hint"))
    }

    @Test
    fun `a new login is saved with every field`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.TITLE, " Mail ")
        model.set(EditorField.USERNAME, "owner@example.test")
        model.set(EditorField.PASSWORD, "pass word")
        model.set(EditorField.URLS, "https://a.example.test\n\n https://b.example.test ")
        model.set(EditorField.TOTP_SECRET, "jbsw y3dp ehpk 3pxp")
        model.set(EditorField.EMAIL, " owner@example.test ")
        model.set(EditorField.PHONE, "+10000000003")
        model.onIntent(EditorIntent.Save)
        val saved = assertNotNull(model.state.value.saved)
        val login = items(session).single { it.id == saved }.payload as Login
        assertEquals("Mail", login.title)
        assertEquals("owner@example.test", login.email)
        assertEquals("+10000000003", login.phone)
        model.onIntent(EditorIntent.StartEditing(saved))
        assertEquals("owner@example.test", model.state.value.valueOf(EditorField.EMAIL))
        assertEquals("+10000000003", model.state.value.valueOf(EditorField.PHONE))
        assertEquals(listOf("https://a.example.test", "https://b.example.test"), login.urls)
        assertEquals("pass word", login.password!!.read { it.concatToString() })
        assertEquals(TotpAlgorithm.SHA1, login.totp!!.algorithm)
    }

    @Test
    fun `tags and status are edited as separate fields`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        assertTrue(EditorField.TAGS in model.state.value.fields)
        assertTrue(EditorField.STATUS in model.state.value.fields)
        model.set(EditorField.TITLE, "Service")
        model.set(EditorField.TAGS, "service, Work")
        model.set(EditorField.STATUS, ItemStatus.ARCHIVED.name)
        model.onIntent(EditorIntent.Save)
        val saved = items(session).single()
        assertEquals(listOf("service", "Work"), saved.tags)
        assertEquals(ItemStatus.ARCHIVED, saved.status)

        model.onIntent(EditorIntent.StartEditing(saved.id))
        assertEquals("service, Work", model.state.value.valueOf(EditorField.TAGS))
        assertEquals(ItemStatus.ARCHIVED.name, model.state.value.valueOf(EditorField.STATUS))
        assertFalse(model.state.value.dirty)
        model.set(EditorField.TAGS, "")
        model.set(EditorField.STATUS, ItemStatus.CLOSED.name)
        model.onIntent(EditorIntent.Save)
        val edited = items(session).single()
        assertEquals(emptyList(), edited.tags)
        assertEquals(ItemStatus.CLOSED, edited.status)

        session.setTags(edited.id, listOf("kept"))
        model.onIntent(EditorIntent.StartEditing(edited.id))
        model.set(EditorField.STATUS, ItemStatus.ACTIVE.name)
        model.onIntent(EditorIntent.Save)
        assertEquals(listOf("kept"), items(session).single().tags)
        assertEquals(ItemStatus.ACTIVE, items(session).single().status)
    }

    @Test
    fun `validation errors are reported per field`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.CARD))
        model.set(EditorField.CARD_EXPIRY, "13/26")
        model.onIntent(EditorIntent.Save)
        assertEquals(
            mapOf(EditorField.TITLE to EditorError.TITLE_REQUIRED, EditorField.CARD_EXPIRY to EditorError.INVALID_EXPIRY),
            model.state.value.errors,
        )
        assertEquals("1326", model.state.value.valueOf(EditorField.CARD_EXPIRY))
        model.set(EditorField.CARD_EXPIRY, "1226")
        assertEquals(setOf(EditorField.TITLE), model.state.value.errors.keys)
    }

    @Test
    fun `phone numbers need a number and a valid date`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.PHONE))
        model.set(EditorField.TITLE, "Virtual")
        model.set(EditorField.EXPIRES_ON, "31.02.2027")
        model.onIntent(EditorIntent.Save)
        assertEquals(mapOf(EditorField.NUMBER to EditorError.VALUE_REQUIRED, EditorField.EXPIRES_ON to EditorError.INVALID_DATE), model.state.value.errors)
        model.set(EditorField.NUMBER, "+10000000001")
        model.set(EditorField.EXPIRES_ON, "28.02.2027")
        model.onIntent(EditorIntent.Save)
        val phone = items(session).single().payload as PhoneNumber
        assertEquals("28.02.2027", dev.akkraizen.mnema.core.common.CalendarDate.fromEpochMillisUtc(phone.expiresAtMillis!!).formatDayMonthYear())
    }

    @Test
    fun `an invalid totp secret is refused`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.TITLE, "2FA")
        model.set(EditorField.TOTP_SECRET, "not base32!")
        model.onIntent(EditorIntent.Save)
        assertEquals(mapOf(EditorField.TOTP_SECRET to EditorError.INVALID_TOTP_SECRET), model.state.value.errors)
    }

    @Test
    fun `editing keeps the id and the totp settings`() = runTest(dispatcher) {
        val session = session()
        val original = session.addItem(
            Login("Mail", password = Secret.fromText("old"), totp = Totp(Secret.fromText("JBSWY3DPEHPK3PXP"), TotpAlgorithm.SHA256, digits = 8)),
        )
        val model = editor(session)
        model.onIntent(EditorIntent.StartEditing(original.id))
        assertEquals("old", model.state.value.valueOf(EditorField.PASSWORD))
        model.onIntent(EditorIntent.ChangeType(ItemType.CARD))
        assertEquals(ItemType.LOGIN, model.state.value.type)
        model.set(EditorField.PASSWORD, "new")
        model.onIntent(EditorIntent.Save)
        assertEquals(original.id, model.state.value.saved)
        val login = items(session).single().payload as Login
        assertEquals("new", login.password!!.read { it.concatToString() })
        assertEquals(TotpAlgorithm.SHA256, login.totp!!.algorithm)
        assertEquals(8, login.totp!!.digits)
        assertEquals(listOf("old"), login.passwordHistory.map { it.password.read { chars -> chars.concatToString() } })
        assertEquals(1_000_000, login.passwordHistory.single().replacedAtMillis)
        model.onIntent(EditorIntent.StartEditing(original.id))
        model.set(EditorField.TITLE, "Mail box")
        model.onIntent(EditorIntent.Save)
        assertEquals(1, (items(session).single().payload as Login).passwordHistory.size)
    }

    @Test
    fun `changing the type of a new item keeps shared fields`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.TITLE, "Thing")
        model.set(EditorField.USERNAME, "owner")
        model.onIntent(EditorIntent.ChangeType(ItemType.CARD))
        assertEquals(mapOf(EditorField.TITLE to "Thing"), model.state.value.values)
        assertTrue(EditorField.CARD_NUMBER in model.state.value.fields)
    }

    @Test
    fun `generating a password fills the field`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.onIntent(EditorIntent.GeneratePassword)
        assertEquals(20, model.state.value.valueOf(EditorField.PASSWORD).length)
    }

    @Test
    fun `the generator follows its policy and copies through the guard`() = runTest(dispatcher) {
        val session = session()
        val clipboard = FakeClipboard()
        val model = GeneratorViewModel(session, PasswordGenerator(crypto), PassphraseGenerator(crypto), SecretClipboard(clipboard, backgroundScope))
        model.onIntent(GeneratorIntent.SetLength(2))
        assertEquals(4, model.state.value.policy.length)
        model.onIntent(GeneratorIntent.SetLength(32))
        CharacterClass.entries.filter { it != CharacterClass.DIGITS }.forEach { model.onIntent(GeneratorIntent.Toggle(it)) }
        assertTrue(model.state.value.password.all(Char::isDigit))
        assertEquals(32, model.state.value.password.length)
        model.onIntent(GeneratorIntent.Toggle(CharacterClass.DIGITS))
        assertEquals(setOf(CharacterClass.DIGITS), model.state.value.policy.classes)
        model.onIntent(GeneratorIntent.Copy)
        assertEquals(model.state.value.password, clipboard.content)
        assertTrue(model.state.value.copied)
    }

    @Test
    fun `an otpauth link fills the secret, the title and the username`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.TOTP_SECRET, "otpauth://totp/Example%20Bank:owner?secret=JBSWY3DPEHPK3PXP&algorithm=SHA512&digits=8")
        assertEquals("JBSWY3DPEHPK3PXP", model.state.value.valueOf(EditorField.TOTP_SECRET))
        assertEquals("Example Bank", model.state.value.valueOf(EditorField.TITLE))
        assertEquals("owner", model.state.value.valueOf(EditorField.USERNAME))
        model.onIntent(EditorIntent.Save)
        val login = items(session).single().payload as Login
        assertEquals(TotpAlgorithm.SHA512, login.totp!!.algorithm)
        assertEquals(8, login.totp!!.digits)
    }

    @Test
    fun `a broken otpauth link is reported`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.TOTP_SECRET, "otpauth://totp/x?issuer=nothing")
        assertEquals(mapOf(EditorField.TOTP_SECRET to EditorError.INVALID_TOTP_SECRET), model.state.value.errors)
    }

    @Test
    fun `the generator switches to eff passphrases`() = runTest(dispatcher) {
        val model = GeneratorViewModel(session(), PasswordGenerator(crypto), PassphraseGenerator(crypto), SecretClipboard(FakeClipboard(), backgroundScope))
        model.onIntent(GeneratorIntent.SetMode(GeneratorMode.PASSPHRASE))
        model.onIntent(GeneratorIntent.SetWordCount(5))
        model.onIntent(GeneratorIntent.SetSeparator("."))
        model.onIntent(GeneratorIntent.Capitalize(true))
        val words = model.state.value.password.split(".")
        assertEquals(5, words.size)
        assertTrue(words.all { it.first().isUpperCase() })
        assertEquals(65, model.state.value.entropyBits)
        model.onIntent(GeneratorIntent.SetSeparator("x"))
        assertEquals(".", model.state.value.passphrasePolicy.separator)
    }

    @Test
    fun `the password change date follows real password changes and two factor methods are kept`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.TITLE, "Shop")
        model.set(EditorField.PASSWORD, "first")
        model.onIntent(EditorIntent.ToggleTwoFactor(TwoFactorMethod.SMS))
        model.onIntent(EditorIntent.ToggleTwoFactor(TwoFactorMethod.SECURITY_KEY))
        model.onIntent(EditorIntent.Save)
        val id = assertNotNull(model.state.value.saved)
        assertEquals(1_000_000, (items(session).single().payload as Login).passwordChangedAtMillis)
        assertEquals(setOf(TwoFactorMethod.SMS, TwoFactorMethod.SECURITY_KEY), (items(session).single().payload as Login).twoFactor)

        time.advanceBy(5_000)
        model.onIntent(EditorIntent.StartEditing(id))
        assertEquals(setOf(TwoFactorMethod.SMS, TwoFactorMethod.SECURITY_KEY), model.state.value.twoFactor)
        assertFalse(model.state.value.dirty)
        model.set(EditorField.USERNAME, "owner")
        model.onIntent(EditorIntent.Save)
        assertEquals(1_000_000, (items(session).single().payload as Login).passwordChangedAtMillis)

        time.advanceBy(5_000)
        model.onIntent(EditorIntent.StartEditing(id))
        model.set(EditorField.PASSWORD, "second")
        model.onIntent(EditorIntent.Save)
        assertEquals(1_010_000, (items(session).single().payload as Login).passwordChangedAtMillis)
    }

    @Test
    fun `prices need a known currency and lifecycle fields keep the exact last use time`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.SERVER))
        model.set(EditorField.TITLE, "VPS")
        model.set(EditorField.PRICE, "4,99 x")
        assertEquals("4,99", model.state.value.valueOf(EditorField.PRICE))
        model.onIntent(EditorIntent.Save)
        assertEquals(EditorError.VALUE_REQUIRED, model.state.value.errors[EditorField.CURRENCY])
        model.set(EditorField.CURRENCY, "dollars")
        model.onIntent(EditorIntent.Save)
        assertEquals(EditorError.INVALID_CURRENCY, model.state.value.errors[EditorField.CURRENCY])
        model.set(EditorField.CURRENCY, "$")
        model.onIntent(EditorIntent.Save)
        assertEquals(Price(499, "USD"), (items(session).single().payload as Server).price)

        val login = session.addItem(Login("Forum", lastUsedAtMillis = 1_234_567))
        model.onIntent(EditorIntent.StartEditing(login.id))
        assertEquals(CalendarDate.fromEpochMillisUtc(1_234_567).formatDayMonthYear(), model.state.value.valueOf(EditorField.LAST_USED))
        model.set(EditorField.ROTATION_DAYS, "0")
        model.onIntent(EditorIntent.Save)
        assertEquals(EditorError.INVALID_ROTATION, model.state.value.errors[EditorField.ROTATION_DAYS])
        model.set(EditorField.ROTATION_DAYS, "90")
        model.onIntent(EditorIntent.Save)
        val saved = items(session).single { it.id == login.id }.payload as Login
        assertEquals(90, saved.rotationDays)
        assertEquals(1_234_567, saved.lastUsedAtMillis)

        model.onIntent(EditorIntent.StartEditing(login.id))
        model.set(EditorField.LAST_USED, "15.03.2026")
        model.onIntent(EditorIntent.Save)
        assertEquals(CalendarDate(2026, 3, 15).toEpochMillisUtc(), (items(session).single { it.id == login.id }.payload as Login).lastUsedAtMillis)
    }

    @Test
    fun `a server is saved with its port, key and payment date`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.SERVER))
        assertEquals(
            listOf(EditorField.TITLE, EditorField.HOST, EditorField.PORT, EditorField.USERNAME, EditorField.PASSWORD, EditorField.PRIVATE_KEY, EditorField.PASSPHRASE, EditorField.PROVIDER, EditorField.PROVIDER_URL, EditorField.NO_EXPIRY, EditorField.EXPIRES_ON, EditorField.RENEWAL_DAYS, EditorField.PRICE, EditorField.CURRENCY, EditorField.TAGS, EditorField.STATUS, EditorField.NOTES),
            model.state.value.fields,
        )
        model.set(EditorField.TITLE, "VPS")
        model.set(EditorField.HOST, " vps.example.test ")
        model.set(EditorField.PORT, "70000")
        model.onIntent(EditorIntent.Save)
        assertEquals(mapOf(EditorField.PORT to EditorError.INVALID_PORT), model.state.value.errors)
        model.set(EditorField.PORT, "2222")
        model.set(EditorField.USERNAME, "admin")
        model.set(EditorField.PASSWORD, "server pass")
        model.set(EditorField.PRIVATE_KEY, "-----BEGIN KEY-----\nabc\n-----END KEY-----")
        model.set(EditorField.PASSPHRASE, "key phrase")
        model.set(EditorField.PROVIDER_URL, " https://hosting.example.test/panel ")
        model.set(EditorField.EXPIRES_ON, "01.03.2027")
        model.onIntent(EditorIntent.Save)
        val server = items(session).single().payload as Server
        assertEquals("vps.example.test", server.host)
        assertEquals(2222, server.port)
        assertEquals("admin", server.username)
        assertEquals("-----BEGIN KEY-----\nabc\n-----END KEY-----", server.privateKey!!.read { it.concatToString() })
        assertEquals("key phrase", server.passphrase!!.read { it.concatToString() })
        assertEquals("https://hosting.example.test/panel", server.providerUrl)
        assertEquals("01.03.2027", dev.akkraizen.mnema.core.common.CalendarDate.fromEpochMillisUtc(server.paidUntilMillis!!).formatDayMonthYear())
    }

    @Test
    fun `a license is edited in place`() = runTest(dispatcher) {
        val session = session()
        val original = session.addItem(License("Editor", product = "Example Editor", email = "owner@example.test", key = Secret.fromText("AAAA-BBBB"), url = "https://editor.example.test"))
        val model = editor(session)
        model.onIntent(EditorIntent.StartEditing(original.id))
        assertEquals(ItemType.LICENSE, model.state.value.type)
        assertEquals("AAAA-BBBB", model.state.value.valueOf(EditorField.LICENSE_KEY))
        assertEquals("owner@example.test", model.state.value.valueOf(EditorField.EMAIL))
        assertEquals("https://editor.example.test", model.state.value.valueOf(EditorField.WEBSITE))
        model.set(EditorField.LICENSE_KEY, "CCCC-DDDD")
        model.set(EditorField.SELLER, "Example Store")
        model.set(EditorField.WEBSITE, " https://store.example.test/account ")
        model.onIntent(EditorIntent.Save)
        assertEquals(original.id, model.state.value.saved)
        val license = items(session).single().payload as License
        assertEquals("CCCC-DDDD", license.key!!.read { it.concatToString() })
        assertEquals("Example Store", license.seller)
        assertEquals("https://store.example.test/account", license.url)
        assertEquals("Example Editor", license.product)
    }

    @Test
    fun `an identity document is saved and edited in place`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.DOCUMENT))
        model.set(EditorField.TITLE, "Passport")
        model.set(EditorField.DOCUMENT_KIND, DocumentKind.INTERNATIONAL_PASSPORT.name)
        model.set(EditorField.DOCUMENT_NUMBER, "00 0000000")
        model.set(EditorField.FULL_NAME, " Owner Name ")
        model.set(EditorField.ISSUER, "Example Office")
        model.set(EditorField.ISSUED_ON, "10.12.2016")
        model.set(EditorField.EXPIRES_ON, "10.12.2026")
        model.onIntent(EditorIntent.Save)
        val saved = items(session).single()
        val document = saved.payload as IdentityDocument
        assertEquals(DocumentKind.INTERNATIONAL_PASSPORT, document.kind)
        assertEquals("00 0000000", document.number!!.read { it.concatToString() })
        assertEquals("Owner Name", document.holder)
        assertEquals("Example Office", document.issuer)
        assertEquals(CalendarDate(2016, 12, 10).toEpochMillisUtc(), document.issuedAtMillis)
        assertEquals(CalendarDate(2026, 12, 10).toEpochMillisUtc(), document.expiresAtMillis)

        model.onIntent(EditorIntent.StartEditing(saved.id))
        assertEquals(ItemType.DOCUMENT, model.state.value.type)
        assertEquals("10.12.2026", model.state.value.valueOf(EditorField.EXPIRES_ON))
        assertEquals(DocumentKind.INTERNATIONAL_PASSPORT.name, model.state.value.valueOf(EditorField.DOCUMENT_KIND))
        assertFalse(model.state.value.dirty)
        model.set(EditorField.NO_EXPIRY, EditorField.TOGGLED)
        model.onIntent(EditorIntent.Save)
        val updated = items(session).single().payload as IdentityDocument
        assertEquals(saved.id, items(session).single().id)
        assertTrue(updated.noExpiry)
        assertNull(updated.expiresAtMillis)
    }

    @Test
    fun `a document takes only full dates in order`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.DOCUMENT))
        model.set(EditorField.TITLE, "Licence")
        model.set(EditorField.EXPIRES_ON, "15.03")
        model.onIntent(EditorIntent.Save)
        assertEquals(EditorError.INVALID_DATE, model.state.value.errors[EditorField.EXPIRES_ON])
        model.set(EditorField.ISSUED_ON, "01.01.2030")
        model.set(EditorField.EXPIRES_ON, "01.01.2020")
        model.onIntent(EditorIntent.Save)
        assertEquals(EditorError.EXPIRES_BEFORE_ISSUE, model.state.value.errors[EditorField.EXPIRES_ON])
        assertTrue(items(session).isEmpty())
        model.set(EditorField.EXPIRES_ON, "01.01.2040")
        model.onIntent(EditorIntent.Save)
        assertEquals(DocumentKind.entries.first(), (items(session).single().payload as IdentityDocument).kind)
    }

    @Test
    fun `a login turned into a server keeps its credentials`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.TITLE, "Box")
        model.set(EditorField.USERNAME, "root")
        model.set(EditorField.PASSWORD, "pw")
        model.set(EditorField.URLS, "https://box.example.test")
        model.onIntent(EditorIntent.ChangeType(ItemType.SERVER))
        assertEquals(mapOf(EditorField.TITLE to "Box", EditorField.USERNAME to "root", EditorField.PASSWORD to "pw"), model.state.value.values)
    }

    @Test
    fun `a card keeps digits only and stores the expiry from one field`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.CARD))
        model.set(EditorField.TITLE, "Card")
        model.set(EditorField.CARD_NUMBER, "4111 1111-1111 1112")
        assertEquals("4111111111111112", model.state.value.valueOf(EditorField.CARD_NUMBER))
        assertEquals(CardBrand.VISA, model.state.value.cardBrand)
        assertTrue(model.state.value.cardChecksumFailed)
        model.set(EditorField.CARD_NUMBER, "4111111111111111")
        assertFalse(model.state.value.cardChecksumFailed)
        model.set(EditorField.CARD_EXPIRY, "03/31")
        model.onIntent(EditorIntent.Save)
        val card = items(session).single().payload as Card
        assertEquals(3, card.expiryMonth)
        assertEquals(2031, card.expiryYear)
        model.onIntent(EditorIntent.StartEditing(items(session).single().id))
        assertEquals("0331", model.state.value.valueOf(EditorField.CARD_EXPIRY))
        assertFalse(model.state.value.dirty)
    }

    @Test
    fun `a pasted server address fills host, port and user`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.SERVER))
        model.set(EditorField.HOST, "ssh://admin@vps.example.test:2222")
        val values = model.state.value.values
        assertEquals("vps.example.test", values[EditorField.HOST])
        assertEquals("2222", values[EditorField.PORT])
        assertEquals("admin", values[EditorField.USERNAME])
        assertEquals("vps.example.test", values[EditorField.TITLE])
    }

    @Test
    fun `typing an address one key at a time is left alone`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.SERVER))
        "a.test:2".forEachIndexed { index, _ -> model.set(EditorField.HOST, "a.test:2".take(index + 1)) }
        assertEquals("a.test:2", model.state.value.valueOf(EditorField.HOST))
        assertEquals("", model.state.value.valueOf(EditorField.PORT))
    }

    @Test
    fun `the title follows the url until the owner types one`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.set(EditorField.URLS, "https://www.example.test/login")
        assertEquals("example.test", model.state.value.valueOf(EditorField.TITLE))
        model.set(EditorField.URLS, "https://forum.example.test")
        assertEquals("forum.example.test", model.state.value.valueOf(EditorField.TITLE))
        model.set(EditorField.TITLE, "My forum")
        model.set(EditorField.URLS, "https://other.example.test")
        assertEquals("My forum", model.state.value.valueOf(EditorField.TITLE))
    }

    @Test
    fun `a renewal period without a date sets the date from today`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.PHONE))
        model.set(EditorField.TITLE, "Rent")
        model.set(EditorField.NUMBER, "+10000000001")
        model.set(EditorField.RENEWAL_DAYS, "0")
        model.onIntent(EditorIntent.Save)
        assertEquals(mapOf(EditorField.RENEWAL_DAYS to EditorError.INVALID_RENEWAL), model.state.value.errors)
        model.set(EditorField.RENEWAL_DAYS, "30 дней")
        assertEquals("30", model.state.value.valueOf(EditorField.RENEWAL_DAYS))
        model.onIntent(EditorIntent.Save)
        val phone = items(session).single().payload as PhoneNumber
        assertEquals(30, phone.renewalDays)
        assertEquals(CalendarDate.fromEpochMillisUtc(time.nowMillis).plusDays(30), CalendarDate.fromEpochMillisUtc(phone.expiresAtMillis!!))
    }

    @Test
    fun `dates are picked or moved by whole months`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.LICENSE))
        model.onIntent(EditorIntent.PickDate(EditorField.EXPIRES_ON, CalendarDate(2027, 1, 31).toEpochMillisUtc()))
        assertEquals("31.01.2027", model.state.value.valueOf(EditorField.EXPIRES_ON))
        model.onIntent(EditorIntent.ExtendDate(EditorField.EXPIRES_ON, 1))
        assertEquals("28.02.2027", model.state.value.valueOf(EditorField.EXPIRES_ON))
        model.set(EditorField.EXPIRES_ON, "")
        model.onIntent(EditorIntent.ExtendDate(EditorField.EXPIRES_ON, 12))
        assertEquals(CalendarDate.fromEpochMillisUtc(time.nowMillis).plusMonths(12).formatDayMonthYear(), model.state.value.valueOf(EditorField.EXPIRES_ON))
    }

    @Test
    fun `password feedback rates strength and spots reuse`() = runTest(dispatcher) {
        val session = session()
        session.addItem(Server("VPS", password = Secret.fromText("shared-Secret-42!")))
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        assertNull(model.state.value.password)
        model.set(EditorField.PASSWORD, "123456")
        assertEquals(PasswordStrengthLevel.WEAK, model.state.value.password!!.strength)
        assertFalse(model.state.value.password!!.reused)
        model.set(EditorField.PASSWORD, "shared-Secret-42!")
        assertTrue(model.state.value.password!!.reused)
        model.onIntent(EditorIntent.GeneratePassword)
        assertFalse(model.state.value.password!!.reused)
        assertTrue(model.state.value.password!!.strength >= PasswordStrengthLevel.STRONG)
    }

    @Test
    fun `an item is not reused against itself`() = runTest(dispatcher) {
        val session = session()
        val saved = session.addItem(Login("Mail", password = Secret.fromText("only-here-Password-1")))
        val model = editor(session)
        model.onIntent(EditorIntent.StartEditing(saved.id))
        assertFalse(model.state.value.password!!.reused)
    }

    @Test
    fun `focused fields offer values from other items`() = runTest(dispatcher) {
        val session = session()
        session.addItem(Login("Site", username = "owner@example.test"))
        session.addItem(EmailAddress("Mail", "owner@example.test"))
        session.addItem(Server("VPS", username = "admin"))
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.onIntent(EditorIntent.Focus(EditorField.USERNAME))
        assertEquals(listOf("admin", "owner@example.test"), model.state.value.suggestions.map { (it as EditorSuggestion.Text).value })
        model.set(EditorField.USERNAME, "own")
        assertEquals(listOf(EditorSuggestion.Text("owner@example.test", "Mail")), model.state.value.suggestions)
        model.onIntent(EditorIntent.PickSuggestion(EditorField.USERNAME, model.state.value.suggestions.single()))
        assertEquals("owner@example.test", model.state.value.valueOf(EditorField.USERNAME))
        model.onIntent(EditorIntent.Focus(EditorField.PASSWORD))
        assertEquals(emptyList(), model.state.value.suggestions)
    }

    @Test
    fun `a login takes the password of its mailbox`() = runTest(dispatcher) {
        val session = session()
        val mailbox = session.addItem(EmailAddress("Mail", "owner@example.test", provider = "Example Mail", password = Secret.fromText("mailbox-Password-1")))
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        model.onIntent(EditorIntent.Focus(EditorField.EMAIL))
        assertEquals(listOf(EditorSuggestion.Text("owner@example.test", "Example Mail")), model.state.value.suggestions)
        model.onIntent(EditorIntent.PickSuggestion(EditorField.EMAIL, model.state.value.suggestions.single()))
        model.onIntent(EditorIntent.Focus(EditorField.PASSWORD))
        val offer = EditorSuggestion.MailboxPassword(mailbox.id, "owner@example.test")
        assertEquals(listOf<EditorSuggestion>(offer), model.state.value.suggestions)
        model.onIntent(EditorIntent.PickSuggestion(EditorField.PASSWORD, offer))
        assertEquals("mailbox-Password-1", model.state.value.valueOf(EditorField.PASSWORD))
        assertTrue(model.state.value.password!!.reused)
        assertEquals(emptyList(), model.state.value.suggestions)
    }

    @Test
    fun `unsaved changes are noticed`() = runTest(dispatcher) {
        val session = session()
        val saved = session.addItem(Login("Mail", username = "owner"))
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        assertFalse(model.state.value.dirty)
        model.set(EditorField.TITLE, "x")
        assertTrue(model.state.value.dirty)
        model.set(EditorField.TITLE, "")
        assertFalse(model.state.value.dirty)
        model.onIntent(EditorIntent.StartEditing(saved.id))
        assertFalse(model.state.value.dirty)
        model.set(EditorField.USERNAME, "other")
        assertTrue(model.state.value.dirty)
    }

    @Test
    fun `a date without a year is saved as a yearly date`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.LICENSE))
        model.set(EditorField.TITLE, "Domain")
        model.set(EditorField.RENEWAL_DAYS, "30")
        model.set(EditorField.EXPIRES_ON, "15.03")
        model.onIntent(EditorIntent.ExtendDate(EditorField.EXPIRES_ON, 1))
        assertEquals("15.04", model.state.value.valueOf(EditorField.EXPIRES_ON))
        model.onIntent(EditorIntent.ExtendDate(EditorField.EXPIRES_ON, -2))
        assertEquals("15.02", model.state.value.valueOf(EditorField.EXPIRES_ON))
        model.onIntent(EditorIntent.Save)
        val saved = items(session).single()
        val license = saved.payload as License
        assertEquals(YearlyDate(2, 15), license.yearly)
        assertNull(license.expiresAtMillis)
        model.onIntent(EditorIntent.StartEditing(saved.id))
        assertEquals("15.02", model.state.value.valueOf(EditorField.EXPIRES_ON))
        assertFalse(model.state.value.dirty)
    }

    @Test
    fun `a bare day is saved as a monthly date`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.SERVER))
        model.set(EditorField.TITLE, "Hosting")
        model.set(EditorField.EXPIRES_ON, "15")
        model.onIntent(EditorIntent.ExtendDate(EditorField.EXPIRES_ON, 1))
        assertEquals("15", model.state.value.valueOf(EditorField.EXPIRES_ON))
        model.onIntent(EditorIntent.Save)
        assertEquals(emptyMap(), model.state.value.errors)
        val saved = items(session).single()
        val server = saved.payload as Server
        assertEquals(MonthlyDate(15), server.monthly)
        assertNull(server.paidUntilMillis)
        assertNull(server.yearly)
        model.onIntent(EditorIntent.StartEditing(saved.id))
        assertEquals("15", model.state.value.valueOf(EditorField.EXPIRES_ON))
        assertFalse(model.state.value.dirty)
        model.set(EditorField.EXPIRES_ON, "32")
        model.onIntent(EditorIntent.Save)
        assertEquals(EditorError.INVALID_DATE, model.state.value.errors[EditorField.EXPIRES_ON])
    }

    @Test
    fun `a term without expiry hides and drops the date and the period`() = runTest(dispatcher) {
        val session = session()
        val model = editor(session)
        model.onIntent(EditorIntent.StartNew(ItemType.SERVER))
        model.set(EditorField.TITLE, "Free tier")
        model.set(EditorField.EXPIRES_ON, "not a date")
        model.set(EditorField.RENEWAL_DAYS, "30")
        model.set(EditorField.NO_EXPIRY, EditorField.TOGGLED)
        val terms = model.state.value.sections.first { it.first == EditorSection.TERMS }.second
        assertEquals(listOf(EditorField.NO_EXPIRY, EditorField.PRICE, EditorField.CURRENCY), terms)
        model.onIntent(EditorIntent.Save)
        assertEquals(emptyMap(), model.state.value.errors)
        val saved = items(session).single()
        val server = saved.payload as Server
        assertTrue(server.noExpiry)
        assertNull(server.paidUntilMillis)
        assertNull(server.renewalDays)
        model.onIntent(EditorIntent.StartEditing(saved.id))
        assertEquals(EditorField.TOGGLED, model.state.value.valueOf(EditorField.NO_EXPIRY))
        assertEquals("", model.state.value.valueOf(EditorField.EXPIRES_ON))
    }

    @Test
    fun `an unreadable date is still an error`() = runTest(dispatcher) {
        val model = editor(session())
        model.onIntent(EditorIntent.StartNew(ItemType.LICENSE))
        model.set(EditorField.TITLE, "Editor")
        model.set(EditorField.EXPIRES_ON, "31.04")
        model.onIntent(EditorIntent.Save)
        assertEquals(mapOf(EditorField.EXPIRES_ON to EditorError.INVALID_DATE), model.state.value.errors)
    }

    private inner class Documents : WorkflowDocuments {
        private val map = linkedMapOf<RecordId, ByteArray>()

        override suspend fun all(): Map<RecordId, ByteArray> = map.mapValues { it.value.copyOf() }

        override suspend fun save(id: RecordId?, content: ByteArray): RecordId = (id ?: RecordId.random(crypto)).also { map[it] = content.copyOf() }

        override suspend fun delete(id: RecordId) {
            map.remove(id)
        }
    }

    private class AliasGateway(var refuse: Boolean = false) : EmailAliasGateway {
        override suspend fun verify(service: EmailAliasService, apiKey: SecretChars) = Unit

        override suspend fun create(service: EmailAliasService, apiKey: SecretChars, domain: String): String {
            if (refuse) throw EmailAliasException.Refused()
            return "fresh.alias@aliases.example"
        }
    }

    @Test
    fun `a generated alias fills the username of a new login`() = runTest(dispatcher) {
        val session = session()
        val gateway = AliasGateway()
        val aliases = EmailAliases(Documents(), gateway)
        val model = EditorViewModel(session, InMemoryGraphStorage(), PasswordGenerator(crypto), TotpGenerator(crypto), time, aliases)
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        assertFalse(model.state.value.aliasAvailable)
        aliases.configure(EmailAliasService.SIMPLE_LOGIN, SecretChars.copyOf("key".toCharArray()), "")
        model.onIntent(EditorIntent.StartNew(ItemType.LOGIN))
        assertTrue(model.state.value.aliasAvailable)
        model.onIntent(EditorIntent.GenerateAlias)
        assertEquals("fresh.alias@aliases.example", model.state.value.valueOf(EditorField.USERNAME))
        assertNull(model.state.value.aliasError)
        gateway.refuse = true
        model.onIntent(EditorIntent.GenerateAlias)
        assertEquals(AliasError.REFUSED, model.state.value.aliasError)
        assertFalse(model.state.value.aliasBusy)
    }
}
