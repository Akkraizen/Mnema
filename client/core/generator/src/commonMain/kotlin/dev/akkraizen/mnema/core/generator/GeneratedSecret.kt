package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.model.Secret

class GeneratedSecret(val secret: Secret, val entropyBits: Double) {
    override fun toString(): String = "GeneratedSecret(entropyBits=$entropyBits)"
}
