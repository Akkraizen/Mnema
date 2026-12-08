package dev.akkraizen.mnema.infra.crypto.sodium

import com.ionspin.kotlin.crypto.hash.Hash
import dev.akkraizen.mnema.core.crypto.HashStream

internal class SodiumSha256Stream : HashStream {
    private val state = Hash.sha256Init()
    private var finished = false

    override fun update(chunk: ByteArray, length: Int) {
        check(!finished) { "The hash is already finished" }
        require(length in 0..chunk.size) { "Length is outside the chunk" }
        if (length == 0) return
        val part = if (length == chunk.size) chunk else chunk.copyOf(length)
        Hash.sha256Update(state, part.asUByteArray())
    }

    override fun finish(): ByteArray {
        check(!finished) { "The hash is already finished" }
        finished = true
        return Hash.sha256Final(state).asByteArray()
    }
}
