package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.model.ItemTags
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportResult
import dev.akkraizen.mnema.core.vault.ImportedItem
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

internal actual object KeePassXmlImporter {
    actual fun parse(text: String): ImportResult {
        val document = try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                isExpandEntityReferences = false
                isNamespaceAware = false
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(text)))
        } catch (error: Exception) {
            throw ImportException.Unreadable()
        }
        val root = document.documentElement
        if (root.tagName != "KeePassFile") throw ImportException.Unreadable()
        val recycleBin = children(root, "Meta").firstOrNull()?.let { children(it, "RecycleBinUUID").firstOrNull()?.textContent?.trim() }
        val items = mutableListOf<ImportedItem>()
        var skipped = 0
        fun walk(group: Element) {
            val uuid = children(group, "UUID").firstOrNull()?.textContent?.trim()
            if (uuid != null && uuid == recycleBin) return
            for (entry in children(group, "Entry")) {
                val fields = children(entry, "String").associate { string ->
                    children(string, "Key").firstOrNull()?.textContent.orEmpty() to children(string, "Value").firstOrNull()?.textContent.orEmpty()
                }
                val username = fields["UserName"]
                val password = fields["Password"]
                val url = fields["URL"]
                val title = fields["Title"].orEmpty()
                val tags = ItemTags.parse(children(entry, "Tags").firstOrNull()?.textContent.orEmpty())
                val markers = NoteMarkers.extract(fields["Notes"], tags)
                val payload = when {
                    !username.isNullOrBlank() || !password.isNullOrEmpty() || !url.isNullOrBlank() ->
                        ImportFields.login(title, username, password, ImportFields.urls(url), markers.notes, fields["otp"] ?: fields["TOTP Seed"])
                    !markers.notes.isNullOrBlank() -> ImportFields.note(title, markers.notes)
                    else -> null
                }
                if (payload == null) skipped++ else items += ImportFields.imported(payload, markers)
            }
            children(group, "Group").forEach(::walk)
        }
        children(root, "Root").firstOrNull()?.let { rootGroup -> children(rootGroup, "Group").forEach(::walk) } ?: throw ImportException.Unreadable()
        return ImportResult(items, skipped)
    }

    private fun children(element: Element, name: String): List<Element> {
        val nodes = element.childNodes
        return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }.filter { it.tagName == name }
    }
}
