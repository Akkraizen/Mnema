package dev.akkraizen.mnema.ui.main

internal data class BackStack<T>(val entries: List<T>) {
    init {
        require(entries.isNotEmpty())
    }

    val current: T get() = entries.last()
    val canGoBack: Boolean get() = entries.size > 1

    fun navigate(target: T): BackStack<T> {
        val existing = entries.indexOf(target)
        return if (existing >= 0) BackStack(entries.subList(0, existing + 1).toList()) else BackStack(entries + target)
    }

    fun back(): BackStack<T> = if (canGoBack) BackStack(entries.dropLast(1)) else this

    fun reset(): BackStack<T> = BackStack(listOf(entries.first()))

    fun leftBy(next: BackStack<T>): Set<T> = entries.toSet() - next.entries.toSet()

    fun isForwardTo(next: BackStack<T>): Boolean = next.entries.size >= entries.size

    companion object {
        fun <T> of(root: T): BackStack<T> = BackStack(listOf(root))
    }
}
