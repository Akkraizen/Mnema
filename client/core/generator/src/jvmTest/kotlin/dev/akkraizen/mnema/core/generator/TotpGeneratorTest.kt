package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.TotpAlgorithm
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TotpGeneratorTest {
    private val generator = TotpGenerator(runBlocking { SodiumCrypto.initialize() })

    private val seeds = mapOf(
        TotpAlgorithm.SHA1 to "12345678901234567890",
        TotpAlgorithm.SHA256 to "12345678901234567890123456789012",
        TotpAlgorithm.SHA512 to "1234567890123456789012345678901234567890123456789012345678901234",
    )

    private val rfc6238 = listOf(
        Triple(59L, TotpAlgorithm.SHA1, "94287082"),
        Triple(59L, TotpAlgorithm.SHA256, "46119246"),
        Triple(59L, TotpAlgorithm.SHA512, "90693936"),
        Triple(1111111109L, TotpAlgorithm.SHA1, "07081804"),
        Triple(1111111109L, TotpAlgorithm.SHA256, "68084774"),
        Triple(1111111109L, TotpAlgorithm.SHA512, "25091201"),
        Triple(1111111111L, TotpAlgorithm.SHA1, "14050471"),
        Triple(1111111111L, TotpAlgorithm.SHA256, "67062674"),
        Triple(1111111111L, TotpAlgorithm.SHA512, "99943326"),
        Triple(1234567890L, TotpAlgorithm.SHA1, "89005924"),
        Triple(1234567890L, TotpAlgorithm.SHA256, "91819424"),
        Triple(1234567890L, TotpAlgorithm.SHA512, "93441116"),
        Triple(2000000000L, TotpAlgorithm.SHA1, "69279037"),
        Triple(2000000000L, TotpAlgorithm.SHA256, "90698825"),
        Triple(2000000000L, TotpAlgorithm.SHA512, "38618901"),
        Triple(20000000000L, TotpAlgorithm.SHA1, "65353130"),
        Triple(20000000000L, TotpAlgorithm.SHA256, "77737706"),
        Triple(20000000000L, TotpAlgorithm.SHA512, "47863826"),
    )

    @Test
    fun `codes match the rfc 6238 test vectors`() {
        for ((time, algorithm, expected) in rfc6238) {
            val key = SecretBytes.copyOf(seeds.getValue(algorithm).encodeToByteArray())
            assertEquals(expected, generator.codeForKey(key, algorithm, 8, time / 30), "$algorithm at $time")
        }
    }

    @Test
    fun `base32 secrets decode to the rfc seed`() {
        val totp = Totp(Secret.fromText("gezd gnbv gy3t qojq gezd gnbv gy3t qojq"), TotpAlgorithm.SHA1, digits = 8)
        assertEquals("94287082", generator.code(totp, 59))
        assertEquals("89005924", generator.code(totp, 1234567890))
    }

    @Test
    fun `six digit codes keep leading zeros`() {
        val totp = Totp(Secret.fromText("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"), TotpAlgorithm.SHA1, digits = 6)
        assertEquals("081804", generator.code(totp, 1111111109))
    }

    @Test
    fun `seconds remaining counts down within the period`() {
        val totp = Totp(Secret.fromText("GEZDGNBV"))
        assertEquals(30, generator.secondsRemaining(totp, 60))
        assertEquals(1, generator.secondsRemaining(totp, 89))
    }

    @Test
    fun `invalid base32 is rejected`() {
        assertFailsWith<InvalidTotpSecretException> { generator.code(Totp(Secret.fromText("not base32!")), 0) }
        assertFailsWith<InvalidTotpSecretException> { generator.code(Totp(Secret.fromText("  ")), 0) }
    }
}
