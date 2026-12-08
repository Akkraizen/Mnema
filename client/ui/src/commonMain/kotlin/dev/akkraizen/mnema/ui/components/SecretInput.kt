package dev.akkraizen.mnema.ui.components

import dev.akkraizen.mnema.core.common.SecretChars

internal fun String.toSecretChars(): SecretChars = SecretChars.takeOwnership(toCharArray())
