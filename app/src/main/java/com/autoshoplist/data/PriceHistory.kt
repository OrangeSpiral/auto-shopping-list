package com.autoshoplist.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** A stretch of days during which a product was on offer for one price. */
data class PricePeriod(val from: LocalDate, val to: LocalDate, val price: Double)

/** How this week's price compares with the earlier ones. */
sealed interface PriceVerdict {
    /** Nothing to compare with yet. */
    data object First : PriceVerdict
    data class Lowest(val span: Span) : PriceVerdict
    data class CheaperBefore(val period: PricePeriod) : PriceVerdict

    /** Always on offer for this same price. */
    data object Same : PriceVerdict

    /** How far back the comparison reaches; [SO_FAR] while prices have not been saved for that long. */
    enum class Span { THREE_MONTHS, YEAR, SO_FAR }
}

/** Every price seen for one product, oldest first and the current one last. */
data class PriceCheck(val periods: List<PricePeriod>, val verdict: PriceVerdict, /** Since when prices are saved. */ val since: LocalDate) {
    val lowest: PricePeriod get() = periods.last { p -> p.price == periods.minOf { it.price } }
    val average: Double get() = periods.map { it.price }.average()
}

/**
 * The prices the app has seen, per [Deal.priceKey]. The stores only publish current offers, so this grows from the day
 * the app started saving, and only in weeks when the app is opened.
 */
data class PriceHistory(
    /** The day the first price was saved. */
    val since: LocalDate? = null,
    val products: Map<String, List<PricePeriod>> = emptyMap(),
) {
    /** Adds the prices of the offers that are valid [today]. Returns this same object when there is nothing new. */
    fun record(deals: List<Deal>, today: LocalDate): PriceHistory {
        val current = deals.filter { it.priceKey != null && it.isActiveOn(today) }.groupBy { it.priceKey!! }
        val updated = products.toMutableMap()
        for ((key, offers) in current) {
            val offer = offers.minBy { it.price!! }
            val old = products[key].orEmpty()
            val new = add(old, offer.price!!, offer.validFrom, offer.validTo, today)
            if (new != old) updated[key] = new
        }
        val oldest = today.minusDays(KEEP_DAYS)
        for ((key, periods) in updated.toMap()) {
            if (periods.first().to >= oldest) continue
            val kept = periods.filter { it.to >= oldest }
            if (kept.isEmpty()) updated.remove(key) else updated[key] = kept
        }
        return if (updated == products) this else PriceHistory(since ?: today, updated)
    }

    private fun add(old: List<PricePeriod>, price: Double, validFrom: LocalDate?, validTo: LocalDate?, today: LocalDate): List<PricePeriod> {
        var from = (validFrom ?: today).coerceIn(today.minusDays(MAX_OFFER_DAYS), today)
        val to = validTo ?: today
        val last = old.lastOrNull() ?: return listOf(PricePeriod(from, to, price))
        val before = old.dropLast(1)
        // MAXIMA does not say when an offer began, so a repeat of the same price within a week counts as one offer.
        if (last.price == price && from <= last.to.plusDays(SAME_OFFER_GAP)) {
            return before + last.copy(to = maxOf(last.to, to))
        }
        if (last.to < today) {
            if (from <= last.to) from = last.to.plusDays(1)
            return old + PricePeriod(from, to, price)
        }
        // The price changed during the offer. On the first day that is a correction by the store.
        if (validFrom == null) from = today
        return if (from <= last.from) before + PricePeriod(last.from, to, price)
        else before + last.copy(to = from.minusDays(1)) + PricePeriod(from, to, price)
    }

    /** Null for a deal whose price is not followed. */
    fun check(deal: Deal, today: LocalDate): PriceCheck? {
        val price = deal.price ?: return null
        val saved = products[deal.priceKey ?: return null].orEmpty()
        val last = saved.lastOrNull()
        // Not saved yet, or a second, dearer offer for the same thing: compare the price the card shows.
        val periods = if (last != null && last.price == price && last.to >= today) saved
        else saved + PricePeriod(minOf(deal.validFrom ?: today, today), deal.validTo ?: today, price)
        return PriceCheck(periods, verdict(periods.last(), periods.dropLast(1), today), since ?: today)
    }

    private fun verdict(now: PricePeriod, earlier: List<PricePeriod>, today: LocalDate): PriceVerdict {
        val threeMonths = today.minusMonths(3)
        val year = today.minusYears(1)
        val recent = earlier.filter { it.to >= threeMonths }
        val compared = recent.ifEmpty { earlier.filter { it.to >= year } }
        if (compared.isEmpty()) return PriceVerdict.First
        val cheapest = compared.minBy { it.price }
        if (cheapest.price < now.price) return PriceVerdict.CheaperBefore(compared.last { it.price == cheapest.price })
        if (compared.all { it.price == now.price }) return PriceVerdict.Same
        val start = if (recent.isEmpty()) year else threeMonths
        val span = when {
            since == null || since > start -> PriceVerdict.Span.SO_FAR
            recent.isEmpty() -> PriceVerdict.Span.YEAR
            else -> PriceVerdict.Span.THREE_MONTHS
        }
        return PriceVerdict.Lowest(span)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        since?.let { put("since", it.toString()) }
        put("products", JSONObject().apply {
            for ((key, periods) in products) {
                put(key, JSONArray(periods.map { JSONArray(listOf(it.from.toString(), it.to.toString(), it.price)) }))
            }
        })
    }

    companion object {
        /** Long enough for things bought once a year. */
        private const val KEEP_DAYS = 800L
        private const val MAX_OFFER_DAYS = 31L
        private const val SAME_OFFER_GAP = 7L

        fun fromJson(o: JSONObject): PriceHistory {
            val saved = o.getJSONObject("products")
            val products = LinkedHashMap<String, List<PricePeriod>>()
            for (key in saved.keys()) {
                val list = saved.getJSONArray(key)
                products[key] = (0 until list.length()).map { i ->
                    val p = list.getJSONArray(i)
                    PricePeriod(LocalDate.parse(p.getString(0)), LocalDate.parse(p.getString(1)), p.getDouble(2))
                }
            }
            return PriceHistory(o.optString("since").takeIf { it.isNotEmpty() }?.let(LocalDate::parse), products)
        }
    }
}

/** Keeps the [PriceHistory] in its own file, apart from the user's ratings and list. */
class PriceHistoryStore(private val file: File) {

    @Synchronized
    fun load(): PriceHistory {
        if (!file.exists()) return PriceHistory()
        return runCatching { PriceHistory.fromJson(JSONObject(file.readText())) }.getOrElse {
            // Years of prices could be in there, so an unreadable file is put aside instead of overwritten.
            file.renameTo(File(file.parentFile, file.name + ".unreadable"))
            PriceHistory()
        }
    }

    @Synchronized
    fun save(history: PriceHistory) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(history.toJson().toString())
        if (!tmp.renameTo(file)) {
            file.writeText(history.toJson().toString())
            tmp.delete()
        }
    }
}
