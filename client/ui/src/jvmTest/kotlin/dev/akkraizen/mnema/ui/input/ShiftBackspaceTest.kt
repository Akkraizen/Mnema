package dev.akkraizen.mnema.ui.input

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShiftBackspaceTest {
    @Test
    fun `only shift with backspace is taken`() {
        assertTrue(KeyChord(Key.Backspace, shift = true).isShiftBackspace())
        assertFalse(KeyChord(Key.Backspace).isShiftBackspace())
        assertFalse(KeyChord(Key.Backspace, primary = true, shift = true).isShiftBackspace())
        assertFalse(KeyChord(Key.Backspace, shift = true, alt = true).isShiftBackspace())
        assertFalse(KeyChord(Key.Delete, shift = true).isShiftBackspace())
    }

    @Test
    fun `the character before the cursor is deleted`() {
        assertEquals(TextFieldValue("Pasword", TextRange(3)), TextFieldValue("Password", TextRange(4)).deleteBackward())
        assertEquals(TextFieldValue("Passwor", TextRange(7)), TextFieldValue("Password", TextRange(8)).deleteBackward())
    }

    @Test
    fun `a selection is deleted as a whole`() {
        assertEquals(TextFieldValue("Pord", TextRange(1)), TextFieldValue("Password", TextRange(5, 1)).deleteBackward())
    }

    @Test
    fun `nothing happens at the start of the text`() {
        val value = TextFieldValue("Password", TextRange(0))
        assertEquals(value, value.deleteBackward())
    }

    @Test
    fun `a surrogate pair is deleted as one character`() {
        assertEquals(TextFieldValue("a", TextRange(1)), TextFieldValue("a🔑", TextRange(3)).deleteBackward())
    }
}
