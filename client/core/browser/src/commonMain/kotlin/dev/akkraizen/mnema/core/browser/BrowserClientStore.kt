package dev.akkraizen.mnema.core.browser

interface BrowserClientStore {
    suspend fun load(): List<BrowserClient>

    suspend fun save(clients: List<BrowserClient>)
}
