package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.Item

object LookalikeDomains {
    private const val ANDROID_APP = "androidapp://"
    private const val MINIMUM_TYPO_LENGTH = 5
    private const val MINIMUM_COMBO_LENGTH = 4
    private val SECOND_LEVEL_SUFFIXES = setOf("co", "com", "net", "org", "gov", "edu", "ac", "or", "ne", "go")
    private val CONFUSABLES = mapOf(
        'а' to "a", 'в' to "b", 'е' to "e", 'ё' to "e", 'к' to "k", 'м' to "m", 'н' to "h", 'о' to "o", 'р' to "p", 'с' to "c",
        'т' to "t", 'у' to "y", 'х' to "x", 'і' to "l", 'ї' to "l", 'ј' to "j", 'ѕ' to "s", 'ԁ' to "d", 'һ' to "h", 'ӏ' to "l",
        'ԛ' to "q", 'ԝ' to "w", 'ь' to "b", 'п' to "n", 'г' to "r",
        'α' to "a", 'β' to "b", 'ε' to "e", 'η' to "n", 'ι' to "l", 'κ' to "k", 'ν' to "v", 'ο' to "o", 'ρ' to "p", 'τ' to "t",
        'υ' to "u", 'χ' to "x", 'ω' to "w",
        'à' to "a", 'á' to "a", 'â' to "a", 'ã' to "a", 'ä' to "a", 'å' to "a", 'ā' to "a", 'ą' to "a",
        'ç' to "c", 'ć' to "c", 'č' to "c", 'ď' to "d", 'đ' to "d",
        'è' to "e", 'é' to "e", 'ê' to "e", 'ë' to "e", 'ē' to "e", 'ę' to "e", 'ě' to "e",
        'ì' to "l", 'í' to "l", 'î' to "l", 'ï' to "l", 'ı' to "l", 'i' to "l", 'ł' to "l", 'ľ' to "l", '1' to "l", '|' to "l",
        'ñ' to "n", 'ń' to "n", 'ň' to "n",
        'ò' to "o", 'ó' to "o", 'ô' to "o", 'õ' to "o", 'ö' to "o", 'ø' to "o", 'ō' to "o", '0' to "o",
        'ŕ' to "r", 'ř' to "r", 'ś' to "s", 'š' to "s", '5' to "s", '$' to "s", 'ť' to "t",
        'ù' to "u", 'ú' to "u", 'û' to "u", 'ü' to "u", 'ū' to "u", 'ů' to "u",
        'ý' to "y", 'ÿ' to "y", 'ź' to "z", 'ż' to "z", 'ž' to "z",
    )
    private val SEQUENCES = listOf("rn" to "m", "vv" to "w", "cl" to "d")

    fun imitated(items: List<Item>, pageHost: String): String? {
        val page = normalize(pageHost) ?: return null
        val saved = items.flatMap { AutofillFields.urls(it.payload) }
            .filterNot { it.startsWith(ANDROID_APP, ignoreCase = true) }
            .mapNotNull { normalize(LoginMatcher.hostOf(it)) }
            .distinct()
        if (saved.any { matches(page, it) }) return null
        return saved.firstOrNull { similar(page, it) }
    }

    internal fun looksLike(pageHost: String, savedHost: String): Boolean {
        val page = normalize(pageHost) ?: return false
        val saved = normalize(savedHost) ?: return false
        return !matches(page, saved) && similar(page, saved)
    }

    private fun similar(page: String, saved: String): Boolean {
        val pageLabel = registrableLabel(page)
        val savedLabel = registrableLabel(saved)
        val savedDomain = registrableDomain(saved)
        if (page.startsWith("$savedDomain.")) return true
        if (pageLabel == savedLabel) return false
        if (skeleton(pageLabel) == skeleton(savedLabel)) return true
        if (savedLabel.length >= MINIMUM_COMBO_LENGTH && (pageLabel.startsWith("$savedLabel-") || pageLabel.endsWith("-$savedLabel"))) return true
        return savedLabel.length >= MINIMUM_TYPO_LENGTH && editDistance(pageLabel, savedLabel) == 1
    }

    private fun matches(page: String, saved: String): Boolean = page == saved || page.endsWith(".$saved") || saved.endsWith(".$page")

    private fun normalize(host: String): String? {
        val trimmed = host.trim().trimEnd('.').lowercase().removePrefix("www.")
        if (trimmed.isEmpty() || '.' !in trimmed || trimmed.all { it.isDigit() || it == '.' }) return null
        return Punycode.decodeHost(trimmed).lowercase()
    }

    private fun labels(host: String): List<String> = host.split('.').filter { it.isNotEmpty() }

    private fun suffixSize(labels: List<String>): Int =
        if (labels.size >= 3 && labels[labels.size - 2] in SECOND_LEVEL_SUFFIXES && labels.last().length == 2) 2 else 1

    private fun registrableLabel(host: String): String {
        val labels = labels(host)
        return labels.getOrElse(labels.size - suffixSize(labels) - 1) { labels.first() }
    }

    private fun registrableDomain(host: String): String {
        val labels = labels(host)
        return labels.takeLast((suffixSize(labels) + 1).coerceAtMost(labels.size)).joinToString(".")
    }

    internal fun skeleton(label: String): String {
        var mapped = buildString { label.forEach { char -> if (char != '-') append(CONFUSABLES[char] ?: char.toString()) } }
        SEQUENCES.forEach { (from, to) -> mapped = mapped.replace(from, to) }
        return mapped
    }

    private fun editDistance(first: String, second: String): Int {
        if (kotlin.math.abs(first.length - second.length) > 1) return 2
        val rows = Array(first.length + 1) { IntArray(second.length + 1) }
        for (i in 0..first.length) rows[i][0] = i
        for (j in 0..second.length) rows[0][j] = j
        for (i in 1..first.length) {
            for (j in 1..second.length) {
                val cost = if (first[i - 1] == second[j - 1]) 0 else 1
                var best = minOf(rows[i - 1][j] + 1, rows[i][j - 1] + 1, rows[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && first[i - 1] == second[j - 2] && first[i - 2] == second[j - 1]) best = minOf(best, rows[i - 2][j - 2] + 1)
                rows[i][j] = best
            }
        }
        return rows[first.length][second.length]
    }
}
