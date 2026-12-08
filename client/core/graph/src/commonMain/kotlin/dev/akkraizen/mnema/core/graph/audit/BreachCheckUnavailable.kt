package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.common.MnemaException

class BreachCheckUnavailable(reason: String) : MnemaException("The breach check is not available: $reason")
