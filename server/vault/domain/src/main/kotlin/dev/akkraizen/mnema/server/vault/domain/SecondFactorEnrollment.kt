package dev.akkraizen.mnema.server.vault.domain

class SecondFactorEnrollment(val secret: ByteArray, val digits: Int, val periodSeconds: Int) {
    override fun toString(): String = "SecondFactorEnrollment(digits=$digits, periodSeconds=$periodSeconds)"
}
