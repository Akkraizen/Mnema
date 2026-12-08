package dev.akkraizen.mnema.server.vault.domain

class PullResult(val records: List<StoredRecord>, val revision: Long, val complete: Boolean)
