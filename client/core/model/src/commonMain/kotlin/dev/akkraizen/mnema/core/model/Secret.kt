package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable(with = SecretSerializer::class)
class Secret private constructor(private var chars: CharArray?) {
    val length: Int
        get() = checkedChars().size

    val isEmpty: Boolean
        get() = length == 0

    val isWiped: Boolean
        get() = chars == null

    fun <T> read(block: (CharArray) -> T): T = block(checkedChars())

    fun copy(): Secret = Secret(checkedChars().copyOf())

    fun wipe() {
        chars?.fill('\u0000')
        chars = null
    }

    override fun equals(other: Any?): Boolean {
        if (other !is Secret) return false
        val mine = chars ?: return false
        val theirs = other.chars ?: return false
        return mine.contentEquals(theirs)
    }

    override fun hashCode(): Int = chars?.size ?: 0

    override fun toString(): String = "Secret(***)"

    private fun checkedChars(): CharArray = chars ?: throw IllegalStateException("The secret has been wiped")

    companion object {
        fun takeOwnership(chars: CharArray): Secret = Secret(chars)

        fun copyOf(chars: CharArray): Secret = Secret(chars.copyOf())

        fun fromText(text: String): Secret = Secret(text.toCharArray())
    }
}
