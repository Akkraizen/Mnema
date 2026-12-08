package dev.akkraizen.mnema.ui.main

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal class MainNavigator(private val onLeave: (Destination) -> Unit) {
    var stack by mutableStateOf(BackStack.of(Destination.LIST))
        private set
    var forward by mutableStateOf(true)
        private set

    val current: Destination
        get() = stack.current

    fun open(target: Destination) = go(stack.navigate(target))

    fun back() = go(stack.back())

    fun backToList() = go(stack.reset())

    fun replaceCurrent(target: Destination) = go(stack.back().navigate(target))

    private fun go(next: BackStack<Destination>) {
        val previous = stack
        if (next == previous) return
        forward = previous.isForwardTo(next)
        stack = next
        previous.leftBy(next).forEach(onLeave)
    }
}
