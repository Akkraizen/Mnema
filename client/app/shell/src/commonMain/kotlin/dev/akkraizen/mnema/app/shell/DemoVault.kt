package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphCodec
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.DocumentKind
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Identity
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.RecoveryHint
import dev.akkraizen.mnema.core.model.RecoveryHintKind
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.TotpAlgorithm
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState

object DemoVault {
    const val PASSWORD = "demo-password"

    private const val DAY_MILLIS = 86_400_000L

    suspend fun seedIfAbsent(session: VaultSession, nowMillis: Long): Boolean {
        session.load()
        if (session.state.value != VaultState.Absent) return false
        session.create(SecretChars.copyOf(PASSWORD.toCharArray())).wipe()
        val ids = items(nowMillis).associate { it.title to session.addItem(it).id }
        val graph = AccountGraph(links().mapNotNull { (from, type, to) -> GraphEdge(ids[from] ?: return@mapNotNull null, ids[to] ?: return@mapNotNull null, type) })
        session.writeDocument(RecordKind.GRAPH, session.graphDocumentId(), GraphCodec.encode(graph))
        session.lock()
        return true
    }

    fun links(): List<Triple<String, EdgeType, String>> = listOf(
        Triple("Почта", EdgeType.RECOVERS_WITH, "Основной номер"),
        Triple("Почта", EdgeType.RECOVERS_WITH, "Коды восстановления почты"),
        Triple("Основной номер", EdgeType.RECOVERS_WITH, "Почта"),
        Triple("Банк", EdgeType.USES_NUMBER, "Основной номер"),
        Triple("Форум о фотографии", EdgeType.USES_EMAIL, "Почта"),
        Triple("Резервная почта", EdgeType.FORWARDS_TO, "Почта"),
    )

    fun items(nowMillis: Long): List<ItemPayload> = listOf(
        Login(
            title = "Почта",
            username = "owner@example.test",
            password = Secret.fromText("Kp7#vR2!mQ9x-Ld4"),
            urls = listOf("https://mail.example.test"),
            totp = Totp(Secret.fromText("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")),
            notes = Secret.fromText("Резервная почта для восстановления: backup@example.test"),
            twoFactor = setOf(TwoFactorMethod.SECURITY_KEY, TwoFactorMethod.APP_PROMPT),
            recoveryHints = listOf(RecoveryHint(RecoveryHintKind.SECURITY_QUESTION, Secret.fromText("Девичья фамилия матери — сгенерированный ответ"))),
        ),
        Login(
            title = "Банк",
            username = "owner",
            password = Secret.fromText("correct-horse-battery-staple"),
            urls = listOf("https://bank.example.test", "https://m.bank.example.test"),
            totp = Totp(Secret.fromText("JBSWY3DPEHPK3PXP"), TotpAlgorithm.SHA256, digits = 8),
            twoFactor = setOf(TwoFactorMethod.SMS),
            rotationDays = 90,
            passwordChangedAtMillis = nowMillis - 120 * DAY_MILLIS,
        ),
        Login(
            title = "Форум о фотографии",
            username = "nick_example",
            password = Secret.fromText("123456"),
            urls = listOf("https://forum.example.test"),
            passwordChangedAtMillis = nowMillis - 900 * DAY_MILLIS,
            lastUsedAtMillis = nowMillis - 540 * DAY_MILLIS,
        ),
        Login(
            title = "Облачное хранилище",
            username = "owner@example.test",
            password = Secret.fromText("Kp7#vR2!mQ9x-Ld4"),
            urls = listOf("https://cloud.example.test"),
            twoFactor = setOf(TwoFactorMethod.SMS, TwoFactorMethod.PHONE_CALL),
            recoveryHints = listOf(RecoveryHint(RecoveryHintKind.TRUSTED_CONTACT, Secret.fromText("Брат, +7 000 000-00-09"))),
        ),
        Login(title = "Telegram", username = "+7 000 000-00-01"),
        Card(
            title = "Тестовая карта",
            cardholder = "IVAN PETROV",
            number = Secret.fromText("4111111111111111"),
            expiryMonth = 12,
            expiryYear = 2030,
            securityCode = Secret.fromText("123"),
        ),
        SecureNote(
            title = "Wi-Fi дома",
            text = Secret.fromText("Сеть: Example-Home\nПароль: demo-wifi-password"),
        ),
        Identity(
            title = "Паспортные данные",
            fullName = "Иван Петров",
            email = "owner@example.test",
            phone = "+7 000 000-00-02",
            address = "Москва, улица Примерная, 1",
            notes = Secret.fromText("Серия и номер: 0000 000000"),
        ),
        PhoneNumber(
            title = "Виртуальный номер для Telegram",
            number = "+7 000 000-00-01",
            provider = "Пример-SMS",
            expiresAtMillis = nowMillis + 5 * DAY_MILLIS,
            notes = Secret.fromText("Аренда на 30 дней, продлевать заранее"),
            renewalDays = 30,
            price = Price(35_000, "RUB"),
        ),
        PhoneNumber(
            title = "Основной номер",
            number = "+7 000 000-00-02",
            provider = "Оператор Пример",
        ),
        EmailAddress(
            title = "Резервная почта",
            address = "backup@example.test",
            provider = "Example Mail",
        ),
        RecoveryCodes(
            title = "Коды восстановления почты",
            codes = listOf("ABCD-1234", "EFGH-5678", "IJKL-9012", "MNOP-3456").map(Secret::fromText),
            notes = Secret.fromText("Распечатаны и лежат в сейфе"),
        ),
        Server(
            title = "Домашний VPS",
            host = "vps.example.test",
            port = 2222,
            username = "admin",
            password = Secret.fromText("demo-server-password"),
            privateKey = Secret.fromText("-----BEGIN OPENSSH PRIVATE KEY-----\ndemo-key-material\n-----END OPENSSH PRIVATE KEY-----"),
            provider = "Example Hosting",
            paidUntilMillis = nowMillis + 12 * DAY_MILLIS,
            renewalDays = 30,
            price = Price(599, "USD"),
        ),
        License(
            title = "Фоторедактор",
            product = "Example Photo Pro 5",
            licensee = "Иван Петров",
            email = "owner@example.test",
            key = Secret.fromText("DEMO-AAAA-BBBB-CCCC-DDDD"),
            seller = "Example Store",
            price = Price(4_900, "USD"),
        ),
        IdentityDocument(
            title = "Загранпаспорт",
            kind = DocumentKind.INTERNATIONAL_PASSPORT,
            number = Secret.fromText("00 0000000"),
            holder = "Иван Петров",
            issuer = "МВД 0000",
            issuedAtMillis = nowMillis - 3_500 * DAY_MILLIS,
            expiresAtMillis = nowMillis + 150 * DAY_MILLIS,
        ),
        IdentityDocument(
            title = "Водительское удостоверение",
            kind = DocumentKind.DRIVER_LICENSE,
            number = Secret.fromText("00 00 000000"),
            holder = "Иван Петров",
            issuer = "ГИБДД 0000",
            issuedAtMillis = nowMillis - 900 * DAY_MILLIS,
            expiresAtMillis = nowMillis + 2_750 * DAY_MILLIS,
        ),
    )
}
