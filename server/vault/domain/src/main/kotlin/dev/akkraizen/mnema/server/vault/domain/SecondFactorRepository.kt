package dev.akkraizen.mnema.server.vault.domain

interface SecondFactorRepository {
    suspend fun find(): SecondFactor?

    suspend fun savePending(secret: ByteArray): Boolean

    suspend fun enable(step: Long): Boolean

    suspend fun claimStep(step: Long): Boolean

    suspend fun delete()
}
