package dev.akkraizen.mnema.infra.autofill

import android.content.IntentSender
import dev.akkraizen.mnema.core.vault.VaultSession

interface AutofillSessionProvider {
    val autofillSession: VaultSession

    val appLinkVerifier: AppLinkVerifier

    fun unlockIntentSender(): IntentSender
}
