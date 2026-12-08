package dev.akkraizen.mnema.server.vault.domain

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class SecurityAlertsTest {
    private val key = ByteArray(32) { 7 }
    private val prelogin = Prelogin(ByteArray(16), 3, 64L * 1024 * 1024)

    @Test
    fun `failed sign-ins and new waiting devices raise alerts at most once per quiet period`() = runTest {
        var now = 1_000L
        val sent = mutableListOf<SecurityAlert>()
        val alerts = SecurityAlerts({ sent += it }, { now }, backgroundScope)
        val repositories = InMemoryRepositories()
        val secrets = FakeSecrets()
        val secondFactors = InMemorySecondFactors()
        val secondFactor = SecondFactorService(secondFactors, FakeCodes(), { now })
        val service = AuthService(repositories, repositories, repositories, secrets, secrets, { now }, secondFactor, "setup-secret", alerts)
        service.setup("setup-secret", key, byteArrayOf(1), prelogin, "Laptop")
        testScheduler.runCurrent()
        assertEquals(emptyList(), sent)

        assertFailsWith<AppError.Unauthorized> { service.signIn(ByteArray(32), "Phone", null) }
        assertFailsWith<AppError.Unauthorized> { service.signIn(ByteArray(32), "Phone", null) }
        testScheduler.runCurrent()
        assertEquals(listOf(SecurityAlert.SIGN_IN_FAILED), sent)

        val pending = assertIs<SignInOutcome.Pending>(service.signIn(key, "Phone", null))
        assertIs<SignInOutcome.Pending>(service.signIn(key, "Phone", pending.deviceId))
        testScheduler.runCurrent()
        assertEquals(listOf(SecurityAlert.SIGN_IN_FAILED, SecurityAlert.DEVICE_WAITING), sent)

        now += SecurityAlerts.QUIET_MILLIS
        assertFailsWith<AppError.Unauthorized> { service.signIn(ByteArray(32), "Phone", null) }
        testScheduler.runCurrent()
        assertEquals(listOf(SecurityAlert.SIGN_IN_FAILED, SecurityAlert.DEVICE_WAITING, SecurityAlert.SIGN_IN_FAILED), sent)
    }

    @Test
    fun `a failing notifier does not break sign-in`() = runTest {
        val failures = mutableListOf<Exception>()
        val alerts = SecurityAlerts({ throw IllegalStateException("down") }, { 0L }, backgroundScope) { failures += it }
        alerts.raise(SecurityAlert.SIGN_IN_FAILED)
        testScheduler.runCurrent()
        assertEquals(1, failures.size)
    }
}
