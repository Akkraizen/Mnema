package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.crypto.RecordId

class RemotePush(val applied: Map<RecordId, Long>, val conflicts: List<RemoteRecord>)
