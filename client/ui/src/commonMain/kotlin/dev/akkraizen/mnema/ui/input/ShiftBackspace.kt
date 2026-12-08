package dev.akkraizen.mnema.ui.input

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

internal fun KeyChord.isShiftBackspace(): Boolean = key == Key.Backspace && shift && !primary && !alt

internal fun TextFieldValue.deleteBackward(): TextFieldValue {
    val start = selection.min
    val end = selection.max
    if (start != end) return TextFieldValue(text.removeRange(start, end), TextRange(start))
    if (start == 0) return this
    val width = if (start >= 2 && text[start - 1].isLowSurrogate() && text[start - 2].isHighSurrogate()) 2 else 1
    return TextFieldValue(text.removeRange(start - width, start), TextRange(start - width))
}
