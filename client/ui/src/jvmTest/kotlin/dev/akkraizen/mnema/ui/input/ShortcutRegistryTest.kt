package dev.akkraizen.mnema.ui.input

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShortcutRegistryTest {
    private val escape = KeyChord(Key.Escape)

    @Test
    fun `latest enabled binding wins`() {
        val registry = ShortcutRegistry()
        val calls = mutableListOf<String>()
        registry.add(ShortcutBinding(Shortcut.BACK, enabled = true) { calls += "screen" })
        registry.add(ShortcutBinding(Shortcut.BACK, enabled = true) { calls += "dialog" })
        assertTrue(registry.dispatch(escape))
        assertEquals(listOf("dialog"), calls)
    }

    @Test
    fun `disabled bindings are skipped`() {
        val registry = ShortcutRegistry()
        val calls = mutableListOf<String>()
        registry.add(ShortcutBinding(Shortcut.BACK, enabled = true) { calls += "screen" })
        registry.add(ShortcutBinding(Shortcut.BACK, enabled = false) { calls += "menu" })
        assertTrue(registry.dispatch(escape))
        assertEquals(listOf("screen"), calls)
    }

    @Test
    fun `removed bindings stop receiving keys`() {
        val registry = ShortcutRegistry()
        var calls = 0
        val binding = ShortcutBinding(Shortcut.SAVE, enabled = true) { calls++ }
        registry.add(binding)
        registry.remove(binding)
        assertFalse(registry.dispatch(KeyChord(Key.S, primary = true)))
        assertEquals(0, calls)
    }

    @Test
    fun `unbound and unknown chords are not consumed`() {
        val registry = ShortcutRegistry()
        registry.add(ShortcutBinding(Shortcut.SAVE, enabled = true) {})
        assertFalse(registry.dispatch(KeyChord(Key.F, primary = true)))
        assertFalse(registry.dispatch(KeyChord(Key.Backspace, shift = true)))
    }

    @Test
    fun `bindings only answer their own shortcut`() {
        val registry = ShortcutRegistry()
        val calls = mutableListOf<Shortcut>()
        Shortcut.entries.forEach { shortcut -> registry.add(ShortcutBinding(shortcut, enabled = true) { calls += shortcut }) }
        registry.dispatch(KeyChord(Key.E, primary = true))
        registry.dispatch(escape)
        assertEquals(listOf(Shortcut.EDIT, Shortcut.BACK), calls)
    }
}
