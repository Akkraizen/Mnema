package dev.akkraizen.mnema.core.generator

data class PasswordPolicy(
    val length: Int = 20,
    val classes: Set<CharacterClass> = CharacterClass.entries.toSet(),
    val excludeAmbiguous: Boolean = false,
) {
    init {
        require(length in MIN_LENGTH..MAX_LENGTH) { "A password is between $MIN_LENGTH and $MAX_LENGTH characters" }
        require(classes.isNotEmpty()) { "At least one character class is required" }
        require(length >= classes.size) { "The password is too short to contain every chosen class" }
    }

    companion object {
        const val MIN_LENGTH = 4
        const val MAX_LENGTH = 128
    }
}
