package dev.akkraizen.mnema.core.model

import dev.akkraizen.mnema.core.common.MnemaException

class MalformedItemException(reason: String) : MnemaException("Item could not be read: $reason")
