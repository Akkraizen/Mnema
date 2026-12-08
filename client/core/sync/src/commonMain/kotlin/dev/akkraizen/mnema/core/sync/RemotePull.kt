package dev.akkraizen.mnema.core.sync

class RemotePull(val records: List<RemoteRecord>, val revision: Long, val complete: Boolean, val hasMore: Boolean)
