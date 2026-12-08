package dev.akkraizen.mnema.core.graph.audit

object TwoFactorDirectorySnapshot {
    const val SOURCE = ""

    val entries: Sequence<String>
        get() = PARTS.asSequence().flatMap { it.splitToSequence(' ') }.filter(String::isNotEmpty)

    private val PARTS = listOf<String>()
}
