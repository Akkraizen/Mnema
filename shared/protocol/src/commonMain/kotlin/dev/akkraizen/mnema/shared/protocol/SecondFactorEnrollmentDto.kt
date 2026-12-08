package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
class SecondFactorEnrollmentDto(val secret: String, val algorithm: String, val digits: Int, val periodSeconds: Int) {
    override fun toString(): String = "SecondFactorEnrollmentDto(algorithm=$algorithm, digits=$digits, periodSeconds=$periodSeconds)"
}
