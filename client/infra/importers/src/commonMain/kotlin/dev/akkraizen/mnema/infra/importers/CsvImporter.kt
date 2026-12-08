package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.ItemTags
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportResult
import dev.akkraizen.mnema.core.vault.ImportedItem

internal object CsvImporter {
    private val titles = setOf("name", "title", "account", "название")
    private val usernames = setOf("username", "login_username", "user name", "login", "user", "email", "логин")
    private val passwords = setOf("password", "login_password", "pass", "пароль")
    private val urls = setOf("url", "login_uri", "uri", "website", "web site", "адрес")
    private val notes = setOf("notes", "note", "extra", "comments", "заметки")
    private val totps = setOf("totp", "login_totp", "otp", "otpauth")
    private val tagColumns = setOf("tags", "tag", "тэги", "тэг", "теги", "тег")
    private val statuses = setOf("status", "статус")

    fun parse(text: String): ImportResult {
        val rows = CsvReader.read(text)
        val header = rows.firstOrNull()?.map { it.trim().lowercase() } ?: throw ImportException.Unreadable()
        fun column(names: Set<String>) = header.indexOfFirst { it in names }
        val title = column(titles)
        val username = column(usernames)
        val password = column(passwords)
        val url = column(urls)
        val note = column(notes)
        val totp = column(totps)
        val tag = column(tagColumns)
        val status = column(statuses)
        if (password < 0 && username < 0) throw ImportException.Unreadable()
        val items = mutableListOf<ImportedItem>()
        var skipped = 0
        for (row in rows.drop(1)) {
            fun value(index: Int) = row.getOrNull(index)?.takeIf { index >= 0 }
            val markers = NoteMarkers.extract(value(note), ItemTags.parse(value(tag).orEmpty()), value(status))
            val payload: ItemPayload = if (value(username).isNullOrBlank() && value(password).isNullOrEmpty() && value(url).isNullOrBlank()) {
                if (markers.notes.isNullOrBlank() || value(title).isNullOrBlank()) {
                    skipped++
                    continue
                }
                ImportFields.note(value(title).orEmpty(), markers.notes)
            } else {
                ImportFields.login(value(title).orEmpty(), value(username), value(password), ImportFields.urls(value(url)), markers.notes, value(totp))
            }
            items += ImportFields.imported(payload, markers)
        }
        return ImportResult(items, skipped)
    }
}
