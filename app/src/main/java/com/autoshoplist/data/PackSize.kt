package com.autoshoplist.data

import com.autoshoplist.prefs.TextNorm
import java.util.Locale

/**
 * How much of a product a deal's price is for. Prices are only comparable for the same amount, so the price history
 * keeps every size apart.
 */
sealed interface PackSize {
    /**
     * [key] tells sizes apart ("855ml", "2x300g"). [amount] is the total in [unit] ("kg", "l", "vnt.", …), or null when
     * a price per unit would be a guess.
     */
    data class Known(val key: String, val amount: Double?, val unit: String?) : PackSize

    /** One price for several sizes; the store does not say which. */
    data object Several : PackSize

    data object Unknown : PackSize

    companion object {
        private const val NUMBER = "\\d+(?:[.,]\\d+)?"
        private const val RANGE = "$NUMBER(?:-$NUMBER)?"
        private const val WEIGHT = "kg|g|ml|l"
        private const val COUNT = "vnt|rit|skalb|lap[ųu]|lapeli[ųu]|pak|dėž|but"
        private const val WORD_END = "(?!\\p{L})"

        /** "2 pak. x 300 g" */
        private val multipack = Regex("(\\d+)\\s*(?:(?:$COUNT|skard|ind)\\.?)?\\s*x\\s*($RANGE)\\s*($WEIGHT|$COUNT)$WORD_END")
        private val single = Regex("(?<![\\d.,-])($RANGE)\\s*($WEIGHT|$COUNT)$WORD_END")

        /** "60; 71; 81 vnt." or "350, 750 g": numbers that share one unit. */
        private val list = Regex("(?<![\\d.,])$NUMBER\\s*[;,/]\\s+$NUMBER(?:\\s*[;,/]\\s+$NUMBER)*\\s*(?:$WEIGHT|$COUNT)$WORD_END")
        private val storeUnitPrice = Regex("($NUMBER)\\s*eur/(kg|l)$WORD_END")

        fun of(deal: Deal): PackSize {
            // IKI gives one price for the whole "2+1" set but the size of a single pack.
            val bundle = deal.offerLabel?.let { Regex("\\d\\+\\d").find(it)?.value }.takeIf { deal.store == Store.IKI }
            val size = parse("${deal.title} | ${deal.details}", deal.price)
            return if (bundle != null && size is Known) Known("$bundle ${size.key}", null, null) else size
        }

        internal fun parse(text: String, price: Double? = null): PackSize {
            var rest = text.lowercase(Locale.ROOT).replace('–', '-').replace('×', 'x').replace('\u00A0', ' ')
            if (list.containsMatchIn(rest)) return Several

            val packs = multipack.findAll(rest).map { it.destructured }.toList().map { (n, each, unit) -> Amount(n.toInt(), each, unit) }.distinct()
            rest = multipack.replace(rest, " ")
            if (packs.size > 1) return Several
            if (packs.size == 1) return packs.single().toKnown()

            val all = single.findAll(rest).map { it.destructured }.toList().map { (each, unit) -> Amount(1, each, unit) }.distinctBy { it.key }
            val weights = all.filter { it.isWeight }
            // "1 pak. (8 rit.)": the one pack is only the wrapping.
            val counts = all.filterNot { it.isWeight }.let { found -> found.filterNot { it.each == "1" }.ifEmpty { found.take(1) } }
            val found = weights.ifEmpty { counts }
            return when (found.size) {
                0 -> fromUnitPrice(rest, price) ?: Unknown
                1 -> found.single().toKnown()
                else -> Several
            }
        }

        /** Loose vegetables show only "4,26 Eur/kg"; together with the price that gives the weight of the pack. */
        private fun fromUnitPrice(text: String, price: Double?): PackSize? {
            val (perUnit, unit) = storeUnitPrice.find(text)?.destructured ?: return null
            val each = perUnit.toNumber()
            if (price == null || each <= 0) return null
            val exact = price / each * 1000
            val step = if (exact < 100) 5 else 10
            val rounded = Math.round(exact / step) * step
            if (rounded <= 0) return null
            return Amount(1, rounded.toString(), if (unit == "kg") "g" else "ml").toKnown()
        }

        private data class Amount(val packs: Int, val each: String, val unit: String) {
            val isWeight get() = unit in setOf("kg", "g", "ml", "l")

            /** Null for a range such as "120-130". */
            private val number: Double? = if ('-' in each) null else each.toNumber()

            val key: String = (if (packs > 1) "${packs}x" else "") + when {
                number == null -> each + unit
                unit == "kg" -> trimmed(number * 1000) + "g"
                unit == "l" -> trimmed(number * 1000) + "ml"
                else -> trimmed(number) + unit.take(3)
            }

            fun toKnown(): Known {
                val total = number?.times(packs)
                return when {
                    total == null || total <= 0 -> Known(key, null, null)
                    unit == "g" || unit == "ml" -> Known(key, total / 1000, if (unit == "g") "kg" else "l")
                    unit == "kg" || unit == "l" -> Known(key, total, unit)
                    unit == "vnt" || unit == "rit" || unit == "skalb" -> Known(key, total, "$unit.")
                    else -> Known(key, null, null)
                }
            }
        }

        private fun String.toNumber() = replace(',', '.').toDouble()
        private fun trimmed(value: Double): String = (Math.round(value * 100) / 100.0).let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
    }
}

private val fat = Regex("(\\d+(?:[.,]\\d+)?(?:\\s*[-–]\\s*\\d+(?:[.,]\\d+)?)?)\\s*%\\s*rieb")
private val length = Regex("(\\d+)\\s*cm(?!\\p{L})")

/**
 * Identifies a product of one exact size in one store, for comparing prices: 855 ml and 300 ml of the same mayonnaise
 * are two, and so are cream with 30 % and 15 % fat. Null when its size is not clear. Deals without a price are told apart
 * by [discountKeyOf].
 */
internal fun priceKeyOf(deal: Deal): String? {
    if (deal.price == null) return discountKeyOf(deal)
    val size = deal.packSize as? PackSize.Known ?: return null
    val text = "${deal.title} | ${deal.details}".lowercase(Locale.ROOT)
    val extras = fat.findAll(text).map { it.groupValues[1].filterNot(Char::isWhitespace).replace(',', '.').replace('–', '-') + "%" } +
        length.findAll(text).map { it.groupValues[1] + "cm" }
    return (listOf(deal.productKey, size.key) + extras.distinct().sorted()).joinToString("|")
}

/**
 * Identifies what a deal with only a percentage is for, often a whole brand ("Elementams DURACELL"). Several sizes are
 * no problem here, but one clear size is kept apart. Null when the deal has no percentage either.
 */
private fun discountKeyOf(deal: Deal): String? {
    if (deal.followedValue == null) return null
    val what = when (deal.store) {
        // IKI's details also list how many kinds there are, which changes from week to week.
        Store.IKI -> (deal.packSize as? PackSize.Known)?.key
        // MAXIMA's details are the rest of the name: "Sultims, nektarams ir sulčių gėrimams WELL DONE".
        Store.MAXIMA -> TextNorm.normalize(deal.details)
    }
    // "Perkant 2 ar daugiau" is another offer than the same percentage without a condition.
    val condition = deal.offerLabel?.takeIf { label -> label.any(Char::isDigit) }?.let(TextNorm::normalize)
    return (listOf(deal.productKey, "%") + listOfNotNull(what, condition).filter { it.isNotEmpty() }).joinToString("|")
}
