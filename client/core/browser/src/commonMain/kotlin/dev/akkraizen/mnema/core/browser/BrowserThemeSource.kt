package dev.akkraizen.mnema.core.browser

fun interface BrowserThemeSource {
    suspend fun current(): BrowserTheme?

    companion object {
        val NONE = BrowserThemeSource { null }
    }
}
