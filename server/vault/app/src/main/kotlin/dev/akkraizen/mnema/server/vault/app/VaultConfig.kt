package dev.akkraizen.mnema.server.vault.app

data class VaultConfig(
    val port: Int = DEFAULT_PORT,
    val databaseUrl: String,
    val databaseUser: String,
    val databasePassword: String,
    val setupToken: String? = null,
    val behindProxy: Boolean = true,
    val signInAttemptsPerMinute: Int = DEFAULT_SIGN_IN_ATTEMPTS,
    val maxBodyBytes: Long = DEFAULT_MAX_BODY_BYTES,
    val ntfyUrl: String? = null,
    val ntfyToken: String? = null,
) {
    override fun toString(): String = "VaultConfig(port=$port, behindProxy=$behindProxy, setupOpen=${setupToken != null}, ntfy=${ntfyUrl != null})"

    companion object {
        const val DEFAULT_PORT = 8080
        const val DEFAULT_SIGN_IN_ATTEMPTS = 10
        const val DEFAULT_MAX_BODY_BYTES = 64L * 1024 * 1024

        fun fromEnvironment(environment: Map<String, String>): VaultConfig {
            fun value(name: String): String? = environment["MNEMA_$name"]?.trim()?.takeIf { it.isNotEmpty() }
            fun required(name: String): String = value(name) ?: throw IllegalArgumentException("MNEMA_$name is not set")
            fun number(name: String): Long? = value(name)?.let { it.toLongOrNull() ?: throw IllegalArgumentException("MNEMA_$name is not a number") }
            return VaultConfig(
                port = number("PORT")?.toInt() ?: DEFAULT_PORT,
                databaseUrl = required("DATABASE_URL"),
                databaseUser = required("DATABASE_USER"),
                databasePassword = required("DATABASE_PASSWORD"),
                setupToken = value("SETUP_TOKEN"),
                behindProxy = value("BEHIND_PROXY")?.toBooleanStrictOrNull() ?: true,
                signInAttemptsPerMinute = number("SIGN_IN_ATTEMPTS_PER_MINUTE")?.toInt() ?: DEFAULT_SIGN_IN_ATTEMPTS,
                maxBodyBytes = number("MAX_BODY_BYTES") ?: DEFAULT_MAX_BODY_BYTES,
                ntfyUrl = value("NTFY_URL")?.also { require(it.startsWith("https://") || it.startsWith("http://")) { "MNEMA_NTFY_URL must be an http or https address" } },
                ntfyToken = value("NTFY_TOKEN"),
            )
        }
    }
}
