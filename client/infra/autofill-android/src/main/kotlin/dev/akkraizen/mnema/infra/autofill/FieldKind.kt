package dev.akkraizen.mnema.infra.autofill

enum class FieldKind {
    USERNAME,
    PASSWORD,
    OTHER,
    ;

    companion object {
        private const val CLASS_TEXT = 0x00000001
        private const val CLASS_MASK = 0x0000000f
        private const val VARIATION_MASK = 0x00000ff0
        private val passwordVariations = setOf(0x00000080, 0x00000090, 0x000000e0)
        private val emailVariations = setOf(0x00000020, 0x000000d0)
        private val usernameWords = listOf("user", "login", "email", "e-mail", "логин", "почт", "account")
        private val passwordWords = listOf("password", "passwd", "pass", "пароль")

        fun classify(hints: List<String>, inputType: Int, idEntry: String?, hint: String?): FieldKind {
            val lowered = hints.map { it.lowercase() }
            if (lowered.any { it.contains("password") }) return PASSWORD
            if (lowered.any { it.contains("username") || it.contains("email") || it == "phone" }) return USERNAME
            if (inputType and CLASS_MASK == CLASS_TEXT) {
                val variation = inputType and VARIATION_MASK
                if (variation in passwordVariations) return PASSWORD
                if (variation in emailVariations) return USERNAME
            }
            val text = listOfNotNull(idEntry, hint).joinToString(" ").lowercase()
            return when {
                passwordWords.any { text.contains(it) } -> PASSWORD
                usernameWords.any { text.contains(it) } -> USERNAME
                else -> OTHER
            }
        }
    }
}
