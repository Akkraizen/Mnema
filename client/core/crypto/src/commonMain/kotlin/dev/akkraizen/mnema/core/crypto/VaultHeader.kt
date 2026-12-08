package dev.akkraizen.mnema.core.crypto

class VaultHeader(
    val formatVersion: Int,
    val vaultId: RecordId,
    val passwordVersion: Long,
    val recoveryVersion: Long,
    val passwordHashParameters: PasswordHashParameters,
    salt: ByteArray,
    wrappedByPassword: ByteArray,
    wrappedByRecovery: ByteArray,
) {
    private val saltBytes = salt.copyOf()
    private val passwordSlot = wrappedByPassword.copyOf()
    private val recoverySlot = wrappedByRecovery.copyOf()

    val salt: ByteArray
        get() = saltBytes.copyOf()

    val wrappedByPassword: ByteArray
        get() = passwordSlot.copyOf()

    val wrappedByRecovery: ByteArray
        get() = recoverySlot.copyOf()

    val version: Long
        get() = passwordVersion + recoveryVersion

    init {
        VaultFormat.requireSupported(formatVersion)
        require(passwordVersion >= 1 && recoveryVersion >= 1) { "Slot versions start at 1" }
        require(salt.size == CryptoSizes.SALT) { "A salt must be ${CryptoSizes.SALT} bytes" }
        require(wrappedByPassword.size == CryptoSizes.WRAPPED_KEY) { "A wrapped key must be ${CryptoSizes.WRAPPED_KEY} bytes" }
        require(wrappedByRecovery.size == CryptoSizes.WRAPPED_KEY) { "A wrapped key must be ${CryptoSizes.WRAPPED_KEY} bytes" }
    }

    fun encode(): ByteArray = VaultHeaderCodec.encode(this)

    override fun toString(): String =
        "VaultHeader(formatVersion=$formatVersion, vaultId=$vaultId, passwordVersion=$passwordVersion, recoveryVersion=$recoveryVersion)"

    companion object {
        fun decode(bytes: ByteArray): VaultHeader = VaultHeaderCodec.decode(bytes)
    }
}
