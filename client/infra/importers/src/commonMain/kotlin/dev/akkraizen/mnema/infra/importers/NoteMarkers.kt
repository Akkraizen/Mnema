package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemTags

internal class NoteMarkers(val notes: String?, val tags: List<String>, val status: ItemStatus) {
    override fun toString(): String = "NoteMarkers(tags=${tags.size}, status=$status)"

    companion object {
        private const val STATUS_LABEL = "Статус"
        private val TAG_LINE = Regex("""^\s*(?:тэги?|теги?|tags?)\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)
        private val STATUS_LINE = Regex("""^\s*(?:статус|status)\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)

        fun extract(notes: String?, tags: List<String> = emptyList(), status: String? = null): NoteMarkers {
            val kept = mutableListOf<String>()
            val found = tags.toMutableList()
            var noted: ItemStatus? = null
            for (line in notes.orEmpty().lines()) {
                val tagMatch = TAG_LINE.matchEntire(line)
                val parsedStatus = STATUS_LINE.matchEntire(line)?.let { ItemStatus.parse(it.groupValues[1]) }
                when {
                    tagMatch != null -> found += ItemTags.parse(tagMatch.groupValues[1])
                    parsedStatus != null -> noted = parsedStatus
                    else -> kept += line
                }
            }
            val statusText = status?.trim().orEmpty()
            val given = ItemStatus.parse(statusText)
            if (statusText.isNotEmpty() && given == null) kept += "$STATUS_LABEL: $statusText"
            val remaining = kept.joinToString("\n").trim('\n').takeIf(String::isNotBlank)
            return NoteMarkers(remaining, ItemTags.normalize(found), given ?: noted ?: ItemStatus.ACTIVE)
        }
    }
}
