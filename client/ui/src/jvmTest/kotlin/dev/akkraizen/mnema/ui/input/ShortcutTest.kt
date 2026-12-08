package dev.akkraizen.mnema.ui.input

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShortcutTest {
    @Test
    fun `escape alone goes back`() {
        assertEquals(Shortcut.BACK, Shortcut.of(KeyChord(Key.Escape)))
    }

    @Test
    fun `control letters map to screen actions`() {
        assertEquals(Shortcut.FIND, Shortcut.of(KeyChord(Key.F, primary = true)))
        assertEquals(Shortcut.NEW_ITEM, Shortcut.of(KeyChord(Key.N, primary = true)))
        assertEquals(Shortcut.EDIT, Shortcut.of(KeyChord(Key.E, primary = true)))
        assertEquals(Shortcut.SAVE, Shortcut.of(KeyChord(Key.S, primary = true)))
        assertEquals(Shortcut.LOCK, Shortcut.of(KeyChord(Key.L, primary = true)))
    }

    @Test
    fun `letters without control stay with text input`() {
        assertNull(Shortcut.of(KeyChord(Key.F)))
        assertNull(Shortcut.of(KeyChord(Key.S)))
    }

    @Test
    fun `text editing chords are not taken`() {
        assertNull(Shortcut.of(KeyChord(Key.C, primary = true)))
        assertNull(Shortcut.of(KeyChord(Key.A, primary = true)))
        assertNull(Shortcut.of(KeyChord(Key.Backspace, shift = true)))
        assertNull(Shortcut.of(KeyChord(Key.Backspace, primary = true)))
        assertNull(Shortcut.of(KeyChord(Key.Z, primary = true, shift = true)))
    }

    @Test
    fun `extra modifiers do not trigger shortcuts`() {
        assertNull(Shortcut.of(KeyChord(Key.S, primary = true, shift = true)))
        assertNull(Shortcut.of(KeyChord(Key.F, primary = true, alt = true)))
        assertNull(Shortcut.of(KeyChord(Key.Escape, shift = true)))
        assertNull(Shortcut.of(KeyChord(Key.Escape, primary = true)))
    }
}
