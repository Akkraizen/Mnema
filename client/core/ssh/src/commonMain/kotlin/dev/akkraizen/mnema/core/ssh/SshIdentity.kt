package dev.akkraizen.mnema.core.ssh

import dev.akkraizen.mnema.core.model.ItemId

data class SshIdentity(val itemId: ItemId, val title: String, val fingerprint: String, val publicBlob: ByteArray) {
    override fun equals(other: Any?): Boolean =
        other is SshIdentity && itemId == other.itemId && title == other.title && fingerprint == other.fingerprint && publicBlob.contentEquals(other.publicBlob)

    override fun hashCode(): Int = itemId.hashCode() * 31 + fingerprint.hashCode()
}
