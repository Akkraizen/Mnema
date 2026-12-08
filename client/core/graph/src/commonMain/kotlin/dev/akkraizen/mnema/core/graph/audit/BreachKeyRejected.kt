package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.common.MnemaException

class BreachKeyRejected : MnemaException("The breach service refused the API key")
