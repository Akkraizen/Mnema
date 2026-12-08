package dev.akkraizen.mnema.infra.autofill

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.vault.AssetLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

class AppLinkVerifier(private val context: Context, private val crypto: Crypto, private val now: () -> Long = System::currentTimeMillis) {
    private class Cached(val statements: String?, val fetchedAtMillis: Long)

    private val cache = ConcurrentHashMap<String, Cached>()

    suspend fun verifiedHosts(packageName: String, hosts: Collection<String>): Set<String> {
        val fingerprints = fingerprints(packageName)
        if (fingerprints.isEmpty() || hosts.isEmpty()) return emptySet()
        return withTimeoutOrNull(TOTAL_TIMEOUT_MILLIS) {
            coroutineScope {
                hosts.take(MAX_HOSTS).map { host ->
                    async { host.takeIf { statements(it)?.let { json -> AssetLinks.allows(json, packageName, fingerprints) } == true } }
                }.awaitAll().filterNotNull().toSet()
            }
        }.orEmpty()
    }

    private fun fingerprints(packageName: String): Set<String> = try {
        signatures(packageName).map { AssetLinks.format(crypto.sha256(it.toByteArray())) }.toSet()
    } catch (error: PackageManager.NameNotFoundException) {
        emptySet()
    }

    @Suppress("DEPRECATION")
    private fun signatures(packageName: String): List<Signature> {
        val manager = context.packageManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return manager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures.orEmpty().toList()
        }
        val signing = manager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo ?: return emptyList()
        val certificates = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        return certificates.orEmpty().toList()
    }

    private suspend fun statements(host: String): String? {
        val cached = cache[host]
        if (cached != null && now() - cached.fetchedAtMillis < CACHE_MILLIS) return cached.statements
        val fetched = withContext(Dispatchers.IO) { fetch(host) }
        cache[host] = Cached(fetched, now())
        return fetched
    }

    private fun fetch(host: String): String? = try {
        val connection = URL("https://$host${AssetLinks.PATH}").openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.useCaches = false
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                connection.inputStream.use { stream ->
                    val bytes = stream.readNBytesCompat(MAX_BYTES + 1)
                    if (bytes.size > MAX_BYTES) null else bytes.decodeToString()
                }
            }
        } finally {
            connection.disconnect()
        }
    } catch (error: IOException) {
        null
    } catch (error: IllegalArgumentException) {
        null
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (output.size() < limit) {
            val read = read(buffer, 0, minOf(buffer.size, limit - output.size()))
            if (read < 0) break
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 2_000
        const val TOTAL_TIMEOUT_MILLIS = 3_000L
        const val CACHE_MILLIS = 24 * 60 * 60 * 1000L
        const val MAX_HOSTS = 8
        const val MAX_BYTES = 128 * 1024
        const val BUFFER_BYTES = 8 * 1024
    }
}
