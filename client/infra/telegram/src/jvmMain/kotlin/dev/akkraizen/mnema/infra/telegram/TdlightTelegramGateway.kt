package dev.akkraizen.mnema.infra.telegram

import dev.akkraizen.mnema.core.rotation.TelegramApiCredentials
import dev.akkraizen.mnema.core.rotation.TelegramConnection
import dev.akkraizen.mnema.core.rotation.TelegramException
import dev.akkraizen.mnema.core.rotation.TelegramGateway
import dev.akkraizen.mnema.core.rotation.TelegramSessionData
import it.tdlight.Init
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

class TdlightTelegramGateway internal constructor(private val useTestDc: Boolean) : TelegramGateway {
    constructor() : this(useTestDc = false)

    override val isSupported: Boolean by lazy {
        try {
            Init.init()
            true
        } catch (error: Throwable) {
            false
        }
    }

    override suspend fun open(credentials: TelegramApiCredentials, session: TelegramSessionData): TelegramConnection {
        if (!isSupported) throw TelegramException.Unsupported()
        return withContext(Dispatchers.IO) {
            val directory = privateDirectory()
            try {
                session.files.read { SessionArchive.unpack(it, directory) }
                val key = session.databaseKey.read { it.copyOf() }
                val apiHash = credentials.apiHash.read { it.decodeToString() }
                TdlightConnection(directory, key, credentials.apiId, apiHash, useTestDc).also { it.start() }
            } catch (error: Throwable) {
                SessionArchive.wipe(directory)
                throw error
            }
        }
    }

    private fun privateDirectory() = try {
        Files.createTempDirectory("mnema-td-", PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")))
    } catch (error: UnsupportedOperationException) {
        Files.createTempDirectory("mnema-td-")
    }
}
