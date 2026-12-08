package dev.akkraizen.mnema.app.android

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.content.IntentSender
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.infra.autofill.AppLinkVerifier
import dev.akkraizen.mnema.infra.autofill.AutofillSessionProvider
import org.koin.core.context.GlobalContext
import dev.akkraizen.mnema.app.shell.bootstrap
import dev.akkraizen.mnema.app.shell.jvmPlatformModule
import dev.akkraizen.mnema.app.shell.mnemaModules
import dev.akkraizen.mnema.core.vault.Clipboard
import dev.akkraizen.mnema.core.vault.DeviceKeyStore
import dev.akkraizen.mnema.infra.clipboard.AndroidClipboard
import dev.akkraizen.mnema.core.vault.BackupFolder
import dev.akkraizen.mnema.infra.database.FileBackupFolder
import dev.akkraizen.mnema.infra.database.FileAttachmentStore
import dev.akkraizen.mnema.core.vault.AttachmentStore
import dev.akkraizen.mnema.infra.database.createAndroidVaultDatabase
import java.io.File
import dev.akkraizen.mnema.infra.keystore.android.AndroidDeviceKeyStore
import dev.akkraizen.mnema.infra.keystore.android.BiometricPromptText
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class MnemaApplication : Application(), AutofillSessionProvider {
    private val foreground = ForegroundActivity()

    override val autofillSession: VaultSession
        get() = GlobalContext.get().get()

    override val appLinkVerifier: AppLinkVerifier by lazy { AppLinkVerifier(this, GlobalContext.get().get<Crypto>()) }

    override fun unlockIntentSender(): IntentSender {
        val intent = Intent(this, AutofillUnlockActivity::class.java)
        return PendingIntent.getActivity(this, UNLOCK_REQUEST, intent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_CANCEL_CURRENT).intentSender
    }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(foreground)
        val koin = startKoin {
            androidContext(this@MnemaApplication)
            modules(mnemaModules(androidModule()))
        }.koin
        koin.bootstrap()
    }

    private fun androidModule() = module {
        includes(jvmPlatformModule)
        single { createAndroidVaultDatabase(androidContext()) }
        single<BackupFolder> { FileBackupFolder(File(androidContext().filesDir, "backups")) }
        single<AttachmentStore> { FileAttachmentStore(File(androidContext().filesDir, "attachments")) }
        single<Clipboard> { AndroidClipboard(androidContext()) }
        single<DeviceKeyStore> {
            AndroidDeviceKeyStore(androidContext(), { foreground.activity }) {
                BiometricPromptText(
                    title = getString(R.string.biometric_title),
                    subtitle = getString(R.string.biometric_subtitle),
                    cancel = getString(R.string.biometric_cancel),
                )
            }
        }
    }

    private companion object {
        const val UNLOCK_REQUEST = 1
    }
}
