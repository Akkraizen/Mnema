package dev.akkraizen.mnema.core.browser

data class PasskeyApproval(val kind: Kind, val rpId: String, val accounts: List<String>) {
    enum class Kind {
        CREATE,
        SIGN_IN,
    }
}
