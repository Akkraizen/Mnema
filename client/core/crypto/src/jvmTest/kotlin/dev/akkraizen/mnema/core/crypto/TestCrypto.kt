package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking

internal val testCrypto: Crypto by lazy { runBlocking { SodiumCrypto.initialize() } }

internal fun secretOf(text: String): SecretBytes = SecretBytes.copyOf(text.encodeToByteArray())

internal fun passwordOf(text: String): SecretChars = SecretChars.copyOf(text.toCharArray())

internal fun SecretBytes.text(): String = read { it.decodeToString() }

internal fun SymmetricKey.bytes(): ByteArray = read { it.copyOf() }
