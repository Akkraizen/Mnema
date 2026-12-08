package dev.akkraizen.mnema.core.crypto

class RecordId private constructor(private val bytes: ByteArray) {
    fun toByteArray(): ByteArray = bytes.copyOf()

    override fun equals(other: Any?): Boolean = other is RecordId && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    override fun toString(): String {
        val hex = Hex.encode(bytes)
        return listOf(hex.substring(0, 8), hex.substring(8, 12), hex.substring(12, 16), hex.substring(16, 20), hex.substring(20)).joinToString("-")
    }

    companion object {
        const val SIZE = 16

        fun random(crypto: Crypto): RecordId {
            val bytes = crypto.randomBytes(SIZE)
            bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x40).toByte()
            bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
            return RecordId(bytes)
        }

        fun fromBytes(bytes: ByteArray): RecordId {
            require(bytes.size == SIZE) { "A record id must be $SIZE bytes" }
            return RecordId(bytes.copyOf())
        }

        fun parse(text: String): RecordId {
            val hex = text.replace("-", "")
            require(hex.length == SIZE * 2) { "A record id must have ${SIZE * 2} hex digits" }
            return RecordId(Hex.decode(hex.lowercase()))
        }
    }
}
