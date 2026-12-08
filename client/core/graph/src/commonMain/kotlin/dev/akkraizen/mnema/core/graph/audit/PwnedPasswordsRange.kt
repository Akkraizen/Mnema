package dev.akkraizen.mnema.core.graph.audit

interface PwnedPasswordsRange {
    suspend fun suffixes(prefix: String): Map<String, Int>
}
