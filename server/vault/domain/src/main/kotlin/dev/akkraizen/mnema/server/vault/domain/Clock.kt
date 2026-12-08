package dev.akkraizen.mnema.server.vault.domain

fun interface Clock {
    fun nowMillis(): Long
}
