package dev.akkraizen.mnema.core.common

import java.nio.CharBuffer
import java.text.Normalizer

internal actual fun normalizeToNfcOrNull(chars: CharArray): CharArray? {
    val view = CharBuffer.wrap(chars)
    if (Normalizer.isNormalized(view, Normalizer.Form.NFC)) return null
    return Normalizer.normalize(view, Normalizer.Form.NFC).toCharArray()
}
