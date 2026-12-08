package dev.akkraizen.mnema.core.ssh

data class SshAgentEndpoint(val address: String?) {
    val available: Boolean
        get() = address != null

    companion object {
        val NONE = SshAgentEndpoint(null)
    }
}
