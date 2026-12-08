package dev.akkraizen.mnema.server.vault.data

import dev.akkraizen.mnema.server.vault.domain.AlertNotifier
import dev.akkraizen.mnema.server.vault.domain.Notifier
import dev.akkraizen.mnema.server.vault.domain.SecurityAlert
import kotlinx.coroutines.future.await
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class NtfyNotifier(private val topicUrl: String, private val token: String?) : Notifier, AlertNotifier {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(TIMEOUT_SECONDS)).build()

    override suspend fun notifyExpiry() = send(EXPIRY_TAGS, DEFAULT_PRIORITY, EXPIRY_MESSAGE)

    override suspend fun alert(alert: SecurityAlert) = when (alert) {
        SecurityAlert.DEVICE_WAITING -> send(DEVICE_TAGS, HIGH_PRIORITY, DEVICE_MESSAGE)
        SecurityAlert.SIGN_IN_FAILED -> send(FAILED_TAGS, HIGH_PRIORITY, FAILED_MESSAGE)
    }

    private suspend fun send(tags: String, priority: String, message: String) {
        val request = HttpRequest.newBuilder(URI.create(topicUrl))
            .timeout(Duration.ofSeconds(TIMEOUT_SECONDS))
            .header("Title", TITLE)
            .header("Tags", tags)
            .header("Priority", priority)
            .apply { token?.let { header("Authorization", "Bearer $it") } }
            .POST(HttpRequest.BodyPublishers.ofString(message))
            .build()
        val response = client.sendAsync(request, HttpResponse.BodyHandlers.discarding()).await()
        check(response.statusCode() in 200..299) { "ntfy answered ${response.statusCode()}" }
    }

    override fun toString(): String = "NtfyNotifier(***)"

    private companion object {
        const val TIMEOUT_SECONDS = 15L
        const val TITLE = "Mnema"
        const val DEFAULT_PRIORITY = "default"
        const val HIGH_PRIORITY = "high"
        const val EXPIRY_TAGS = "hourglass"
        const val DEVICE_TAGS = "iphone,warning"
        const val FAILED_TAGS = "no_entry,warning"
        const val EXPIRY_MESSAGE = "Скоро истекает срок одной из записей. Откройте Mnema, раздел «Сроки»."
        const val DEVICE_MESSAGE = "Новое устройство вошло с мастер-паролем и ждёт подтверждения. Если это не вы, не подтверждайте его и смените мастер-пароль."
        const val FAILED_MESSAGE = "Неудачная попытка входа в сервер Mnema: неверный мастер-пароль или код второго фактора."
    }
}
