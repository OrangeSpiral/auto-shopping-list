package com.autoshoplist.prefs

import java.text.Normalizer

/**
 * Turns product names into comparable word stems, so "Pienas", "pieno" and "PIENAS" all become "pien".
 * Lithuanian endings are trimmed with a small suffix list; it is rough, but good enough for matching.
 */
object TextNorm {

    private val endings = listOf(
        "iems", "iams", "ioms",
        "ams", "oms", "ems", "ims", "ais", "ias", "ios", "ius", "iai", "iui",
        "as", "is", "ys", "us", "os", "es", "ai", "ei", "ui", "iu", "ia", "ie", "io",
        "a", "e", "i", "o", "u", "y",
    )

    /** Words that say nothing about the product itself. */
    private val stopWords = setOf(
        "su", "ir", "be", "ar", "iki", "nuo", "per", "uz", "is", "kg", "g", "ml", "l", "vnt", "pak", "rit",
        "rusiu", "ivairiu", "express", "fasuotas", "fasuota", "fasuoti", "fasuotos", "kaina", "eur",
        "pasiulymas", "galioja", "tik", "to", "paties", "kainu", "lygio", "prekems", "prekes", "rieb",
        "sviezia", "sviezias", "sviezi", "sviezios", "the", "and",
    ).map { stem(it) }.toSet()

    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{Mn}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()
    }

    fun stem(word: String): String {
        val w = normalize(word)
        for (ending in endings) {
            if (w.endsWith(ending) && w.length - ending.length >= 3) return w.dropLast(ending.length)
        }
        return w
    }

    /** Distinct meaningful stems of [text]: no numbers, units or filler words. */
    fun stems(text: String): Set<String> =
        normalize(text).split(' ')
            .asSequence()
            .filter { it.length >= 3 && it.any(Char::isLetter) && it.none(Char::isDigit) }
            .map(::stem)
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()

    /**
     * Search: every word of [query] has to begin a word of the product exactly as typed, so "pri" finds "Prieskoniai"
     * but not "Sprite", and "pienas" does not find "pieniškos bandelės". Only capitals and Lithuanian accents are
     * ignored. Null when the product does not match; otherwise lower is better: 0 when its name begins with what was
     * typed, 1 when later words of the name do, 2 when the details are needed.
     */
    fun searchRank(title: String, details: String, query: String): Int? {
        val typed = normalize(query)
        val name = " " + normalize(title)
        fun String.hasAll() = typed.split(' ').all { " $it" in this }
        return when {
            name.startsWith(" $typed") -> 0
            name.hasAll() -> 1
            "$name ${normalize(details)}".hasAll() -> 2
            else -> null
        }
    }

    /** True when [keyword] (a word or short phrase the user typed) matches the text's stems. */
    fun matches(keyword: String, textStems: Set<String>): Boolean {
        val keyStems = normalize(keyword).split(' ').filter { it.isNotBlank() }.map(::stem)
        if (keyStems.isEmpty()) return false
        return keyStems.all { k -> textStems.any { it.startsWith(k) || (k.length >= 4 && k.startsWith(it)) } }
    }
}
