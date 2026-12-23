package com.autoshoplist.data.source

import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import com.autoshoplist.data.Store
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Reads the public JSON offer feed behind iki.lt (the same data the IKI app shows).
 *
 * Shape: `{"weekly": [ {promo_id, title, description, meta_price, meta_price_old, meta_discount, ...} ]}`
 */
object IkiParser {

    const val FEED_URL = "https://iki.lt/wp-json/iki-app/v1/promos"

    fun parse(json: String): List<Deal> {
        val root = JSONObject(json)
        val deals = LinkedHashMap<String, Deal>()
        for (key in listOf("weekly", "monthly")) {
            val items = root.optJSONArray(key) ?: continue
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val deal = parseItem(item) ?: continue
                deals.putIfAbsent(deal.id, deal)
            }
        }
        return deals.values.toList()
    }

    private fun parseItem(o: JSONObject): Deal? {
        val promoId = o.str("promo_id") ?: o.str("post_id") ?: return null
        val title = o.str("title")?.let(::cleanText) ?: return null

        // Some deals have the percentage ("-20%") where the price should be.
        val priceText = o.str("meta_price")
        val percentAsPrice = priceText?.takeIf { '%' in it }
        val price = if (percentAsPrice == null) parsePrice(priceText) else null
        val secondPrice = parsePrice(o.str("meta_price_old"))
        // "SUTAUPOTE" means the second number is the amount saved, not the old price.
        val oldPrice = when {
            secondPrice == null -> null
            o.str("meta_price-text").equals("SUTAUPOTE", ignoreCase = true) && price != null ->
                roundCents(price + secondPrice)
            else -> secondPrice
        }

        val salesNote = o.str("meta_sales_note")?.takeUnless { it.equals("TIK", ignoreCase = true) }
        val badge = o.str("badge_text")
        val offerLabel = listOfNotNull(salesNote, badge).joinToString(" · ").ifBlank { null }

        val firstCategory = o.optJSONArray("categories")?.firstString()

        return Deal(
            id = "iki-$promoId",
            store = Store.IKI,
            title = title,
            details = o.str("description")?.let(::cleanText).orEmpty(),
            category = Category.fromIkiSlug(firstCategory),
            price = price,
            oldPrice = oldPrice,
            discountPercent = parsePercent(o.str("meta_discount") ?: percentAsPrice),
            offerLabel = offerLabel,
            imageUrl = o.str("image_url"),
            url = o.str("permalink"),
            validFrom = parseDate(o.str("active_from")),
            validTo = parseDate(o.str("active_to")),
            pigintuvas = o.str("market_price_text")?.takeIf { o.str("market") == "true" },
        )
    }

    private fun JSONObject.str(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() && it != "false" }
    }

    private fun JSONArray.firstString(): String? =
        (0 until length()).asSequence().map { optString(it) }.firstOrNull { it.isNotBlank() }

    internal fun parsePrice(text: String?): Double? =
        text?.replace(',', '.')?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull()?.takeIf { it > 0 }

    internal fun parsePercent(text: String?): Int? =
        text?.let { Regex("(\\d{1,3})").find(it)?.value?.toIntOrNull() }?.takeIf { it in 1..99 }

    internal fun parseDate(text: String?): LocalDate? =
        text?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.substring(0, 10)) }.getOrNull() }

    private fun roundCents(value: Double) = Math.round(value * 100) / 100.0

    internal fun cleanText(text: String): String =
        text.replace("&amp;", "&").replace("&quot;", "\"").replace("&#8222;", "„").replace("&#8220;", "“")
            .replace(Regex("\\s+"), " ").trim()
}
