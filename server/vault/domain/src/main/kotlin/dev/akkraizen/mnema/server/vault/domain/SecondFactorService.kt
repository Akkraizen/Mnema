package dev.akkraizen.mnema.server.vault.domain

import java.security.MessageDigest

class SecondFactorService(
    private val factors: SecondFactorRepository,
    private val codes: OneTimeCodes,
    private val clock: Clock,
) {
    suspend fun enabled(): Boolean = factors.find()?.enabled == true

    suspend fun begin(): SecondFactorEnrollment {
        val secret = codes.newSecret()
        if (!factors.savePending(secret)) throw AppError.Invalid()
        return SecondFactorEnrollment(secret, DIGITS, PERIOD_SECONDS)
    }

    suspend fun confirm(code: String) {
        val factor = factors.find() ?: throw AppError.Invalid()
        if (factor.enabled) throw AppError.Invalid()
        val step = matchingStep(factor, code) ?: throw AppError.SecondFactorInvalid()
        if (!factors.enable(step)) throw AppError.Invalid()
    }

    suspend fun disable(code: String) {
        val factor = factors.find()?.takeIf { it.enabled } ?: throw AppError.Invalid()
        val step = matchingStep(factor, code) ?: throw AppError.SecondFactorInvalid()
        if (!factors.claimStep(step)) throw AppError.SecondFactorInvalid()
        factors.delete()
    }

    suspend fun check(code: String?) {
        val factor = factors.find()?.takeIf { it.enabled } ?: return
        if (code.isNullOrEmpty()) throw AppError.SecondFactorRequired()
        val step = matchingStep(factor, code) ?: throw AppError.SecondFactorInvalid()
        if (!factors.claimStep(step)) throw AppError.SecondFactorInvalid()
    }

    private fun matchingStep(factor: SecondFactor, code: String): Long? {
        if (code.length != DIGITS || code.any { it !in '0'..'9' }) return null
        val current = clock.nowMillis() / 1000 / PERIOD_SECONDS
        val offered = code.encodeToByteArray()
        return (current - DRIFT_STEPS..current + DRIFT_STEPS)
            .filter { it > factor.lastUsedStep }
            .firstOrNull { MessageDigest.isEqual(codes.code(factor.secret, it).encodeToByteArray(), offered) }
    }

    companion object {
        const val DIGITS = 6
        const val PERIOD_SECONDS = 30
        const val DRIFT_STEPS = 1L
    }
}
