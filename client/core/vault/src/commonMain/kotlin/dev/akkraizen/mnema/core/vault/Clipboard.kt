package dev.akkraizen.mnema.core.vault

interface Clipboard {
    suspend fun copySensitive(text: CharArray)

    suspend fun holds(text: CharArray): Boolean?

    suspend fun clear()
}
