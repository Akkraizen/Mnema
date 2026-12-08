package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
class SecondFactorCode(val code: String) {
    override fun toString(): String = "SecondFactorCode"
}
