package dev.akkraizen.mnema.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun systemSeedColor(): Color? {
    val accent by produceState<Color?>(initialValue = WindowsAccent.cached) {
        value = withContext(Dispatchers.IO) { WindowsAccent.read() }
    }
    return accent
}

internal object WindowsAccent {
    @Volatile
    var cached: Color? = null
        private set

    private val windows = System.getProperty("os.name").orEmpty().startsWith("Windows")
    private val value = Regex("AccentColor\\s+REG_DWORD\\s+0x([0-9a-fA-F]{1,8})")

    fun read(): Color? {
        if (!windows) return null
        val output = runCatching {
            val process = ProcessBuilder("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\DWM", "/v", "AccentColor")
                .redirectErrorStream(true)
                .start()
            process.inputStream.bufferedReader().use { it.readText() }.also { process.waitFor() }
        }.getOrNull() ?: return null
        val abgr = value.find(output)?.groupValues?.get(1)?.toLongOrNull(HEX) ?: return null
        val red = (abgr and BYTE).toInt()
        val green = ((abgr shr GREEN_SHIFT) and BYTE).toInt()
        val blue = ((abgr shr BLUE_SHIFT) and BYTE).toInt()
        return Color(red, green, blue).also { cached = it }
    }

    private const val HEX = 16
    private const val BYTE = 0xFFL
    private const val GREEN_SHIFT = 8
    private const val BLUE_SHIFT = 16
}
