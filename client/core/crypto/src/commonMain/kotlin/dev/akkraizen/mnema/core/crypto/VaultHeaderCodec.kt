package dev.akkraizen.mnema.core.crypto

internal object VaultHeaderCodec {
    private val MAGIC = "MNVH".encodeToByteArray()
    private const val ARGON2ID13 = 2
    const val SIZE_V1 = 4 + 2 + RecordId.SIZE + 8 + 8 + 1 + 8 + 8 + CryptoSizes.SALT + 2 * CryptoSizes.WRAPPED_KEY

    fun encode(header: VaultHeader): ByteArray = when (header.formatVersion) {
        1 -> encodeV1(header)
        else -> throw CryptoException.UnsupportedFormat(header.formatVersion)
    }

    fun decode(bytes: ByteArray): VaultHeader {
        val reader = ByteReader(bytes)
        if (!reader.bytes(MAGIC.size).contentEquals(MAGIC)) throw CryptoException.MalformedData("not a vault header")
        return when (val formatVersion = reader.u16()) {
            1 -> decodeV1(reader, bytes.size)
            else -> throw CryptoException.UnsupportedFormat(formatVersion)
        }
    }

    private fun encodeV1(header: VaultHeader): ByteArray = ByteWriter(SIZE_V1).apply {
        bytes(MAGIC)
        u16(header.formatVersion)
        bytes(header.vaultId.toByteArray())
        u64(header.passwordVersion)
        u64(header.recoveryVersion)
        u8(ARGON2ID13)
        u64(header.passwordHashParameters.opsLimit)
        u64(header.passwordHashParameters.memLimitBytes)
        bytes(header.salt)
        bytes(header.wrappedByPassword)
        bytes(header.wrappedByRecovery)
    }.toByteArray()

    private fun decodeV1(reader: ByteReader, totalSize: Int): VaultHeader {
        if (totalSize != SIZE_V1) throw CryptoException.MalformedData("a version 1 header must be $SIZE_V1 bytes")
        val vaultId = RecordId.fromBytes(reader.bytes(RecordId.SIZE))
        val passwordVersion = reader.u64()
        val recoveryVersion = reader.u64()
        if (passwordVersion < 1 || recoveryVersion < 1) throw CryptoException.MalformedData("slot versions start at 1")
        if (reader.u8() != ARGON2ID13) throw CryptoException.MalformedData("unknown password hash algorithm")
        val parameters = PasswordHashParameters(opsLimit = reader.u64(), memLimitBytes = reader.u64())
        if (!parameters.isAcceptableForVault) throw CryptoException.MalformedData("password hash parameters are out of bounds")
        return VaultHeader(
            formatVersion = 1,
            vaultId = vaultId,
            passwordVersion = passwordVersion,
            recoveryVersion = recoveryVersion,
            passwordHashParameters = parameters,
            salt = reader.bytes(CryptoSizes.SALT),
            wrappedByPassword = reader.bytes(CryptoSizes.WRAPPED_KEY),
            wrappedByRecovery = reader.bytes(CryptoSizes.WRAPPED_KEY),
        )
    }
}
