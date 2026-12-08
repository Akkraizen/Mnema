package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.Utf8
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId

class BreachCheck(private val crypto: Crypto, private val range: PwnedPasswordsRange) {
    suspend fun check(items: List<Item>): Map<ItemId, Int> {
        val hashes = AuditPassword.of(items).map { entry ->
            val digest = entry.password.read { chars -> SecretBytes.takeOwnership(Utf8.encode(chars)).use(crypto::sha1) }
            entry.item.id to hex(digest)
        }
        val result = mutableMapOf<ItemId, Int>()
        for ((prefix, entries) in hashes.groupBy { it.second.take(PREFIX_LENGTH) }) {
            val suffixes = range.suffixes(prefix)
            entries.forEach { (id, hash) -> result[id] = suffixes[hash.drop(PREFIX_LENGTH)] ?: 0 }
        }
        return result
    }

    private fun hex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        bytes.forEach { byte ->
            val value = byte.toInt() and 0xFF
            append(DIGITS[value shr 4])
            append(DIGITS[value and 0x0F])
        }
    }

    companion object {
        const val PREFIX_LENGTH = 5
        private const val DIGITS = "0123456789ABCDEF"
    }
}
