package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.MnemaException

class TravelException(val failure: TravelFailure) : MnemaException("travel mode: ${failure.name.lowercase()}")
