package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.common.TimeProvider

class FakeTimeProvider(var nowMillis: Long = 1_700_000_000_000) : TimeProvider {
    override fun nowMillis(): Long = nowMillis

    fun advanceBy(millis: Long) {
        nowMillis += millis
    }
}
