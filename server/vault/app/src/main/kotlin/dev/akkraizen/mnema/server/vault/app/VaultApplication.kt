package dev.akkraizen.mnema.server.vault.app

import dev.akkraizen.mnema.server.vault.api.vaultApi
import dev.akkraizen.mnema.server.vault.data.ExposedAccountRepository
import dev.akkraizen.mnema.server.vault.data.ExposedDeviceRepository
import dev.akkraizen.mnema.server.vault.data.ExposedRecordRepository
import dev.akkraizen.mnema.server.vault.data.ExposedReminderRepository
import dev.akkraizen.mnema.server.vault.data.ExposedAttachmentRepository
import dev.akkraizen.mnema.server.vault.domain.AttachmentService
import dev.akkraizen.mnema.server.vault.data.NtfyNotifier
import dev.akkraizen.mnema.server.vault.domain.ReminderService
import dev.akkraizen.mnema.server.vault.domain.SecurityAlerts
import io.ktor.server.application.log
import kotlin.time.Duration.Companion.minutes
import dev.akkraizen.mnema.server.vault.data.ExposedSecondFactorRepository
import dev.akkraizen.mnema.server.vault.data.SodiumSecrets
import dev.akkraizen.mnema.server.vault.domain.SecondFactorService
import dev.akkraizen.mnema.server.vault.data.VaultDatabase
import dev.akkraizen.mnema.server.vault.domain.AuthService
import dev.akkraizen.mnema.server.vault.domain.VaultService
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import kotlinx.coroutines.runBlocking
import kotlin.time.Duration.Companion.hours

fun main() {
    val config = VaultConfig.fromEnvironment(System.getenv())
    val database = VaultDatabase.connect(config.databaseUrl, config.databaseUser, config.databasePassword)
    val secrets = runBlocking { SodiumSecrets.initialize() }
    embeddedServer(Netty, port = config.port) { vaultModule(config, database, secrets) }.start(wait = true)
}

fun Application.vaultModule(config: VaultConfig, database: VaultDatabase, secrets: SodiumSecrets) {
    val clock = { System.currentTimeMillis() }
    val accounts = ExposedAccountRepository(database)
    val devices = ExposedDeviceRepository(database)
    val vault = VaultService(accounts, ExposedRecordRepository(database), secrets, clock)
    if (config.behindProxy) install(XForwardedHeaders)
    install(CallLogging)
    install(RequestBodyLimit) { bodyLimit { config.maxBodyBytes } }
    val notifier = config.ntfyUrl?.let { NtfyNotifier(it, config.ntfyToken) }
    val reminders = ReminderService(ExposedReminderRepository(database), notifier, clock)
    val alerts = notifier?.let { SecurityAlerts(it, clock, this) { error -> log.warn("Security alert failed: {}", error.javaClass.simpleName) } }
    val secondFactor = SecondFactorService(ExposedSecondFactorRepository(database), secrets, clock)
    vaultApi(
        AuthService(accounts, devices, devices, secrets, secrets, clock, secondFactor, config.setupToken, alerts),
        vault,
        reminders,
        secondFactor,
        AttachmentService(ExposedAttachmentRepository(database)),
        config.signInAttemptsPerMinute,
    )
    repeatEvery(1.minutes, { error -> log.warn("Reminder delivery failed: {}", error.javaClass.simpleName) }) {
        reminders.deliverDue()
    }
    repeatEvery(24.hours, { error -> log.warn("Tombstone purge failed: {}", error.javaClass.simpleName) }) {
        vault.purgeTombstones()
    }
}
