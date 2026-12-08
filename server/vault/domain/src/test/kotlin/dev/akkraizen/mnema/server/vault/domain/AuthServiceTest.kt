package dev.akkraizen.mnema.server.vault.domain

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class AuthServiceTest {
    private val repositories = InMemoryRepositories()
    private val secrets = FakeSecrets()
    private val secondFactors = InMemorySecondFactors()
    private val secondFactor = SecondFactorService(secondFactors, FakeCodes(), { 1_000L })
    private val service = AuthService(repositories, repositories, repositories, secrets, secrets, { 1_000L }, secondFactor, "setup-secret")
    private val key = ByteArray(32) { 7 }
    private val prelogin = Prelogin(ByteArray(16), 3, 64L * 1024 * 1024)

    @Test
    fun `setup needs the configured token and runs once`() = runTest {
        assertFailsWith<AppError.Forbidden> { service.setup("wrong", key, byteArrayOf(1), prelogin, "Laptop") }
        val first = service.setup("setup-secret", key, byteArrayOf(1), prelogin, "Laptop")
        assertEquals(first.deviceId, service.authenticate(first.token))
        assertFailsWith<AppError.AlreadySetUp> { service.setup("setup-secret", key, byteArrayOf(1), prelogin, "Laptop") }
    }

    @Test
    fun `a new device waits for approval from a signed-in one`() = runTest {
        val first = service.setup("setup-secret", key, byteArrayOf(1), prelogin, "Laptop")
        assertFailsWith<AppError.Unauthorized> { service.signIn(ByteArray(32), "Phone", null) }
        val pending = assertIs<SignInOutcome.Pending>(service.signIn(key, "Phone", null))
        assertIs<SignInOutcome.Pending>(service.signIn(key, "Phone", pending.deviceId))
        service.approve(pending.deviceId)
        val approved = assertIs<SignInOutcome.Approved>(service.signIn(key, "Phone", pending.deviceId))
        assertEquals(pending.deviceId, service.authenticate(approved.token))
        assertEquals(listOf("Laptop", "Phone"), service.devices().map { it.name })

        assertFailsWith<AppError.Invalid> { service.revoke(first.deviceId, first.deviceId) }
        service.revoke(first.deviceId, pending.deviceId)
        assertFailsWith<AppError.Unauthorized> { service.authenticate(approved.token) }
    }

    @Test
    fun `setup is refused when no token is configured`() = runTest {
        val closed = AuthService(repositories, repositories, repositories, secrets, secrets, { 0L }, secondFactor, null)
        assertFailsWith<AppError.Forbidden> { closed.setup("", key, byteArrayOf(1), prelogin, "Laptop") }
    }

    @Test
    fun `sign out ends the session`() = runTest {
        val first = service.setup("setup-secret", key, byteArrayOf(1), prelogin, "Laptop")
        service.signOut(first.token)
        assertFailsWith<AppError.Unauthorized> { service.authenticate(first.token) }
    }

    @Test
    fun `an enabled second factor is checked after the auth key`() = runTest {
        service.setup("setup-secret", key, byteArrayOf(1), prelogin, "Laptop")
        secondFactor.begin()
        secondFactor.confirm("000000")
        assertFailsWith<AppError.Unauthorized> { service.signIn(ByteArray(32), "Phone", null) }
        assertFailsWith<AppError.SecondFactorRequired> { service.signIn(key, "Phone", null) }
        assertFailsWith<AppError.SecondFactorInvalid> { service.signIn(key, "Phone", null, "000000") }
        assertEquals(listOf("Laptop"), service.devices().map { it.name })
    }
}
