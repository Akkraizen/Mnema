package dev.akkraizen.mnema.server.vault.domain

class InMemorySecondFactors : SecondFactorRepository {
    private var factor: SecondFactor? = null

    override suspend fun find(): SecondFactor? = factor

    override suspend fun savePending(secret: ByteArray): Boolean {
        if (factor?.enabled == true) return false
        factor = SecondFactor(secret, enabled = false, lastUsedStep = Long.MIN_VALUE)
        return true
    }

    override suspend fun enable(step: Long): Boolean {
        val current = factor?.takeIf { !it.enabled } ?: return false
        factor = SecondFactor(current.secret, enabled = true, lastUsedStep = step)
        return true
    }

    override suspend fun claimStep(step: Long): Boolean {
        val current = factor ?: return false
        if (step <= current.lastUsedStep) return false
        factor = SecondFactor(current.secret, current.enabled, step)
        return true
    }

    override suspend fun delete() {
        factor = null
    }
}
