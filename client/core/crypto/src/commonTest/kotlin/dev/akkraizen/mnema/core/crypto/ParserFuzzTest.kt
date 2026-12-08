package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes
import kotlin.test.Test

class ParserFuzzTest {
    private val header = VaultHeader(
        formatVersion = 1,
        vaultId = RecordId.parse("0f0e0d0c-0b0a-4908-8706-050403020100"),
        passwordVersion = 3,
        recoveryVersion = 2,
        passwordHashParameters = PasswordHashParameters.DEFAULT,
        salt = ByteArray(CryptoSizes.SALT) { it.toByte() },
        wrappedByPassword = ByteArray(CryptoSizes.WRAPPED_KEY) { 0x11 },
        wrappedByRecovery = ByteArray(CryptoSizes.WRAPPED_KEY) { 0x22 },
    )

    @Test
    fun `a mutated vault header is rejected only with a crypto error`() {
        ByteMutations.rejectOnlyWith<CryptoException>(header.encode()) { VaultHeader.decode(it) }
    }

    @Test
    fun `a mutated recovery key is rejected only with a crypto error`() {
        val key = SymmetricKey.takeOwnership(SecretBytes.copyOf(ByteArray(CryptoSizes.KEY) { (it * 7).toByte() }))
        val text = RecoveryKeyFormat.encode(key).concatToString()
        ByteMutations.rejectOnlyWith<CryptoException>(text.encodeToByteArray()) {
            RecoveryKeyFormat.decode(it.decodeToString().toCharArray()).wipe()
        }
    }
}
