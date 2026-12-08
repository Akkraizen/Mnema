package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BackupFuzzTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @Test
    fun `a mutated backup is rejected only as corrupted and never breaks verification`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        session.addItems(listOf(ImportedItem(Login("Почта", password = Secret.fromText("p1"))), ImportedItem(Login("Банк"))))
        val backup = session.exportBackup()
        assertEquals(BackupVerification.VERIFIED, session.verifyBackup(backup))
        ByteMutations.rejectOnlyWith<VaultException.Corrupted>(backup) { VaultBackup.decode(it) }
        for (input in ByteMutations.of(backup)) session.verifyBackup(input)
    }
}
