package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.Secret

object LinkDetector {
    fun suggest(items: List<Item>, graph: AccountGraph): List<GraphEdge> {
        val mailboxes = mailboxes(items)
        val numbers = items.mapNotNull { item -> (item.payload as? PhoneNumber)?.let { phone -> PhoneDigits.of(phone.number)?.let { it to item.id } } }.toMap()
        val linked = (graph.edges + graph.dismissed).map { it.from to it.to }.toSet()
        val found = LinkedHashSet<GraphEdge>()
        fun propose(from: ItemId, to: ItemId?, type: EdgeType) {
            if (to == null || from == to || (from to to) in linked) return
            if (found.none { it.from == from && it.to == to }) found += GraphEdge(from, to, type)
        }
        items.forEach { item ->
            val payload = item.payload
            if (payload is Login) {
                listOf(payload.username, payload.email).forEach { value ->
                    Emails.normalized(value)?.let { email -> mailboxes[email]?.forEach { propose(item.id, it, EdgeType.USES_EMAIL) } }
                }
                listOf(payload.username, payload.phone).forEach { value -> PhoneDigits.of(value)?.let { propose(item.id, numbers[it], EdgeType.USES_NUMBER) } }
            }
            mentions(payload.notesOf()).forEach { mention ->
                Emails.normalized(mention)?.let { email -> mailboxes[email]?.forEach { propose(item.id, it, EdgeType.RECOVERS_WITH) } }
                PhoneDigits.of(mention)?.let { propose(item.id, numbers[it], EdgeType.RECOVERS_WITH) }
            }
        }
        val codes = items.filter { it.payload is RecoveryCodes }
        items.filter { it.payload is Login }.forEach { login ->
            codes.filter { TitleMatch.mentions((it.payload as RecoveryCodes).title, login.payload as Login) }
                .forEach { propose(login.id, it.id, EdgeType.RECOVERS_WITH) }
        }
        return found.toList()
    }

    private fun mailboxes(items: List<Item>): Map<String, List<ItemId>> {
        val result = mutableMapOf<String, MutableList<ItemId>>()
        items.forEach { item ->
            when (val payload = item.payload) {
                is EmailAddress -> Emails.normalized(payload.address)?.let { result.getOrPut(it) { mutableListOf() } += item.id }
                is Login -> Emails.normalized(payload.username)?.takeIf { Emails.isMailboxLogin(it, payload.urls) }?.let { result.getOrPut(it) { mutableListOf() } += item.id }
                else -> Unit
            }
        }
        return result
    }

    private fun mentions(notes: Secret?): List<String> = notes?.read { chars -> Mentions.find(CharArraySequence(chars)) }.orEmpty()

    private fun dev.akkraizen.mnema.core.model.ItemPayload.notesOf(): Secret? = when (this) {
        is Login -> notes
        is EmailAddress -> notes
        is PhoneNumber -> notes
        else -> null
    }

    private class CharArraySequence(private val chars: CharArray, private val start: Int = 0, private val end: Int = chars.size) : CharSequence {
        override val length: Int get() = end - start

        override fun get(index: Int): Char = chars[start + index]

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = CharArraySequence(chars, start + startIndex, start + endIndex)

        override fun toString(): String = "CharArraySequence(***)"
    }

    private object Mentions {
        private val pattern = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}|\\+?[0-9][0-9 ()-]{8,}[0-9]")

        fun find(text: CharSequence): List<String> = pattern.findAll(text).map { match -> CharArray(match.range.last - match.range.first + 1) { text[match.range.first + it] }.concatToString() }.toList()
    }

    private object Emails {
        private val pattern = Regex("^[A-Za-z0-9._%+-]+@([A-Za-z0-9-]+\\.)+[A-Za-z]{2,}$")
        private val mailHosts = listOf("", "mail.", "email.", "webmail.", "post.", "inbox.", "e.")

        fun normalized(text: String): String? = text.trim().lowercase().takeIf { pattern.matches(it) }

        fun isMailboxLogin(email: String, urls: List<String>): Boolean {
            val domain = email.substringAfter('@')
            return urls.mapNotNull(::hostOf).any { host -> mailHosts.any { prefix -> host == prefix + domain } }
        }

        private fun hostOf(url: String): String? {
            val afterScheme = url.trim().lowercase().substringAfter("://", url.trim().lowercase())
            return afterScheme.substringBefore('/').substringBefore(':').removePrefix("www.").takeIf { it.isNotEmpty() }
        }
    }

    private object PhoneDigits {
        private val allowed = Regex("^\\+?[0-9 ()-]+$")

        fun of(text: String): String? {
            val trimmed = text.trim()
            if (!allowed.matches(trimmed)) return null
            val digits = trimmed.filter(Char::isDigit)
            return digits.takeIf { it.length >= MIN_DIGITS }?.takeLast(MIN_DIGITS)
        }

        private const val MIN_DIGITS = 10
    }

    private object TitleMatch {
        private const val MIN_STEM = 4

        fun mentions(codesTitle: String, login: Login): Boolean {
            val words = words(codesTitle)
            if (words.isEmpty()) return false
            val titleStems = words(login.title).map(::stem)
            val byTitle = titleStems.isNotEmpty() && titleStems.all { stem -> words.any { it.startsWith(stem) } }
            val byHost = login.urls.mapNotNull(::brand).any { brand -> words.any { it.startsWith(brand) } }
            return byTitle || byHost
        }

        private fun words(text: String): List<String> = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= MIN_STEM }

        private fun stem(word: String): String = word.take(maxOf(MIN_STEM, word.length - 2))

        private fun brand(url: String): String? {
            val host = url.lowercase().substringAfter("://").substringBefore('/').substringBefore(':')
            val labels = host.split('.').filter { it.isNotEmpty() }
            return labels.getOrNull(labels.size - 2)?.takeIf { it.length >= MIN_STEM }
        }
    }
}
