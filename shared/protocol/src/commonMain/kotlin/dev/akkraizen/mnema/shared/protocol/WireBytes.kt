package dev.akkraizen.mnema.shared.protocol

import kotlin.io.encoding.Base64

object WireBytes {
    fun encode(bytes: ByteArray): String = Base64.UrlSafe.encode(bytes)

    fun decode(text: String): ByteArray = Base64.UrlSafe.decode(text)
}
