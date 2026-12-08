package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.common.SecretBytes

class HeaderReplacement(
    content: ByteArray,
    val baseRevision: Long,
    val prelogin: RemotePrelogin,
    val currentAuthKey: SecretBytes?,
    val newAuthKey: SecretBytes?,
) {
    private val bytes = content.copyOf()

    val content: ByteArray
        get() = bytes.copyOf()

    override fun toString(): String = "HeaderReplacement(baseRevision=$baseRevision, changesAuthKey=${newAuthKey != null})"
}
