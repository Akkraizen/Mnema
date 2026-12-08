package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.common.MnemaException

class ExtensionInstallException(val failure: ExtensionInstallFailure, cause: Throwable? = null) : MnemaException("Browser extension setup failed: $failure", cause)
