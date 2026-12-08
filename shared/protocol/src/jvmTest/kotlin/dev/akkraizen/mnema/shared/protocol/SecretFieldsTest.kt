package dev.akkraizen.mnema.shared.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SecretFieldsTest {
    private val prelogin = PreloginResponse(salt = "salt-value", opsLimit = 3, memLimitBytes = 67_108_864)

    @Test
    fun `requests never print keys, tokens or codes`() {
        val printed = listOf(
            SetupRequest("setup-token-value", "auth-key-value", "header-value", prelogin, "Laptop"),
            SignInRequest("auth-key-value", "Laptop", "device-1", "123456"),
            HeaderUpdate("header-value", 7, prelogin, "auth-key-value", "new-auth-key-value"),
            SignInResponse("device-1", approved = true, token = "session-token-value"),
        ).map { it.toString() }

        for (text in printed) {
            for (secret in listOf("setup-token-value", "auth-key-value", "new-auth-key-value", "session-token-value", "123456", "header-value")) {
                assertFalse(secret in text, "$text shows $secret")
            }
        }
    }

    @Test
    fun `requests still name what identifies them`() {
        assertEquals("SignInRequest(deviceName=Laptop, deviceId=device-1)", SignInRequest("auth-key-value", "Laptop", "device-1").toString())
        assertEquals("SignInResponse(deviceId=device-1, approved=false)", SignInResponse("device-1", approved = false).toString())
        assertEquals("HeaderUpdate(baseRevision=7)", HeaderUpdate("header-value", 7, prelogin).toString())
        assertEquals("SetupRequest(deviceName=Laptop)", SetupRequest("t", "k", "h", prelogin, "Laptop").toString())
    }

    @Test
    fun `equality still compares every field`() {
        assertFalse(SignInRequest("auth-key-a", "Laptop") == SignInRequest("auth-key-b", "Laptop"))
    }
}
