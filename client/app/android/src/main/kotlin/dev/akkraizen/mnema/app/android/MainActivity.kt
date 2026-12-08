package dev.akkraizen.mnema.app.android

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.ui.MnemaApp
import org.koin.android.ext.android.inject

class MainActivity : FragmentActivity() {
    private val session: VaultSession by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent { MnemaApp() }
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
