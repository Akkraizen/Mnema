package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.generator.OtpAuthUri
import dev.akkraizen.mnema.core.model.TotpAlgorithm
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportResult
import dev.akkraizen.mnema.core.vault.ImportedItem
import kotlin.io.encoding.Base64

internal object GoogleAuthenticatorImporter {
    private const val MIGRATION_PREFIX = "otpauth-migration://offline?"
    private const val OTP_PARAMETERS = 1
    private const val SECRET = 1
    private const val NAME = 2
    private const val ISSUER = 3
    private const val ALGORITHM = 4
    private const val DIGITS = 5
    private const val TYPE = 6
    private const val TYPE_TOTP = 2L
    private const val DIGITS_EIGHT = 2L
    private val base64 = Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

    fun parse(text: String): ImportResult {
        val lines = text.lineSequence().map(String::trim).filter { it.isNotEmpty() }.toList()
        val links = lines.filter { it.startsWith(MIGRATION_PREFIX, ignoreCase = true) || OtpAuthUri.looksLikeOtpAuth(it) }
        if (links.isEmpty()) throw ImportException.Unreadable()
        val items = mutableListOf<ImportedItem>()
        var skipped = 0
        for (link in links) {
            if (OtpAuthUri.looksLikeOtpAuth(link)) {
                val parsed = try {
                    OtpAuthUri.parse(link)
                } catch (error: Exception) {
                    null
                }
                if (parsed == null) skipped++ else items += TotpEntries.item(parsed.issuer, parsed.account, parsed.totp)
                continue
            }
            val payload = payloadOf(link) ?: throw ImportException.Unreadable()
            try {
                val (accounts, unusable) = accountsIn(payload)
                items += accounts
                skipped += unusable
            } catch (error: ProtobufReader.MalformedProtobuf) {
                throw ImportException.Unreadable()
            } finally {
                payload.fill(0)
            }
        }
        return ImportResult(items, skipped)
    }

    private fun payloadOf(link: String): ByteArray? {
        val data = link.substring(MIGRATION_PREFIX.length).split('&')
            .firstOrNull { it.startsWith("data=") }?.substringAfter('=') ?: return null
        val decoded = percentDecode(data)
        return try {
            base64.decode(decoded)
        } catch (error: IllegalArgumentException) {
            null
        }
    }

    private fun accountsIn(payload: ByteArray): Pair<List<ImportedItem>, Int> {
        val reader = ProtobufReader(payload)
        val items = mutableListOf<ImportedItem>()
        var skipped = 0
        while (!reader.exhausted) {
            val (field, wire) = reader.tag()
            if (field == OTP_PARAMETERS && wire == ProtobufReader.LENGTH_DELIMITED) {
                val entry = reader.lengthDelimited()
                try {
                    val item = account(entry)
                    if (item == null) skipped++ else items += item
                } finally {
                    entry.fill(0)
                }
            } else {
                reader.skip(wire)
            }
        }
        return items to skipped
    }

    private fun account(entry: ByteArray): ImportedItem? {
        val reader = ProtobufReader(entry)
        var secret: ByteArray? = null
        var name = ""
        var issuer = ""
        var algorithm = 0L
        var digits = 0L
        var type = TYPE_TOTP
        try {
            while (!reader.exhausted) {
                val (field, wire) = reader.tag()
                when {
                    field == SECRET && wire == ProtobufReader.LENGTH_DELIMITED -> secret = reader.lengthDelimited()
                    field == NAME && wire == ProtobufReader.LENGTH_DELIMITED -> name = reader.lengthDelimited().decodeToString()
                    field == ISSUER && wire == ProtobufReader.LENGTH_DELIMITED -> issuer = reader.lengthDelimited().decodeToString()
                    field == ALGORITHM && wire == ProtobufReader.VARINT -> algorithm = reader.varint()
                    field == DIGITS && wire == ProtobufReader.VARINT -> digits = reader.varint()
                    field == TYPE && wire == ProtobufReader.VARINT -> type = reader.varint()
                    else -> reader.skip(wire)
                }
            }
            val raw = secret?.takeIf { it.isNotEmpty() } ?: return null
            if (type != TYPE_TOTP) return null
            val hash = algorithmOf(algorithm) ?: return null
            val totp = try {
                SecretBytes.copyOf(raw).use { OtpAuthUri.totp(it, hash, if (digits == DIGITS_EIGHT) 8 else 6, OtpAuthUri.DEFAULT_PERIOD_SECONDS) }
            } catch (error: Exception) {
                return null
            }
            return TotpEntries.item(issuer, name, totp)
        } finally {
            secret?.fill(0)
        }
    }

    private fun algorithmOf(value: Long): TotpAlgorithm? = when (value) {
        0L, 1L -> TotpAlgorithm.SHA1
        2L -> TotpAlgorithm.SHA256
        3L -> TotpAlgorithm.SHA512
        else -> null
    }

    private fun percentDecode(text: String): String = buildString {
        var index = 0
        while (index < text.length) {
            val char = text[index]
            val code = if (char == '%' && index + 2 <= text.lastIndex) text.substring(index + 1, index + 3).toIntOrNull(16) else null
            if (code != null) {
                append(code.toChar())
                index += 3
            } else {
                append(char)
                index++
            }
        }
    }
}
