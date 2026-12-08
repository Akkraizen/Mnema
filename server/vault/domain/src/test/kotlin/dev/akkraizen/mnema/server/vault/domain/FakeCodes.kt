package dev.akkraizen.mnema.server.vault.domain

class FakeCodes : OneTimeCodes {
    override fun newSecret(): ByteArray = ByteArray(32) { 9 }

    override fun code(secret: ByteArray, step: Long): String = (step % 1_000_000).toString().padStart(6, '0')
}
