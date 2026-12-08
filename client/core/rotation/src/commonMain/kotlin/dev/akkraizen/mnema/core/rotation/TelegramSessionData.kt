package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretBytes

class TelegramSessionData(val databaseKey: SecretBytes, val files: SecretBytes) : AutoCloseable {
    override fun close() {
        databaseKey.wipe()
        files.wipe()
    }

    override fun toString(): String = "TelegramSessionData(***)"
}
