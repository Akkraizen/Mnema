package dev.akkraizen.mnema.app.android

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.autofill.AutofillResponses
import dev.akkraizen.mnema.infra.autofill.AutofillSessionProvider
import dev.akkraizen.mnema.ui.MnemaApp
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class AutofillUnlockActivity : FragmentActivity() {
    private val session: VaultSession by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent { MnemaApp() }
        lifecycleScope.launch {
            val unlocked = session.state.filterIsInstance<VaultState.Unlocked>().first()
            val verifier = (application as AutofillSessionProvider).appLinkVerifier
            val result = AutofillResponses.authenticationResult(this@AutofillUnlockActivity, intent, unlocked, verifier)
            if (result != null) setResult(Activity.RESULT_OK, result) else setResult(Activity.RESULT_CANCELED)
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        session.onForeground()
    }

    override fun onStop() {
        super.onStop()
        session.onBackground()
    }
}
