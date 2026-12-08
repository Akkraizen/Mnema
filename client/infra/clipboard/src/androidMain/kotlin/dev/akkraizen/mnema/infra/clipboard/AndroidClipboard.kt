package dev.akkraizen.mnema.infra.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import dev.akkraizen.mnema.core.vault.Clipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.CharBuffer

class AndroidClipboard(context: Context) : Clipboard {
    private val manager = context.getSystemService(ClipboardManager::class.java)

    override suspend fun copySensitive(text: CharArray) = withContext(Dispatchers.Main) {
        val clip = ClipData.newPlainText(LABEL, CharBuffer.wrap(text))
        clip.description.extras = PersistableBundle().apply { putBoolean(sensitiveExtraKey(), true) }
        manager.setPrimaryClip(clip)
    }

    override suspend fun holds(text: CharArray): Boolean? = withContext(Dispatchers.Main) {
        val clip = manager.primaryClip ?: return@withContext null
        if (clip.description.label != LABEL || clip.itemCount == 0) return@withContext false
        val current = clip.getItemAt(0).text ?: return@withContext false
        current.length == text.size && text.indices.all { current[it] == text[it] }
    }

    override suspend fun clear() = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.clearPrimaryClip()
        } else {
            manager.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }

    private fun sensitiveExtraKey(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ClipDescription.EXTRA_IS_SENSITIVE else LEGACY_SENSITIVE_EXTRA

    private companion object {
        const val LABEL = "Mnema"
        const val LEGACY_SENSITIVE_EXTRA = "android.content.extra.IS_SENSITIVE"
    }
}
