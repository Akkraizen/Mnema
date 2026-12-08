package dev.akkraizen.mnema.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ItemCodecTest {
    private val id = ItemId.parse("6f1c2a3b-4d5e-4f60-8a7b-9c0d1e2f3a4b")

    private val fixtureLogin = Item(
        id = id,
        payload = Login(
            title = "Example mail",
            username = "owner@example.test",
            password = Secret.fromText("generated-Password-1"),
            urls = listOf("https://mail.example.test"),
            totp = Totp(Secret.fromText("JBSWY3DPEHPK3PXP")),
            notes = Secret.fromText("пароль от почты"),
        ),
        createdAtMillis = 1_700_000_000_000,
        updatedAtMillis = 1_700_000_100_000,
    )

    private val samples: List<ItemPayload> = listOf(
        fixtureLogin.payload,
        Login(title = "Bare login"),
        Login(title = "Contact login", email = "owner@example.test", phone = "+10000000002"),
        Login(
            title = "Protected login",
            twoFactor = setOf(TwoFactorMethod.SECURITY_KEY, TwoFactorMethod.APP_PROMPT, TwoFactorMethod.BACKUP_CODES),
            recoveryHints = listOf(
                RecoveryHint(RecoveryHintKind.SECURITY_QUESTION, Secret.fromText("first pet — generated answer")),
                RecoveryHint(RecoveryHintKind.TRUSTED_CONTACT, Secret.fromText("sibling")),
            ),
        ),
        Card("Card", "Owner Name", Secret.fromText("4111111111111111"), 12, 2030, Secret.fromText("123"), null),
        SecureNote("Note", Secret.fromText("multi\nline 🔐 text")),
        Identity("Me", fullName = "Owner Name", email = "owner@example.test", phone = "+10000000000", address = "Somewhere 1"),
        PhoneNumber("Virtual number", "+10000000001", provider = "manual", expiresAtMillis = 1_800_000_000_000),
        EmailAddress("Mailbox", "owner@example.test", provider = "example"),
        Login(
            title = "Changed login",
            password = Secret.fromText("third"),
            passwordHistory = listOf(PasswordHistoryEntry(Secret.fromText("second"), 1_700_000_200_000), PasswordHistoryEntry(Secret.fromText("first"), 1_700_000_100_000)),
        ),
        RecoveryCodes("Codes", listOf(Secret.fromText("aaaa-bbbb"), Secret.fromText("cccc-dddd")), Secret.fromText("printed copy at home")),
        Server(
            "VPS",
            host = "vps.example.test",
            port = 2222,
            username = "admin",
            password = Secret.fromText("server-password"),
            privateKey = Secret.fromText("-----BEGIN KEY-----\nline\n-----END KEY-----"),
            provider = "Example Hosting",
            paidUntilMillis = 1_800_000_000_000,
            renewalDays = 30,
            notes = Secret.fromText("root login disabled"),
            passphrase = Secret.fromText("key passphrase"),
            providerUrl = "https://hosting.example.test",
        ),
        Server("Bare server"),
        License(
            "Editor",
            product = "Example Editor 3",
            licensee = "Owner Name",
            email = "owner@example.test",
            key = Secret.fromText("AAAA-BBBB-CCCC"),
            seller = "Example Store",
            expiresAtMillis = 1_900_000_000_000,
            url = "https://editor.example.test",
        ),
        License("Bare license"),
        License("Perpetual", key = Secret.fromText("AAAA"), noExpiry = true),
        Server("Yearly domain", yearly = YearlyDate(2, 29), renewalDays = 365),
        PhoneNumber("Yearly SIM", "+10000000002", yearly = YearlyDate(3, 15)),
        IdentityDocument(
            "Passport",
            kind = DocumentKind.PASSPORT,
            number = Secret.fromText("00 00 000000"),
            holder = "Owner Name",
            issuer = "Example Office",
            issuedAtMillis = 1_500_000_000_000,
            expiresAtMillis = 1_900_000_000_000,
            notes = Secret.fromText("scan attached"),
        ),
        IdentityDocument("Bare document"),
        IdentityDocument("ID card", kind = DocumentKind.ID_CARD, noExpiry = true),
        Login("Tracked login", lastUsedAtMillis = 1_700_000_300_000, rotationDays = 90),
        EmailAddress("Tracked mailbox", "owner@example.test", lastUsedAtMillis = 1_700_000_300_000, rotationDays = 180),
        PhoneNumber("Paid number", "+10000000003", expiresAtMillis = 1_800_000_000_000, renewalDays = 30, price = Price(35_000, "RUB")),
        Server("Paid server", monthly = MonthlyDate(5), price = Price(599, "USD")),
        License("Paid license", yearly = YearlyDate(1, 10), price = Price(4_900, "EUR")),
    )

    @Test
    fun `every item type round trips`() {
        for (payload in samples) {
            val item = Item(id, payload, 1, 2)
            assertEquals(item, ItemCodec.decode(id, ItemCodec.encode(item)), payload.title)
        }
    }

    @Test
    fun `version 1 encoding is stable`() {
        val encoded = ItemCodec.encode(fixtureLogin)
        val actualHex = encoded.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
        assertEquals(GOLDEN_LOGIN_V1, actualHex)
        assertEquals(fixtureLogin, ItemCodec.decode(id, hexToBytes(GOLDEN_LOGIN_V1)))
    }

    @Test
    fun `secret fields are stored as byte strings, not text strings`() {
        val encoded = ItemCodec.encode(Item(id, SecureNote("t", Secret.fromText("abc")), 0, 0))
        val byteStringHeaderForThreeBytes = 0x43.toByte()
        val textStringHeaderForThreeBytes = 0x63.toByte()
        val secretBytes = "abc".encodeToByteArray()
        val index = (0..encoded.size - 4).first { offset -> (0 until 3).all { encoded[offset + 1 + it] == secretBytes[it] } }
        assertEquals(byteStringHeaderForThreeBytes, encoded[index])
        assertTrue(encoded[index] != textStringHeaderForThreeBytes)
    }

    @Test
    fun `garbage is reported without details`() {
        val error = assertFailsWith<MalformedItemException> { ItemCodec.decode(id, byteArrayOf(1, 2, 3)) }
        assertFalse(error.message.orEmpty().contains("0x"))
    }

    @Test
    fun `wiping an item wipes every secret`() {
        val item = ItemCodec.decode(id, ItemCodec.encode(fixtureLogin))
        item.wipe()
        assertTrue(item.payload.secrets().all { it.isWiped })
        assertEquals(3, item.payload.secrets().size)
    }

    @Test
    fun `trash, favorite and tags round trip and tags are normalized`() {
        val marked = fixtureLogin.copy(deletedAtMillis = 1_700_000_200_000, favorite = true, tags = listOf("work", "Banks"))
        val decoded = ItemCodec.decode(id, ItemCodec.encode(marked))
        assertEquals(1_700_000_200_000, decoded.deletedAtMillis)
        assertTrue(decoded.favorite)
        assertEquals(listOf("Banks", "work"), decoded.tags)
        assertTrue(decoded.matches("banks"))
        assertEquals(listOf("Banks", "personal mail", "work"), ItemTags.parse(" work, Banks;work ,\n personal   mail,, WORK "))
        assertEquals(ItemTags.MAX_LENGTH, ItemTags.normalize(listOf("x".repeat(100))).single().length)
        assertEquals(ItemTags.MAX_TAGS, ItemTags.normalize((1..50).map { "tag$it" }).size)
        assertEquals("a, b", ItemTags.format(listOf("a", "b")))
    }

    @Test
    fun `status round trips and an active item encodes without it`() {
        val closed = fixtureLogin.copy(status = ItemStatus.CLOSED)
        assertEquals(ItemStatus.CLOSED, ItemCodec.decode(id, ItemCodec.encode(closed)).status)
        assertEquals(ItemStatus.ARCHIVED, ItemCodec.decode(id, ItemCodec.encode(fixtureLogin.copy(status = ItemStatus.ARCHIVED))).status)
        assertTrue(ItemCodec.encode(fixtureLogin).contentEquals(ItemCodec.encode(fixtureLogin.copy(status = ItemStatus.ACTIVE))))
        assertFalse(ItemCodec.encode(fixtureLogin).contentEquals(ItemCodec.encode(closed)))
        assertEquals(ItemStatus.ACTIVE, ItemCodec.decode(id, ItemCodec.encode(fixtureLogin)).status)
    }

    @Test
    fun `status words are recognized in russian and english`() {
        assertEquals(ItemStatus.ACTIVE, ItemStatus.parse("ДЕЙСТВИТЕЛЬНА"))
        assertEquals(ItemStatus.ACTIVE, ItemStatus.parse(" active "))
        assertEquals(ItemStatus.ARCHIVED, ItemStatus.parse("В  архиве"))
        assertEquals(ItemStatus.CLOSED, ItemStatus.parse("Недействительна"))
        assertEquals(ItemStatus.CLOSED, ItemStatus.parse("CLOSED"))
        assertNull(ItemStatus.parse("на проверке"))
        assertNull(ItemStatus.parse("  "))
    }

    @Test
    fun `search matches non secret fields only`() {
        assertTrue(fixtureLogin.matches("example MAIL"))
        assertTrue(fixtureLogin.matches("mail.example"))
        assertFalse(fixtureLogin.matches("generated-Password"))
        assertFalse(fixtureLogin.matches("почты"))
    }

    @Test
    fun `secrets never print`() {
        assertFalse(fixtureLogin.toString().contains("generated-Password-1"))
        assertTrue(fixtureLogin.toString().contains("Secret(***)"))
    }

    private fun hexToBytes(hex: String): ByteArray = ByteArray(hex.length / 2) { hex.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

    private companion object {
        const val GOLDEN_LOGIN_V1 =
            "bf6776657273696f6e01677061796c6f61649f656c6f67696ebf657469746c656c4578616d706c65206d61696c68757365726e616d65726f776e657240657861" +
            "6d706c652e746573746870617373776f72645467656e6572617465642d50617373776f72642d316475726c739f781968747470733a2f2f6d61696c2e6578616d" +
            "706c652e74657374ff64746f7470bf66736563726574504a425357593344504548504b33505850ff656e6f746573581cd0bfd0b0d180d0bed0bbd18c20d0bed1" +
            "8220d0bfd0bed187d182d18bffff6f6372656174656441744d696c6c69731b0000018bcfe568006f7570646174656441744d696c6c69731b0000018bcfe6eea0ff"
    }

    @Test
    fun `server and license secrets are wiped and kept out of search`() {
        val server = Server("VPS", host = "vps.example.test", username = "admin", password = Secret.fromText("pw"), privateKey = Secret.fromText("key"), notes = Secret.fromText("n"), passphrase = Secret.fromText("phrase"))
        val license = License("Editor", product = "Example Editor", key = Secret.fromText("AAAA-BBBB"), notes = Secret.fromText("n"), url = "https://store.example.test")
        assertTrue(Item(id, server, 0, 0).matches("vps.example"))
        assertFalse(Item(id, server, 0, 0).matches("key"))
        assertFalse(Item(id, server, 0, 0).matches("phrase"))
        assertTrue(Item(id, license, 0, 0).matches("example editor"))
        assertTrue(Item(id, license, 0, 0).matches("store.example"))
        assertFalse(Item(id, license, 0, 0).matches("AAAA"))
        assertFalse(license.toString().contains("AAAA-BBBB"))
        server.wipe()
        license.wipe()
        assertEquals(4, server.secrets().size)
        assertEquals(2, license.secrets().size)
        assertTrue((server.secrets() + license.secrets()).all { it.isWiped })
    }

    @Test
    fun `document number and notes are secret, wiped and kept out of search`() {
        val document = IdentityDocument("Passport", kind = DocumentKind.PASSPORT, number = Secret.fromText("1234 567890"), holder = "Owner Name", issuer = "Example Office", notes = Secret.fromText("n"))
        assertTrue(Item(id, document, 0, 0).matches("owner name"))
        assertTrue(Item(id, document, 0, 0).matches("example office"))
        assertFalse(Item(id, document, 0, 0).matches("567890"))
        assertFalse(document.toString().contains("567890"))
        document.wipe()
        assertEquals(2, document.secrets().size)
        assertTrue(document.secrets().all { it.isWiped })
    }

    @Test
    fun `document dates are validated`() {
        assertFailsWith<IllegalArgumentException> { IdentityDocument("D", noExpiry = true, expiresAtMillis = 1) }
        assertFailsWith<IllegalArgumentException> { IdentityDocument("D", issuedAtMillis = 2, expiresAtMillis = 1) }
        assertEquals(1L, IdentityDocument("D", issuedAtMillis = 1, expiresAtMillis = 1).expiresAtMillis)
    }

    @Test
    fun `a document payload is tagged as document`() {
        val encoded = ItemCodec.encode(Item(id, IdentityDocument("D", kind = DocumentKind.VISA), 0, 0))
        val text = encoded.decodeToString()
        assertTrue(text.contains("document"))
        assertTrue(text.contains("VISA"))
    }

    @Test
    fun `a server port must be valid`() {
        assertFailsWith<IllegalArgumentException> { Server("VPS", port = 0) }
        assertFailsWith<IllegalArgumentException> { Server("VPS", port = 65_536) }
        assertEquals(65_535, Server("VPS", port = 65_535).port)
        assertFailsWith<IllegalArgumentException> { Server("VPS", renewalDays = 0) }
        assertFailsWith<IllegalArgumentException> { License("Editor", renewalDays = 3651) }
        assertEquals(365, PhoneNumber("Rent", "+10000000001", renewalDays = 365).renewalDays)
    }

    @Test
    fun `terms without expiry or year are validated`() {
        assertFailsWith<IllegalArgumentException> { License("L", noExpiry = true, expiresAtMillis = 1) }
        assertFailsWith<IllegalArgumentException> { Server("S", noExpiry = true, yearly = YearlyDate(1, 1)) }
        assertFailsWith<IllegalArgumentException> { PhoneNumber("P", "1", noExpiry = true, renewalDays = 30) }
        assertFailsWith<IllegalArgumentException> { License("L", yearly = YearlyDate(1, 1), expiresAtMillis = 1) }
        assertFailsWith<IllegalArgumentException> { YearlyDate(2, 30) }
        assertFailsWith<IllegalArgumentException> { YearlyDate(13, 1) }
    }
}
