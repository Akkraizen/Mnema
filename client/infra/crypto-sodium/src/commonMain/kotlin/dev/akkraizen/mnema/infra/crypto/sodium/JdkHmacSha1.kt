package dev.akkraizen.mnema.infra.crypto.sodium

internal expect fun jdkHmacSha1(key: ByteArray, message: ByteArray): ByteArray
