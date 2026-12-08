package dev.akkraizen.mnema.server.vault.domain

class PushResult(val applied: Map<String, Long>, val conflicts: List<StoredRecord>, val revision: Long)
