package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.graph.audit.AuditContext
import dev.akkraizen.mnema.core.graph.audit.AuditEngine
import dev.akkraizen.mnema.core.graph.audit.AuditPassword
import dev.akkraizen.mnema.core.graph.audit.AuditRuleId
import dev.akkraizen.mnema.core.graph.audit.BreachCheck
import dev.akkraizen.mnema.core.graph.audit.PasswordStrength
import dev.akkraizen.mnema.core.graph.audit.PwnedPasswordsRange
import dev.akkraizen.mnema.core.graph.audit.TelegramAccountStatus
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.NumberKind
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.RecoveryHint
import dev.akkraizen.mnema.core.model.RecoveryHintKind
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuditEngineTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L
    private var counter = 0

    private fun item(payload: ItemPayload, createdAt: Long = now) =
        Item(ItemId.parse("00000000-0000-4000-8000-${(++counter).toString().padStart(12, '0')}"), payload, createdAt, createdAt)

    private fun findings(items: List<Item>, graph: AccountGraph = AccountGraph.EMPTY, breaches: Map<ItemId, Int> = emptyMap()) =
        AuditEngine().run(AuditContext(items, graph, now, breaches))

    @Test
    fun `weak, reused, old and unprotected passwords are reported`() {
        val weak = item(Login("Forum", password = Secret.fromText("123456")))
        val reusedA = item(Login("Mail", password = Secret.fromText("Kp7#vR2!mQ9x-Ld4"), totp = Totp(Secret.fromText("GEZDGNBV"))))
        val reusedB = item(Login("Cloud", password = Secret.fromText("Kp7#vR2!mQ9x-Ld4"), smsTwoFactor = true))
        val old = item(Login("Shop", password = Secret.fromText("long-and-random-Passphrase-77"), totp = Totp(Secret.fromText("GEZDGNBV"))), createdAt = now - 400 * day)
        val results = findings(listOf(weak, reusedA, reusedB, old))
        val byRule = results.groupBy { it.rule }
        assertEquals(listOf(weak.id), byRule.getValue(AuditRuleId.WEAK_PASSWORD).single().items)
        assertEquals(listOf(reusedA.id, reusedB.id), byRule.getValue(AuditRuleId.REUSED_PASSWORD).single().items)
        assertEquals(400, byRule.getValue(AuditRuleId.OLD_PASSWORD).single().count)
        assertEquals(listOf(reusedB.id), byRule.getValue(AuditRuleId.SMS_ONLY_TWO_FACTOR).single().items)
        assertEquals(listOf(weak.id), byRule.getValue(AuditRuleId.NO_TWO_FACTOR).single().items)
        assertEquals(setOf(listOf(reusedA.id), listOf(old.id)), byRule.getValue(AuditRuleId.MISSING_RECOVERY_CODES).map { it.items }.toSet())
        assertEquals(AuditRuleId.WEAK_PASSWORD, results.first().rule)
    }

    @Test
    fun `mailbox passwords are checked for weakness, reuse and age but not for two factor`() {
        val shared = "Kp7#vR2!mQ9x-Ld4"
        val login = item(Login("Shop", password = Secret.fromText(shared), totp = Totp(Secret.fromText("GEZDGNBV"))))
        val reused = item(EmailAddress("Mail", "owner@example.test", password = Secret.fromText(shared), passwordChangedAtMillis = now))
        val weak = item(EmailAddress("Old mail", "old@example.test", password = Secret.fromText("qwerty")), createdAt = now - 500 * day)
        val changed = item(EmailAddress("Fresh", "fresh@example.test", password = Secret.fromText("long-and-random-Passphrase-77"), passwordChangedAtMillis = now - day), createdAt = now - 500 * day)
        val empty = item(EmailAddress("No password", "none@example.test"), createdAt = now - 500 * day)
        val byRule = findings(listOf(login, reused, weak, changed, empty)).groupBy { it.rule }
        assertEquals(listOf(login.id, reused.id), byRule.getValue(AuditRuleId.REUSED_PASSWORD).single().items)
        assertEquals(listOf(weak.id), byRule.getValue(AuditRuleId.WEAK_PASSWORD).single().items)
        assertEquals(listOf(weak.id), byRule.getValue(AuditRuleId.OLD_PASSWORD).single().items)
        assertTrue(AuditRuleId.NO_TWO_FACTOR !in byRule)
    }

    @Test
    fun `audit passwords never print their secret`() {
        val entry = AuditPassword.of(listOf(item(EmailAddress("Mail", "owner@example.test", password = Secret.fromText("generated-secret"))))).single()
        assertTrue("generated-secret" !in entry.toString())
    }

    @Test
    fun `two factor methods drive the two factor rules`() {
        val password = Secret.fromText("Kp7#vR2!mQ9x-Ld4")
        val phoneOnly = item(Login("Bank", password = password.copy(), twoFactor = setOf(TwoFactorMethod.SMS, TwoFactorMethod.PHONE_CALL)))
        val smsAndEmail = item(Login("Shop", password = password.copy(), twoFactor = setOf(TwoFactorMethod.SMS, TwoFactorMethod.EMAIL_CODE)))
        val key = item(Login("Cloud", password = password.copy(), twoFactor = setOf(TwoFactorMethod.SECURITY_KEY)))
        val emailOnly = item(Login("Forum", password = password.copy(), twoFactor = setOf(TwoFactorMethod.EMAIL_CODE)))
        val byRule = findings(listOf(phoneOnly, smsAndEmail, key, emailOnly))
            .filter { it.rule != AuditRuleId.REUSED_PASSWORD }
            .groupBy({ it.rule }, { it.items.single() })
        assertEquals(listOf(phoneOnly.id), byRule[AuditRuleId.SMS_ONLY_TWO_FACTOR])
        assertEquals(null, byRule[AuditRuleId.NO_TWO_FACTOR])
        assertEquals(listOf(key.id), byRule[AuditRuleId.MISSING_RECOVERY_CODES])
    }

    @Test
    fun `the legacy sms flag still counts as sms two factor`() {
        val login = Login("Old", smsTwoFactor = true, totp = Totp(Secret.fromText("GEZDGNBV")), twoFactor = setOf(TwoFactorMethod.PASSKEY))
        assertEquals(setOf(TwoFactorMethod.SMS, TwoFactorMethod.AUTHENTICATOR, TwoFactorMethod.PASSKEY), login.twoFactorMethods)
    }

    @Test
    fun `linked recovery codes satisfy the recovery codes rule`() {
        val mail = item(Login("Mail", password = Secret.fromText("Kp7#vR2!mQ9x-Ld4"), totp = Totp(Secret.fromText("GEZDGNBV"))))
        val codes = item(RecoveryCodes("Codes", listOf(Secret.fromText("aaaa"))))
        val graph = AccountGraph(listOf(GraphEdge(mail.id, codes.id, EdgeType.RECOVERS_WITH)))
        assertTrue(findings(listOf(mail, codes), graph).none { it.rule == AuditRuleId.MISSING_RECOVERY_CODES })
    }

    @Test
    fun `graph problems and breaches are reported`() {
        val mail = item(Login("Mail"))
        val phone = item(Login("Phone"))
        val bank = item(Login("Bank"))
        val cloud = item(Login("Cloud"))
        val graph = AccountGraph(
            listOf(
                GraphEdge(mail.id, phone.id, EdgeType.RECOVERS_WITH),
                GraphEdge(phone.id, mail.id, EdgeType.RECOVERS_WITH),
                GraphEdge(bank.id, mail.id, EdgeType.SIGNS_IN_WITH),
                GraphEdge(cloud.id, mail.id, EdgeType.SIGNS_IN_WITH),
            ),
        )
        val results = findings(listOf(mail, phone, bank, cloud), graph, mapOf(bank.id to 42))
        assertEquals(42, results.single { it.rule == AuditRuleId.BREACHED_PASSWORD }.count)
        assertEquals(listOf(mail.id, phone.id), results.single { it.rule == AuditRuleId.RECOVERY_CYCLE }.items)
        assertEquals(mail.id, results.first { it.rule == AuditRuleId.SINGLE_POINT_OF_FAILURE }.items.first())
    }

    @Test
    fun `recovery through released or expired numbers and logins without any recovery are reported`() {
        val released = item(PhoneNumber("Old SIM", "+10000000001", status = NumberStatus.RELEASED))
        val expired = item(PhoneNumber("Rented", "+10000000002", expiresAtMillis = now - day))
        val active = item(PhoneNumber("Current", "+10000000003", expiresAtMillis = now + day))
        val bank = item(Login("Bank"))
        val shop = item(Login("Shop"))
        val forum = item(Login("Forum"))
        val hinted = item(Login("Hinted", recoveryHints = listOf(RecoveryHint(RecoveryHintKind.OTHER, Secret.fromText("call support")))))
        val graph = AccountGraph(
            listOf(
                GraphEdge(bank.id, released.id, EdgeType.USES_NUMBER),
                GraphEdge(shop.id, expired.id, EdgeType.RECOVERS_WITH),
                GraphEdge(shop.id, active.id, EdgeType.USES_NUMBER),
            ),
        )
        val byRule = findings(listOf(released, expired, active, bank, shop, forum, hinted), graph).groupBy { it.rule }
        assertEquals(setOf(listOf(bank.id, released.id), listOf(shop.id, expired.id)), byRule.getValue(AuditRuleId.STALE_RECOVERY_CHANNEL).map { it.items }.toSet())
        assertEquals(listOf(listOf(forum.id)), byRule.getValue(AuditRuleId.NO_RECOVERY_PATH).map { it.items })
    }

    @Test
    fun `strength estimates treat common and patterned passwords as weak`() {
        assertEquals(0.0, PasswordStrength.estimateBits("Password".toCharArray()))
        assertTrue(PasswordStrength.estimateBits("abcdefgh".toCharArray()) < 30)
        assertTrue(PasswordStrength.estimateBits("Kp7#vR2!mQ9x-Ld4".toCharArray()) > 90)
    }

    @Test
    fun `the breach check sends only the first five hash characters`() = runTest {
        val requested = mutableListOf<String>()
        val range = object : PwnedPasswordsRange {
            override suspend fun suffixes(prefix: String): Map<String, Int> {
                requested += prefix
                return mapOf("1E4C9B93F3F0682250B6CF8331B7EE68FD8" to 9_659_365, "0000000000000000000000000000000000A" to 0)
            }
        }
        val leaked = item(Login("Forum", password = Secret.fromText("password")))
        val safe = item(Login("Mail", password = Secret.fromText("Kp7#vR2!mQ9x-Ld4")))
        val withoutPassword = item(Login("Telegram"))
        val leakedMailbox = item(EmailAddress("Mailbox", "owner@example.test", password = Secret.fromText("password")))
        val result = BreachCheck(runBlocking { SodiumCrypto.initialize() }, range).check(listOf(leaked, safe, withoutPassword, leakedMailbox))
        assertEquals(9_659_365, result[leaked.id])
        assertEquals(9_659_365, result[leakedMailbox.id])
        assertEquals(0, result[safe.id])
        assertEquals(3, result.size)
        assertTrue(requested.all { it.length == 5 })
        assertTrue("5BAA6" in requested)
    }

    @Test
    fun `accounts unused for over a year are dormant, and worse when other accounts depend on them`() {
        val mailbox = item(EmailAddress("Old mail", "old@example.test", lastUsedAtMillis = now - 500 * day), createdAt = now - 900 * day)
        val forum = item(Login("Forum", password = Secret.fromText("long-and-random-Passphrase-77"), lastUsedAtMillis = now - 400 * day), createdAt = now - 900 * day)
        val recent = item(Login("Shop", lastUsedAtMillis = now - 10 * day), createdAt = now - 900 * day)
        val changed = item(Login("Bank", password = Secret.fromText("long-and-random-Passphrase-78"), passwordChangedAtMillis = now - 30 * day, lastUsedAtMillis = now - 700 * day), createdAt = now - 900 * day)
        val untracked = item(Login("New import"), createdAt = now - 20 * day)
        val closed = item(Login("Closed"), createdAt = now - 900 * day).copy(status = ItemStatus.CLOSED)
        val graph = AccountGraph(listOf(GraphEdge(recent.id, mailbox.id, EdgeType.USES_EMAIL)))
        val byRule = findings(listOf(mailbox, forum, recent, changed, untracked, closed), graph).groupBy { it.rule }
        assertEquals(listOf(listOf(mailbox.id)), byRule.getValue(AuditRuleId.DORMANT_RECOVERY_ACCOUNT).map { it.items })
        assertEquals(500, byRule.getValue(AuditRuleId.DORMANT_RECOVERY_ACCOUNT).single().count)
        assertEquals(listOf(listOf(forum.id)), byRule.getValue(AuditRuleId.DORMANT_ACCOUNT).map { it.items })
        assertEquals(400, byRule.getValue(AuditRuleId.DORMANT_ACCOUNT).single().count)
    }

    @Test
    fun `rotation periods from the item or its tags flag overdue passwords and replace the yearly check`() {
        val tagged = item(Login("Bank", password = Secret.fromText("long-and-random-Passphrase-77"), passwordChangedAtMillis = now - 100 * day)).copy(tags = listOf("Banks"))
        val own = item(EmailAddress("Mail", "owner@example.test", password = Secret.fromText("long-and-random-Passphrase-78"), passwordChangedAtMillis = now - 400 * day, rotationDays = 730))
        val fresh = item(Login("Shop", password = Secret.fromText("long-and-random-Passphrase-79"), passwordChangedAtMillis = now - 10 * day, rotationDays = 30))
        val plain = item(Login("Forum", password = Secret.fromText("long-and-random-Passphrase-80"), passwordChangedAtMillis = now - 400 * day))
        val results = AuditEngine().run(AuditContext(listOf(tagged, own, fresh, plain), AccountGraph.EMPTY, now, rotationByTag = mapOf("banks" to 90)))
        val byRule = results.groupBy { it.rule }
        assertEquals(listOf(listOf(tagged.id)), byRule.getValue(AuditRuleId.ROTATION_OVERDUE).map { it.items })
        assertEquals(100, byRule.getValue(AuditRuleId.ROTATION_OVERDUE).single().count)
        assertEquals(listOf(listOf(plain.id)), byRule.getValue(AuditRuleId.OLD_PASSWORD).map { it.items })
    }

    @Test
    fun `telegram accounts on rented numbers need a cloud password and a number that outlives the rental`() {
        val unsafe = item(Login("Telegram 1"))
        val ending = item(Login("Telegram 2"))
        val owned = item(Login("Telegram 3"))
        val unknown = item(Login("Telegram 4"))
        val rentedSoon = item(PhoneNumber("Rent 1", "+10000000001", expiresAtMillis = now + 3 * day + 1))
        val rentedLater = item(PhoneNumber("Rent 2", "+10000000002", expiresAtMillis = now + 60 * day))
        val sim = item(PhoneNumber("SIM", "+10000000003", kind = NumberKind.OWNED_SIM, expiresAtMillis = now + day))
        val telegram = listOf(
            TelegramAccountStatus(unsafe.id, rentedLater.id, hasCloudPassword = false),
            TelegramAccountStatus(ending.id, rentedSoon.id, hasCloudPassword = true),
            TelegramAccountStatus(owned.id, sim.id, hasCloudPassword = false),
            TelegramAccountStatus(unknown.id, null, hasCloudPassword = false),
        )
        val items = listOf(unsafe, ending, owned, unknown, rentedSoon, rentedLater, sim)
        val results = AuditEngine().run(AuditContext(items, AccountGraph.EMPTY, now, telegram = telegram))
        val byRule = results.groupBy { it.rule }
        assertEquals(listOf(listOf(unsafe.id, rentedLater.id)), byRule.getValue(AuditRuleId.TELEGRAM_NO_CLOUD_PASSWORD).map { it.items })
        val rental = byRule.getValue(AuditRuleId.TELEGRAM_RENTAL_ENDING).single()
        assertEquals(listOf(ending.id, rentedSoon.id), rental.items)
        assertEquals(3, rental.count)
    }
}
