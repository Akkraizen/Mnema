package dev.akkraizen.mnema.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal fun <T : Any> rememberLatestNonNull(value: T?): T? {
    val holder = remember { LatestValue<T>() }
    if (value != null) holder.value = value
    return holder.value
}

private class LatestValue<T : Any> {
    var value: T? = null

    override fun toString(): String = "LatestValue"
}
