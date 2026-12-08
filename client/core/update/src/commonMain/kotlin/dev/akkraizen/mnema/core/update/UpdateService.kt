package dev.akkraizen.mnema.core.update

import dev.akkraizen.mnema.core.common.DispatcherProvider
import dev.akkraizen.mnema.core.crypto.Crypto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class UpdateService(
    private val current: AppVersion,
    private val verifier: ReleaseVerifier,
    private val feed: ReleaseFeed,
    private val staging: UpdateStaging,
    private val installer: UpdateInstaller,
    private val trust: InstallerTrust,
    private val crypto: Crypto,
    private val dispatchers: DispatcherProvider,
) : Updates {
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private var ready: InstallerRelease? = null

    override val currentVersion: String = current.toString()

    override val state: StateFlow<UpdateState> = mutableState.asStateFlow()

    override suspend fun check() {
        if (!mutex.tryLock()) return
        try {
            val outcome = attempt { refresh() }
            val staged = ready
            mutableState.value = if (outcome is UpdateState.Failed && staged != null) UpdateState.Ready(staged.version.toString()) else outcome
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun installNow(): Boolean {
        if (!install(restartAfterwards = true)) return false
        installer.quitApplication()
        return true
    }

    override suspend fun installOnExit(): Boolean = install(restartAfterwards = false)

    private suspend fun install(restartAfterwards: Boolean): Boolean = mutex.withLock {
        val release = ready ?: return@withLock false
        val file = withContext(dispatchers.storage) { staging.existing(release.fileName)?.takeIf { matches(it, release) } }
            ?: return@withLock refuse(UpdateFailure.BAD_CHECKSUM)
        if (!withContext(dispatchers.storage) { trust.accepts(file) }) {
            file.delete()
            return@withLock refuse(UpdateFailure.UNTRUSTED_PUBLISHER)
        }
        installer.start(file, restartAfterwards)
        true
    }

    private fun refuse(failure: UpdateFailure): Boolean {
        ready = null
        mutableState.value = UpdateState.Failed(failure)
        return false
    }

    private suspend fun refresh(): UpdateState {
        val previous = mutableState.value
        if (previous !is UpdateState.Ready) mutableState.value = UpdateState.Checking
        val release = latestRelease()
        if (release.version <= current) {
            ready = null
            withContext(dispatchers.storage) { staging.clear() }
            return UpdateState.UpToDate(release.version.toString())
        }
        if (ready?.version == release.version) return UpdateState.Ready(release.version.toString())
        return withContext(dispatchers.storage) { stage(release) }
    }

    private suspend fun latestRelease(): InstallerRelease {
        val checksums = feed.fetch(CHECKSUMS, MAX_CHECKSUMS_BYTES)
        val signature = feed.fetch(SIGNATURE, MAX_SIGNATURE_BYTES)
        if (!verifier.verify(checksums, signature.decodeToString())) throw Rejected(UpdateFailure.BAD_SIGNATURE)
        return InstallerRelease.windows(ReleaseChecksums.parse(checksums.decodeToString())) ?: throw Rejected(UpdateFailure.NO_INSTALLER)
    }

    private suspend fun stage(release: InstallerRelease): UpdateState {
        val version = release.version.toString()
        val existing = staging.existing(release.fileName)
        if (existing != null && matches(existing, release)) return trusted(existing, release)
        staging.clear()
        val file = staging.create(release.fileName)
        mutableState.value = UpdateState.Downloading(version, 0, null)
        try {
            feed.download(release.fileName, file) { received, total -> mutableState.value = UpdateState.Downloading(version, received, total) }
        } catch (error: Throwable) {
            file.delete()
            throw error
        }
        if (!matches(file, release)) {
            file.delete()
            throw Rejected(UpdateFailure.BAD_CHECKSUM)
        }
        return trusted(file, release)
    }

    private fun trusted(file: UpdateFile, release: InstallerRelease): UpdateState {
        if (!trust.accepts(file)) {
            file.delete()
            throw Rejected(UpdateFailure.UNTRUSTED_PUBLISHER)
        }
        return markReady(release)
    }

    private fun markReady(release: InstallerRelease): UpdateState {
        ready = release
        return UpdateState.Ready(release.version.toString())
    }

    private fun matches(file: UpdateFile, release: InstallerRelease): Boolean {
        val digest = crypto.sha256Stream()
        file.read { chunk, length -> digest.update(chunk, length) }
        return digest.finish().contentEquals(release.sha256)
    }

    private suspend fun attempt(block: suspend () -> UpdateState): UpdateState = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Rejected) {
        UpdateState.Failed(error.failure)
    } catch (error: UpdateFeedException) {
        UpdateState.Failed(UpdateFailure.NETWORK)
    } catch (error: Exception) {
        UpdateState.Failed(UpdateFailure.STORAGE)
    }

    private class Rejected(val failure: UpdateFailure) : Exception(failure.name)

    companion object {
        const val CHECKSUMS = "SHA256SUMS"
        const val SIGNATURE = "SHA256SUMS.sig"
        private const val MAX_CHECKSUMS_BYTES = 64 * 1024
        private const val MAX_SIGNATURE_BYTES = 16 * 1024
    }
}
