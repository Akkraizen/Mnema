package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Identity
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MnemaImporterTest {
    private val importer = MnemaImporter()

    private fun parse(format: ImportFormat, text: String) = importer.parse(format, text.encodeToByteArray())

    @Test
    fun `bitwarden json brings logins, notes, cards and identities`() {
        val json = """
            {"encrypted": false, "folders": [], "items": [
              {"type": 1, "name": "Почта", "notes": "n", "login": {"username": "owner", "password": "p1",
                "uris": [{"uri": "https://mail.example.test"}], "totp": "otpauth://totp/Mail:owner?secret=JBSWY3DPEHPK3PXP&issuer=Mail"}},
              {"type": 2, "name": "Заметка", "notes": "text", "secureNote": {"type": 0}},
              {"type": 3, "name": "Карта", "card": {"cardholderName": "OWNER", "number": "4111 1111 1111 1111", "expMonth": "2", "expYear": "28", "code": "123"}},
              {"type": 4, "name": "Паспорт", "identity": {"firstName": "Иван", "lastName": "Петров", "email": "i@example.test", "city": "Город"}},
              {"type": 5, "name": "SSH"}
            ]}
        """.trimIndent()
        val result = parse(ImportFormat.BITWARDEN_JSON, json)
        assertEquals(4, result.items.size)
        assertEquals(1, result.skipped)
        val login = assertIs<Login>(result.payloads[0])
        assertEquals("owner", login.username)
        assertEquals(listOf("https://mail.example.test"), login.urls)
        assertTrue(login.totp != null)
        assertIs<SecureNote>(result.payloads[1])
        val card = assertIs<Card>(result.payloads[2])
        assertEquals(2028, card.expiryYear)
        assertEquals("Иван Петров", assertIs<Identity>(result.payloads[3]).fullName)
        assertFailsWith<ImportException.Encrypted> { parse(ImportFormat.BITWARDEN_JSON, "{\"encrypted\": true, \"items\": []}") }
        assertFailsWith<ImportException.Unreadable> { parse(ImportFormat.BITWARDEN_JSON, "[1, 2]") }
    }

    @Test
    fun `status and tags move from notes and item keys into their own fields`() {
        val json = """
            {"encrypted": false, "items": [
              {"type": 1, "name": "Сервис", "notes": "Почта/телефон: +10000000000\nСтатус: ДЕЙСТВИТЕЛЬНА\nТэг: service", "login": {"username": "owner", "password": "p1"}},
              {"type": 1, "name": "Старый", "notes": "Статус: закрыта\nТеги: old, Banks", "login": {"username": "old"}},
              {"type": 1, "name": "Новый", "status": "Архив", "tags": ["work", "service"], "login": {"username": "new"}},
              {"type": "server", "name": "VPS", "notes": "IP: 192.0.2.10", "status": "на проверке", "tags": ["hosting"], "server": {"host": "vps.example.test"}}
            ]}
        """.trimIndent()
        val result = parse(ImportFormat.BITWARDEN_JSON, json)
        val (service, old, new, server) = result.items
        assertEquals(listOf("service"), service.tags)
        assertEquals(ItemStatus.ACTIVE, service.status)
        assertEquals("Почта/телефон: +10000000000", assertIs<Login>(service.payload).notes!!.read { it.concatToString() })
        assertEquals(listOf("Banks", "old"), old.tags)
        assertEquals(ItemStatus.CLOSED, old.status)
        assertNull(assertIs<Login>(old.payload).notes)
        assertEquals(listOf("service", "work"), new.tags)
        assertEquals(ItemStatus.ARCHIVED, new.status)
        assertEquals(listOf("hosting"), server.tags)
        assertEquals(ItemStatus.ACTIVE, server.status)
        assertEquals("IP: 192.0.2.10\nСтатус: на проверке", assertIs<Server>(server.payload).notes!!.read { it.concatToString() })
    }

    @Test
    fun `bitwarden json brings a login email and phone`() {
        val json = """
            {"encrypted": false, "items": [
              {"type": 1, "name": "", "login": {"password": "p1", "email": " owner@example.test ", "phone": "+10000000004"}},
              {"type": 1, "name": "", "login": {"phone": "+10000000005"}}
            ]}
        """.trimIndent()
        val (withEmail, withPhone) = parse(ImportFormat.BITWARDEN_JSON, json).payloads.map { assertIs<Login>(it) }
        assertEquals("owner@example.test", withEmail.email)
        assertEquals("+10000000004", withEmail.phone)
        assertEquals("owner@example.test", withEmail.title)
        assertEquals("", withEmail.username)
        assertEquals("+10000000005", withPhone.title)
    }

    @Test
    fun `csv and keepass bring tags and status`() {
        val csv = "name,login,password,статус,тэг,notes\nSite,u,p,архив,\"a, b\",Тэг: c\n"
        val row = parse(ImportFormat.CSV, csv).items.single()
        assertEquals(listOf("a", "b", "c"), row.tags)
        assertEquals(ItemStatus.ARCHIVED, row.status)
        val xml = """
            <KeePassFile><Root><Group><UUID>ROOT</UUID>
              <Entry><Tags>work;mail</Tags><String><Key>Title</Key><Value>Почта</Value></String><String><Key>UserName</Key><Value>owner</Value></String><String><Key>Notes</Key><Value>Статус: недействительна</Value></String></Entry>
            </Group></Root></KeePassFile>
        """.trimIndent()
        val entry = parse(ImportFormat.KEEPASS_XML, xml).items.single()
        assertEquals(listOf("mail", "work"), entry.tags)
        assertEquals(ItemStatus.CLOSED, entry.status)
    }

    @Test
    fun `bitwarden json brings mnema server items`() {
        val json = """
            {"encrypted": false, "items": [
              {"type": "server", "name": "VPS", "notes": "IP: 192.0.2.10", "server": {"host": "vps.example.test", "port": "2222",
                "username": "root", "password": "p1", "privateKey": "key", "passphrase": "phrase", "provider": "Hosting", "providerUrl": "https://hosting.example.test"}},
              {"type": "server", "name": "", "server": {"host": "192.0.2.20", "port": "70000"}},
              {"type": "server", "name": "Пустой"}
            ]}
        """.trimIndent()
        val result = parse(ImportFormat.BITWARDEN_JSON, json)
        assertEquals(0, result.skipped)
        val full = assertIs<Server>(result.payloads[0])
        assertEquals("vps.example.test", full.host)
        assertEquals(2222, full.port)
        assertEquals("root", full.username)
        assertEquals(2, full.password!!.length)
        assertEquals(3, full.privateKey!!.length)
        assertEquals(6, full.passphrase!!.length)
        assertEquals("Hosting", full.provider)
        assertEquals("https://hosting.example.test", full.providerUrl)
        assertTrue(full.notes != null)
        val bare = assertIs<Server>(result.payloads[1])
        assertEquals("192.0.2.20", bare.title)
        assertNull(bare.port)
        assertEquals("Пустой", assertIs<Server>(result.payloads[2]).title)
    }

    @Test
    fun `bitwarden json brings mnema mailbox items`() {
        val json = """
            {"encrypted": false, "items": [
              {"type": "email", "name": "", "notes": "Регистратор: Иван Петров", "email": {"address": " owner@example.test ", "password": "p1",
                "provider": "Example Mail", "urls": ["https://mail.example.test", null]}},
              {"type": "email", "name": "Без адреса", "email": {"password": "p2"}}
            ]}
        """.trimIndent()
        val result = parse(ImportFormat.BITWARDEN_JSON, json)
        assertEquals(1, result.skipped)
        val mailbox = assertIs<EmailAddress>(result.payloads.single())
        assertEquals("owner@example.test", mailbox.title)
        assertEquals("owner@example.test", mailbox.address)
        assertEquals("Example Mail", mailbox.provider)
        assertEquals(listOf("https://mail.example.test"), mailbox.urls)
        assertEquals(2, mailbox.password!!.length)
        assertTrue(mailbox.notes != null)
    }

    @Test
    fun `keepass xml skips the recycle bin and refuses entities`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <KeePassFile><Meta><RecycleBinUUID>BIN</RecycleBinUUID></Meta><Root><Group><UUID>ROOT</UUID><Name>Root</Name>
              <Entry><String><Key>Title</Key><Value>Форум</Value></String><String><Key>UserName</Key><Value>nick</Value></String>
                <String><Key>Password</Key><Value>secret</Value></String><String><Key>URL</Key><Value>https://forum.example.test</Value></String></Entry>
              <Group><UUID>SUB</UUID><Entry><String><Key>Title</Key><Value>Заметка</Value></String><String><Key>Notes</Key><Value>текст</Value></String></Entry></Group>
              <Group><UUID>BIN</UUID><Entry><String><Key>Title</Key><Value>Удалённое</Value></String><String><Key>Password</Key><Value>x</Value></String></Entry></Group>
            </Group></Root></KeePassFile>
        """.trimIndent()
        val result = parse(ImportFormat.KEEPASS_XML, xml)
        assertEquals(listOf("Форум", "Заметка"), result.payloads.map { it.title })
        val evil = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><KeePassFile><Root/></KeePassFile>"
        assertFailsWith<ImportException.Unreadable> { parse(ImportFormat.KEEPASS_XML, evil) }
    }

    @Test
    fun `csv from browsers and other managers`() {
        val chrome = "name,url,username,password,note\r\nExample,https://example.test,me,\"p,1\"\"q\",\r\nПусто,,,,\r\n"
        val result = parse(ImportFormat.CSV, chrome)
        val login = assertIs<Login>(result.payloads.single())
        assertEquals(5, login.password!!.length)
        assertEquals(1, result.skipped)
        val bitwarden = "folder,favorite,type,name,notes,fields,reprompt,login_uri,login_username,login_password,login_totp\nf,,login,Site,,,0,https://site.test,u,p,\n,,note,Memo,hello,,0,,,,\n"
        assertEquals(listOf("Site", "Memo"), parse(ImportFormat.CSV, bitwarden).payloads.map { it.title })
        assertFailsWith<ImportException.Unreadable> { parse(ImportFormat.CSV, "a,b\n1,2") }
    }
}
