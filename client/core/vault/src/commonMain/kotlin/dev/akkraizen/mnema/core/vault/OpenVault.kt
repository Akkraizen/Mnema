package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.crypto.RecordCipher
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.crypto.SymmetricKey
import dev.akkraizen.mnema.core.crypto.VaultHeader
import dev.akkraizen.mnema.core.crypto.VaultKeys
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId

internal class OpenVault(
    var header: VaultHeader,
    var vaultKey: SymmetricKey,
    var keys: VaultKeys,
    val cipher: RecordCipher,
    val items: MutableMap<ItemId, OpenItem>,
    val documents: MutableMap<RecordId, OpenDocument>,
    var authKey: SymmetricKey?,
) {
    fun wipe() {
        authKey?.wipe()
        authKey = null
        keys.wipe()
        vaultKey.wipe()
        items.values.forEach { it.item.wipe() }
        items.clear()
        documents.values.forEach { it.content.fill(0) }
        documents.clear()
    }

    override fun toString(): String = "OpenVault(header=$header, items=${items.size}, documents=${documents.size})"
}

internal class OpenItem(val item: Item, val version: Long)

internal class OpenDocument(val kind: RecordKind, val content: ByteArray, val version: Long)
