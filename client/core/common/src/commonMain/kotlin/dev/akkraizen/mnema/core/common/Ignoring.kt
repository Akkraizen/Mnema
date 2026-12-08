package dev.akkraizen.mnema.core.common

import kotlin.reflect.KClass

inline fun ignoring(vararg expected: KClass<out Throwable>, action: () -> Unit) {
    try {
        action()
    } catch (error: Throwable) {
        if (expected.none { it.isInstance(error) }) throw error
    }
}
