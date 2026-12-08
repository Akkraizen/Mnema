package dev.akkraizen.mnema.infra.keystore.android

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.vault.DeviceKeyException
import dev.akkraizen.mnema.core.vault.DeviceKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AndroidDeviceKeyStore(
    private val context: Context,
    private val activity: () -> FragmentActivity?,
    private val promptText: () -> BiometricPromptText,
) : DeviceKeyStore {
    override suspend fun isAvailable(): Boolean =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    override suspend fun seal(secret: SecretBytes): ByteArray {
        delete()
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, createKey()) }
        val authorized = authenticate(cipher)
        val ciphertext = secret.read { authorized.doFinal(it) }
        val iv = authorized.iv
        return byteArrayOf(iv.size.toByte()) + iv + ciphertext
    }

    override suspend fun open(sealed: ByteArray): SecretBytes {
        val key = existingKey() ?: throw DeviceKeyException.Invalidated()
        val ivLength = sealed.firstOrNull()?.toInt() ?: throw DeviceKeyException.Invalidated()
        if (ivLength <= 0 || sealed.size <= 1 + ivLength) throw DeviceKeyException.Invalidated()
        val iv = sealed.copyOfRange(1, 1 + ivLength)
        val cipher = try {
            Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv)) }
        } catch (error: KeyPermanentlyInvalidatedException) {
            throw DeviceKeyException.Invalidated()
        }
        val authorized = authenticate(cipher)
        return try {
            SecretBytes.takeOwnership(authorized.doFinal(sealed, 1 + ivLength, sealed.size - 1 - ivLength))
        } catch (error: AEADBadTagException) {
            throw DeviceKeyException.Invalidated()
        }
    }

    override suspend fun delete() {
        keyStore().deleteEntry(ALIAS)
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }

    private fun existingKey(): SecretKey? = keyStore().getKey(ALIAS, null) as? SecretKey

    private fun createKey(): SecretKey {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return generateKey(strongBox = true)
            } catch (error: StrongBoxUnavailableException) {
                return generateKey(strongBox = false)
            }
        }
        return generateKey(strongBox = false)
    }

    private fun generateKey(strongBox: Boolean): SecretKey {
        val builder = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_BITS)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            requireBiometricForEveryUse(builder)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) builder.setIsStrongBoxBacked(strongBox)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE).apply { init(builder.build()) }.generateKey()
    }

    @Suppress("DEPRECATION")
    private fun requireBiometricForEveryUse(builder: KeyGenParameterSpec.Builder) {
        builder.setUserAuthenticationValidityDurationSeconds(-1)
    }

    private suspend fun authenticate(cipher: Cipher): Cipher = withContext(Dispatchers.Main) {
        val host = activity() ?: throw DeviceKeyException.Unavailable()
        val text = promptText()
        suspendCancellableCoroutine { continuation ->
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authorized = result.cryptoObject?.cipher
                    if (!continuation.isActive) return
                    if (authorized == null) {
                        continuation.resumeWithException(DeviceKeyException.Failed("no cipher was returned"))
                    } else {
                        continuation.resume(authorized)
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (!continuation.isActive) return
                    val error = if (errorCode in CANCEL_CODES) DeviceKeyException.Cancelled() else DeviceKeyException.Failed("error $errorCode")
                    continuation.resumeWithException(error)
                }
            }
            val prompt = BiometricPrompt(host, ContextCompat.getMainExecutor(host), callback)
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(text.title)
                .setSubtitle(text.subtitle)
                .setNegativeButtonText(text.cancel)
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
            continuation.invokeOnCancellation { prompt.cancelAuthentication() }
        }
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val ALIAS = "mnema-device-unlock"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
        val CANCEL_CODES = setOf(
            BiometricPrompt.ERROR_CANCELED,
            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        )
    }
}
