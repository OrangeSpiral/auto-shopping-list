package com.autoshoplist.prefs

import java.util.Locale

/** Something the user typed onto the shopping list, on offer or not. The name is unique in the list. */
data class OwnItem(val name: String, val checked: Boolean = false)

/** Changes to the user's own items. They stay until removed; new weekly deals do not touch them. */
object OwnItems {

    private const val MAX_LENGTH = 80
    private val amounts = setOf("kg", "g", "ml", "l", "vnt", "pak", "rit")

    fun cleanName(text: String): String =
        text.trim().replace(Regex("\\s+"), " ").take(MAX_LENGTH).trim()
            .replaceFirstChar { it.titlecase(Locale.forLanguageTag("lt")) }

    private fun same(a: String, b: String) = a.equals(b, ignoreCase = true)

    /** Puts the item first. One that is already there is not added twice, but moved up and unticked. */
    fun add(items: List<OwnItem>, text: String): List<OwnItem> {
        val name = cleanName(text)
        if (name.isEmpty()) return items
        val existing = items.firstOrNull { same(it.name, name) }
        return listOf(OwnItem(existing?.name ?: name)) + items.filterNot { same(it.name, name) }
    }

    fun toggle(items: List<OwnItem>, name: String): List<OwnItem> =
        items.map { if (it.name == name) it.copy(checked = !it.checked) else it }

    /** Undoes a removal: puts the items that are now missing back where they were in [before]. */
    fun putBack(items: List<OwnItem>, before: List<OwnItem>, removed: Set<String>): List<OwnItem> {
        val result = items.toMutableList()
        before.forEachIndexed { index, item ->
            if (item.name in removed && result.none { same(it.name, item.name) }) result.add(minOf(index, result.size), item)
        }
        return result
    }

    /** The words of an item to look for among the deals: "Pienas, 2 vnt." → "pienas". Null when nothing is left. */
    fun searchWords(text: String): String? =
        TextNorm.normalize(text).split(' ')
            .filter { word -> word !in amounts && word.none(Char::isDigit) }
            .joinToString(" ")
            .takeIf { it.length >= 3 }
}
