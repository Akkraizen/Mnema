package dev.akkraizen.mnema.server.vault.domain

class FakeSecrets : SecretHasher, TokenFactory {
    private var counter = 0

    override fun hash(secret: ByteArray): String = "hash:" + secret.joinToString(",")

    override fun verify(hash: String, secret: ByteArray): Boolean = hash == hash(secret)

    override fun newToken(): String = "token-${++counter}"

    override fun newDeviceId(): String = "device-${++counter}"

    override fun digest(token: String): String = "digest:$token"
}
