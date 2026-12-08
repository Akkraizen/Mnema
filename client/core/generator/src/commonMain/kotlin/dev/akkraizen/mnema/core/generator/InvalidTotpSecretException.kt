package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.common.MnemaException

class InvalidTotpSecretException : MnemaException("The TOTP secret is not valid Base32")
