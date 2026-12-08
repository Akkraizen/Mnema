package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class HeaderUpdate(
    val header: String,
    val baseRevision: Long,
    val prelogin: PreloginResponse,
    val currentAuthKey: String? = null,
    val newAuthKey: String? = null,
) {
    override fun toString(): String = "HeaderUpdate(baseRevision=$baseRevision)"
}
