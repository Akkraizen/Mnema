package dev.akkraizen.mnema.core.ssh

import dev.akkraizen.mnema.core.common.MnemaException

sealed class SshKeyException(message: String) : MnemaException(message) {
    class Malformed : SshKeyException("The SSH private key could not be read")

    class Encrypted : SshKeyException("The SSH private key is protected with a passphrase")

    class Unsupported : SshKeyException("The SSH key type is not supported")
}
