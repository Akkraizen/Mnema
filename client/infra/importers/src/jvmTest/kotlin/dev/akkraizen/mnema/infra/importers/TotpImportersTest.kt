package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.TotpAlgorithm
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportFormat
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TotpImportersTest {
    private val importer = MnemaImporter()
    private val rawSecret = byteArrayOf(0x48, 0x65, 0x6c, 0x6c, 0x6f, 0x21, 0xde.toByte(), 0xad.toByte(), 0xbe.toByte(), 0xef.toByte())
    private val base32Secret = "JBSWY3DPEHPK3PXP"

    private fun ByteArrayOutputStream.varint(value: Long) {
        var rest = value
        while (rest >= 0x80) {
            write(((rest and 0x7F) or 0x80).toInt())
            rest = rest ushr 7
        }
        write(rest.toInt())
    }

    private fun ByteArrayOutputStream.field(number: Int, value: Long) {
        varint((number shl 3).toLong())
        varint(value)
    }

    private fun ByteArrayOutputStream.field(number: Int, bytes: ByteArray) {
        varint(((number shl 3) or 2).toLong())
        varint(bytes.size.toLong())
        write(bytes)
    }

    private fun account(name: String, issuer: String, algorithm: Long, digits: Long, type: Long): ByteArray = ByteArrayOutputStream().apply {
        field(1, rawSecret)
        field(2, name.encodeToByteArray())
        field(3, issuer.encodeToByteArray())
        field(4, algorithm)
        field(5, digits)
        field(6, type)
        field(7, 0)
    }.toByteArray()

    private fun migrationLink(vararg accounts: ByteArray): String {
        val payload = ByteArrayOutputStream().apply {
            accounts.forEach { field(1, it) }
            field(2, 1)
            field(3, 1)
            field(4, 0)
            field(5, 12345)
        }.toByteArray()
        return "otpauth-migration://offline?data=" + URLEncoder.encode(Base64.getEncoder().encodeToString(payload), Charsets.UTF_8)
    }

    private fun logins(format: ImportFormat, text: String) = importer.parse(format, text.encodeToByteArray()).let { result ->
        result.items.map { it.payload as Login } to result.skipped
    }

    @Test
    fun `google authenticator migration links become logins with their codes`() {
        val text = listOf(
            migrationLink(
                account("owner@example.test", "Example", 1, 1, 2),
                account("Forum:nick", "Forum", 2, 2, 2),
                account("counter", "Bank", 1, 1, 1),
            ),
            "",
            "otpauth://totp/Shop:me?secret=$base32Secret&issuer=Shop",
        ).joinToString("\n")
        val (logins, skipped) = logins(ImportFormat.GOOGLE_AUTHENTICATOR, text)
        assertEquals(1, skipped)
        assertEquals(listOf("Example", "Forum", "Shop"), logins.map { it.title })
        assertEquals(listOf("owner@example.test", "nick", "me"), logins.map { it.username })
        assertEquals(base32Secret, logins[0].totp!!.secret.read { it.concatToString() })
        assertEquals(TotpAlgorithm.SHA256, logins[1].totp!!.algorithm)
        assertEquals(8, logins[1].totp!!.digits)
        assertFailsWith<ImportException.Unreadable> { logins(ImportFormat.GOOGLE_AUTHENTICATOR, "no links here") }
        assertFailsWith<ImportException.Unreadable> { logins(ImportFormat.GOOGLE_AUTHENTICATOR, "otpauth-migration://offline?data=CgoK") }
    }

    @Test
    fun `aegis plain exports bring totp entries with their groups and refuse encrypted ones`() {
        val plain = """
            {"version":1,"header":{"slots":null,"params":null},"db":{"version":3,"entries":[
              {"type":"totp","uuid":"1","name":"owner@example.test","issuer":"Example","note":"main","groups":["g1"],
               "info":{"secret":"$base32Secret","algo":"SHA512","digits":6,"period":60}},
              {"type":"hotp","uuid":"2","name":"x","issuer":"Bank","info":{"secret":"$base32Secret","algo":"SHA1","digits":6,"counter":1}},
              {"type":"totp","uuid":"3","name":"bad","issuer":"Broken","info":{"secret":"not base32!","algo":"SHA1","digits":6,"period":30}}
            ],"groups":[{"uuid":"g1","name":"Work"}]}}
        """.trimIndent()
        val result = importer.parse(ImportFormat.AEGIS_JSON, plain.encodeToByteArray())
        assertEquals(2, result.skipped)
        val item = result.items.single()
        val login = item.payload as Login
        assertEquals("Example", login.title)
        assertEquals(TotpAlgorithm.SHA512, login.totp!!.algorithm)
        assertEquals(60, login.totp!!.periodSeconds)
        assertEquals("main", login.notes!!.read { it.concatToString() })
        assertEquals(listOf("Work"), item.tags)
        val encrypted = """{"version":1,"header":{"slots":[{"type":1}],"params":{"nonce":"00"}},"db":"c2VjcmV0"}"""
        assertFailsWith<ImportException.Encrypted> { importer.parse(ImportFormat.AEGIS_JSON, encrypted.encodeToByteArray()) }
    }

    @Test
    fun `2fas backups bring totp services and refuse password protected ones`() {
        val plain = """
            {"schemaVersion":4,"groups":[{"id":"g","name":"Personal"}],"services":[
              {"name":"Example","secret":"$base32Secret","groupId":"g","otp":{"account":"owner@example.test","issuer":"Example","digits":6,"period":30,"algorithm":"SHA1","tokenType":"TOTP"}},
              {"name":"Steam","secret":"$base32Secret","otp":{"tokenType":"STEAM"}},
              {"name":"Plain","secret":"$base32Secret"}
            ]}
        """.trimIndent()
        val result = importer.parse(ImportFormat.TWOFAS_JSON, plain.encodeToByteArray())
        assertEquals(1, result.skipped)
        val logins = result.items.map { it.payload as Login }
        assertEquals(listOf("Example", "Plain"), logins.map { it.title })
        assertEquals("owner@example.test", logins[0].username)
        assertEquals(listOf("Personal"), result.items[0].tags)
        val encrypted = """{"schemaVersion":4,"services":[],"servicesEncrypted":"abc:def:ghi"}"""
        assertFailsWith<ImportException.Encrypted> { importer.parse(ImportFormat.TWOFAS_JSON, encrypted.encodeToByteArray()) }
    }
}
