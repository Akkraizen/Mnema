package dev.akkraizen.mnema.server.vault.domain

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SecondFactorServiceTest {
    private var now = 3_000_000L
    private val factors = InMemorySecondFactors()
    private val service = SecondFactorService(factors, FakeCodes(), { now })

    private fun codeAt(millis: Long): String = (millis / 30_000).toString().padStart(6, '0')

    @Test
    fun `nothing is checked until enrollment is confirmed`() = runTest {
        service.check(null)
        service.begin()
        assertFalse(service.enabled())
        service.check(null)
        assertFailsWith<AppError.SecondFactorInvalid> { service.confirm("000000") }
        service.confirm(codeAt(now))
        assertTrue(service.enabled())
        assertFailsWith<AppError.SecondFactorRequired> { service.check(null) }
    }

    @Test
    fun `a code is accepted once and only around the current step`() = runTest {
        service.begin()
        service.confirm(codeAt(now))
        assertFailsWith<AppError.SecondFactorInvalid> { service.check(codeAt(now)) }
        now += 30_000
        service.check(codeAt(now))
        now += 30_000
        service.check(codeAt(now + 30_000))
        assertFailsWith<AppError.SecondFactorInvalid> { service.check(codeAt(now)) }
        assertFailsWith<AppError.SecondFactorInvalid> { service.check(codeAt(now + 120_000)) }
        assertFailsWith<AppError.SecondFactorInvalid> { service.check("12ab56") }
    }

    @Test
    fun `disabling needs a fresh code and a second enrollment is refused while enabled`() = runTest {
        service.begin()
        service.confirm(codeAt(now))
        assertFailsWith<AppError.Invalid> { service.begin() }
        assertFailsWith<AppError.SecondFactorInvalid> { service.disable(codeAt(now)) }
        now += 30_000
        service.disable(codeAt(now))
        assertFalse(service.enabled())
        service.check(null)
    }
}
