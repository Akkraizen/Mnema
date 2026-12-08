package dev.akkraizen.mnema.core.generator

enum class CharacterClass(val characters: String) {
    LOWERCASE("abcdefghijklmnopqrstuvwxyz"),
    UPPERCASE("ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
    DIGITS("0123456789"),
    SYMBOLS("!#$%&*+-=?@^_~"),
    ;

    fun alphabet(excludeAmbiguous: Boolean): String =
        if (excludeAmbiguous) characters.filterNot { it in AMBIGUOUS } else characters

    private companion object {
        const val AMBIGUOUS = "Il1O0o"
    }
}
