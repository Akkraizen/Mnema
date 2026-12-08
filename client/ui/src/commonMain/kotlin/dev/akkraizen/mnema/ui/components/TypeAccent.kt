package dev.akkraizen.mnema.ui.components

import androidx.compose.ui.graphics.Color
import dev.akkraizen.mnema.core.model.ItemType

internal val ItemType.accent: Color
    get() = when (this) {
        ItemType.LOGIN -> Color(0xFF26A69A)
        ItemType.CARD -> Color(0xFF5C6BC0)
        ItemType.NOTE -> Color(0xFFD39A1E)
        ItemType.IDENTITY -> Color(0xFF8E63C9)
        ItemType.DOCUMENT -> Color(0xFF8D6E63)
        ItemType.PHONE -> Color(0xFF3A8FD6)
        ItemType.EMAIL -> Color(0xFFD0567A)
        ItemType.RECOVERY_CODES -> Color(0xFF4CAF7A)
        ItemType.SERVER -> Color(0xFF607D8B)
        ItemType.LICENSE -> Color(0xFFE07B39)
    }
