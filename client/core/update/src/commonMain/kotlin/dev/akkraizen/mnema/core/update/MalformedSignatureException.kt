package dev.akkraizen.mnema.core.update

import dev.akkraizen.mnema.core.common.MnemaException

class MalformedSignatureException : MnemaException("The release signature is malformed")
