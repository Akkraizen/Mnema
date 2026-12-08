package dev.akkraizen.mnema.core.common

fun interface TimeProvider {
    fun nowMillis(): Long
}
