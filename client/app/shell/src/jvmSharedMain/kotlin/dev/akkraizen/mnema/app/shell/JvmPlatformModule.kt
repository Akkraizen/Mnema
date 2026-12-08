package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.common.SystemTimeProvider
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import org.koin.dsl.module

val jvmPlatformModule = module {
    single<Crypto> { runBlocking { SodiumCrypto.initialize() } }
    single<TimeProvider> { SystemTimeProvider }
}
