package dev.akkraizen.mnema.infra.clipboard

import dev.akkraizen.mnema.core.vault.Clipboard
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.IOException
import java.awt.datatransfer.Clipboard as SystemClipboard

class AwtClipboard(private val clipboardProvider: () -> SystemClipboard = { Toolkit.getDefaultToolkit().systemClipboard }) : Clipboard {
    override suspend fun copySensitive(text: CharArray) {
        val selection = StringSelection(text.concatToString())
        clipboardProvider().setContents(selection, selection)
    }

    override suspend fun holds(text: CharArray): Boolean? = try {
        val current = clipboardProvider().getData(DataFlavor.stringFlavor) as? String
        current != null && current.length == text.size && current.indices.all { current[it] == text[it] }
    } catch (error: UnsupportedFlavorException) {
        false
    } catch (error: IOException) {
        null
    } catch (error: IllegalStateException) {
        null
    }

    override suspend fun clear() {
        val empty = StringSelection("")
        clipboardProvider().setContents(empty, empty)
    }
}
