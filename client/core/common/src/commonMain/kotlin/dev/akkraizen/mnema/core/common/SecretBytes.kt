package dev.akkraizen.mnema.core.common

class SecretBytes private constructor(private var bytes: ByteArray?) : AutoCloseable {
    val size: Int
        get() = checkedBytes().size

    val isWiped: Boolean
        get() = bytes == null

    fun <T> read(block: (ByteArray) -> T): T = block(checkedBytes())

    fun copy(): SecretBytes = SecretBytes(checkedBytes().copyOf())

    fun wipe() {
        bytes?.fill(0)
        bytes = null
    }

    override fun close() = wipe()

    override fun toString(): String = "SecretBytes(***)"

    private fun checkedBytes(): ByteArray = bytes ?: throw IllegalStateException("The secret has been wiped")

    companion object {
        fun takeOwnership(bytes: ByteArray): SecretBytes = SecretBytes(bytes)

        fun copyOf(bytes: ByteArray): SecretBytes = SecretBytes(bytes.copyOf())
    }
}
