package dev.akkraizen.mnema.core.crypto

data class PasswordHashParameters(val opsLimit: Long, val memLimitBytes: Long) {
    val isAcceptableForVault: Boolean
        get() = opsLimit in DEFAULT.opsLimit..MAXIMUM.opsLimit && memLimitBytes in DEFAULT.memLimitBytes..MAXIMUM.memLimitBytes

    companion object {
        private const val MEBIBYTE = 1024L * 1024L

        val DEFAULT = PasswordHashParameters(opsLimit = 3, memLimitBytes = 64 * MEBIBYTE)
        val MAXIMUM = PasswordHashParameters(opsLimit = 16, memLimitBytes = 1024 * MEBIBYTE)
    }
}
