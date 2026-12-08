package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.vault.Clipboard

class FakeClipboard(var readable: Boolean = true) : Clipboard {
    var content: String? = null
    var sensitiveCopies: Int = 0
        private set

    override suspend fun copySensitive(text: CharArray) {
        content = text.concatToString()
        sensitiveCopies++
    }

    override suspend fun holds(text: CharArray): Boolean? = if (readable) content == text.concatToString() else null

    override suspend fun clear() {
        content = null
    }
}
