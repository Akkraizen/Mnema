package dev.akkraizen.mnema.ui.input

import androidx.compose.ui.input.key.Key

internal enum class Shortcut {
    BACK,
    FIND,
    NEW_ITEM,
    EDIT,
    SAVE,
    LOCK,
    PALETTE,
    ;

    companion object {
        fun of(chord: KeyChord): Shortcut? {
            if (chord.shift || chord.alt) return null
            if (!chord.primary) return BACK.takeIf { chord.key == Key.Escape }
            return when (chord.key) {
                Key.F -> FIND
                Key.N -> NEW_ITEM
                Key.E -> EDIT
                Key.S -> SAVE
                Key.L -> LOCK
                Key.K -> PALETTE
                else -> null
            }
        }
    }
}
