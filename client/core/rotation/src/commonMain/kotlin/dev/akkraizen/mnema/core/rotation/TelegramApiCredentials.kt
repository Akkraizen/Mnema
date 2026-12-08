package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretBytes

class TelegramApiCredentials(val apiId: Int, val apiHash: SecretBytes) : AutoCloseable {
    override fun close() = apiHash.wipe()

    override fun toString(): String = "TelegramApiCredentials(***)"
}
