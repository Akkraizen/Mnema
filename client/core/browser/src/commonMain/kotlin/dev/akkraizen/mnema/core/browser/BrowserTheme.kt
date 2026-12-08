package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.vault.ThemeMode

data class BrowserTheme(val mode: ThemeMode, val light: Map<ThemeRole, Int>, val dark: Map<ThemeRole, Int>)
