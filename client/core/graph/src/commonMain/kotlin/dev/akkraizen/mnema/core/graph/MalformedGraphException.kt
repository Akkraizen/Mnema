package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.common.MnemaException

class MalformedGraphException(reason: String) : MnemaException("Account graph could not be read: $reason")
