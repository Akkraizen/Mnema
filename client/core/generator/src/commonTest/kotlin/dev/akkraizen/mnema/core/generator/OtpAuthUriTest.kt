package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.model.TotpAlgorithm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OtpAuthUriTest {
    @Test
    fun `a full uri gives every parameter`() {
        val parsed = OtpAuthUri.parse("otpauth://totp/Example%20Bank:owner%40example.test?secret=jbswy3dpehpk3pxp&issuer=Example%20Bank&algorithm=SHA256&digits=8&period=60")
        assertEquals("Example Bank", parsed.issuer)
        assertEquals("owner@example.test", parsed.account)
        assertEquals(TotpAlgorithm.SHA256, parsed.totp.algorithm)
        assertEquals(8, parsed.totp.digits)
        assertEquals(60, parsed.totp.periodSeconds)
        assertEquals("JBSWY3DPEHPK3PXP", parsed.totp.secret.read { it.concatToString() })
    }

    @Test
    fun `defaults apply and the issuer may come from the label`() {
        val parsed = OtpAuthUri.parse("otpauth://totp/Forum:nick?secret=GEZDGNBV")
        assertEquals("Forum", parsed.issuer)
        assertEquals("nick", parsed.account)
        assertEquals(TotpAlgorithm.SHA1, parsed.totp.algorithm)
        assertEquals(6, parsed.totp.digits)
        assertEquals(30, parsed.totp.periodSeconds)
    }

    @Test
    fun `a label without issuer is the account`() {
        val parsed = OtpAuthUri.parse("otpauth://totp/owner?secret=GEZDGNBV")
        assertNull(parsed.issuer)
        assertEquals("owner", parsed.account)
        assertTrue(OtpAuthUri.looksLikeOtpAuth("  OTPAUTH://totp/x?secret=A"))
    }

    @Test
    fun `invalid uris are refused`() {
        assertFailsWith<InvalidTotpSecretException> { OtpAuthUri.parse("otpauth://hotp/x?secret=GEZDGNBV&counter=1") }
        assertFailsWith<InvalidTotpSecretException> { OtpAuthUri.parse("otpauth://totp/x?issuer=y") }
        assertFailsWith<InvalidTotpSecretException> { OtpAuthUri.parse("otpauth://totp/x?secret=not-base32!") }
        assertFailsWith<InvalidTotpSecretException> { OtpAuthUri.parse("otpauth://totp/x?secret=GEZDGNBV&algorithm=MD5") }
        assertFailsWith<InvalidTotpSecretException> { OtpAuthUri.parse("otpauth://totp/x?secret=GEZDGNBV&digits=4") }
    }

    @Test
    fun `a formatted uri parses back to the same parameters`() {
        val secret = SecretBytes.copyOf("Hello!".encodeToByteArray())
        assertEquals("JBSWY3DPEE", OtpAuthUri.base32(secret))
        val uri = OtpAuthUri.format(secret, TotpAlgorithm.SHA256, 6, 30, "Mnema", "vault.example.test")
        val parsed = OtpAuthUri.parse(uri)
        assertEquals("Mnema", parsed.issuer)
        assertEquals("vault.example.test", parsed.account)
        assertEquals(TotpAlgorithm.SHA256, parsed.totp.algorithm)
        assertEquals("JBSWY3DPEE", parsed.totp.secret.read { it.concatToString() })
    }
}
