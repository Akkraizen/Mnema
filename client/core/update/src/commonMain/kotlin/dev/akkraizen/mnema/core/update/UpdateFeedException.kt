package dev.akkraizen.mnema.core.update

import dev.akkraizen.mnema.core.common.MnemaException

class UpdateFeedException(message: String, cause: Throwable? = null) : MnemaException(message, cause)
