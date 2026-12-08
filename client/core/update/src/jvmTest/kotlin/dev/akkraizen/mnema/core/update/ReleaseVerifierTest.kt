package dev.akkraizen.mnema.core.update

import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleaseVerifierTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val signer = assertNotNull(ReleaseSigner.parseAllowedSigners(ReleaseFixtures.ALLOWED_SIGNERS))
    private val verifier = ReleaseVerifier(crypto, signer)

    @Test
    fun `signatures made by ssh-keygen with either hash verify`() {
        assertTrue(verifier.verify(ReleaseFixtures.CHECKSUMS, ReleaseFixtures.SIGNATURE_SHA512))
        assertTrue(verifier.verify(ReleaseFixtures.CHECKSUMS, ReleaseFixtures.SIGNATURE_SHA256))
    }

    @Test
    fun `a changed file, another namespace or another key is refused`() {
        val changed = ReleaseFixtures.CHECKSUMS.copyOf().also { it[0] = '0'.code.toByte() }
        assertFalse(verifier.verify(changed, ReleaseFixtures.SIGNATURE_SHA512))
        assertFalse(verifier.verify(ReleaseFixtures.CHECKSUMS + '\n'.code.toByte(), ReleaseFixtures.SIGNATURE_SHA512))
        assertFalse(verifier.verify(ReleaseFixtures.CHECKSUMS, ReleaseFixtures.SIGNATURE_OTHER_NAMESPACE))
        val stranger = ReleaseVerifier(crypto, assertNotNull(ReleaseSigner.parseAllowedSigners(ReleaseFixtures.OTHER_SIGNER)))
        assertFalse(stranger.verify(ReleaseFixtures.CHECKSUMS, ReleaseFixtures.SIGNATURE_SHA512))
    }

    @Test
    fun `malformed signatures are refused without throwing`() {
        val armored = ReleaseFixtures.SIGNATURE_SHA512
        val flipped = armored.replace("AEOKuKItmJN7", "AEOKuKItmJN8")
        val truncated = armored.lines().filterIndexed { index, _ -> index != 3 }.joinToString("\n")
        for (candidate in listOf("", "garbage", flipped, truncated, armored.replace("SSH SIGNATURE", "PGP SIGNATURE"), "-----BEGIN SSH SIGNATURE-----\n!!!\n-----END SSH SIGNATURE-----")) {
            assertFalse(verifier.verify(ReleaseFixtures.CHECKSUMS, candidate), candidate)
        }
    }

    @Test
    fun `allowed signers accept options and skip unusable lines`() {
        val key = ReleaseFixtures.ALLOWED_SIGNERS.trim().substringAfter("release@mnema ")
        assertNotNull(ReleaseSigner.parseAllowedSigners("# owner\n\nrelease@mnema namespaces=\"mnema-release\" $key\n"))
        assertNull(ReleaseSigner.parseAllowedSigners("release@mnema ssh-rsa AAAAB3NzaC1yc2E=\n"))
        assertNull(ReleaseSigner.parseAllowedSigners("release@mnema ssh-ed25519 not-base64\n"))
        assertNull(ReleaseSigner.parseAllowedSigners(""))
    }
}
