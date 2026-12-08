package dev.akkraizen.mnema.infra.crypto.sodium

import java.security.MessageDigest

internal actual fun jdkSha1(message: ByteArray): ByteArray = MessageDigest.getInstance("SHA-1").digest(message)
