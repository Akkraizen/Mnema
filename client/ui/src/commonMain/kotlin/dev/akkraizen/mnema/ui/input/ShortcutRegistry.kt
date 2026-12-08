package dev.akkraizen.mnema.ui.input

import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type

class ShortcutRegistry {
    private val bindings = mutableListOf<ShortcutBinding>()

    fun handle(event: KeyEvent): Boolean = event.type == KeyEventType.KeyDown && dispatch(event.toChord())

    internal fun dispatch(chord: KeyChord): Boolean {
        val shortcut = Shortcut.of(chord) ?: return false
        val binding = bindings.lastOrNull { it.shortcut == shortcut && it.enabled } ?: return false
        binding.action()
        return true
    }

    internal fun add(binding: ShortcutBinding) {
        bindings += binding
    }

    internal fun remove(binding: ShortcutBinding) {
        bindings -= binding
    }
}
