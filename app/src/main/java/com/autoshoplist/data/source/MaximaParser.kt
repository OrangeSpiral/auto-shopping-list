package com.autoshoplist.data.source

import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import com.autoshoplist.data.Store
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.time.LocalDate
import java.time.MonthDay

/**
 * Reads the offer cards on maxima.lt/pasiulymai (the same offers the MAXIMA app shows).
 *
 * Each offer is a `data-controller="offerCard"` element with a title (`h4`), a price tag and a
 * "Iki 12.14" (until) date. Three price tag styles exist: new + old price + percentage,
 * a bundle ("2 vnt. už" + price) and a percentage only ("-25 %").
 */
object MaximaParser {

    const val PAGE_URL = "https://www.maxima.lt/pasiulymai"

    fun parse(html: String, today: LocalDate, baseUrl: String = PAGE_URL): List<Deal> {
        val doc = Jsoup.parse(html, baseUrl)
        val deals = LinkedHashMap<String, Deal>()
        for (card in doc.select("[data-controller=offerCard]")) {
            val deal = parseCard(card, today) ?: continue
            deals.putIfAbsent(deal.id, deal)
        }
        return deals.values.toList()
    }

    private fun parseCard(card: Element, today: LocalDate): Deal? {
        val id = card.attr("data-offercard-offer-id").ifBlank { return null }
        val title = card.selectFirst("h4")?.text()?.let(::cleanTitle)?.ifBlank { null } ?: return null

        val integer = card.selectFirst(".offer-price-tag__price-integer")?.text()?.trim()
        val fraction = card.selectFirst(".offer-price-tag__price-fraction")?.text()?.trim()
        val price = if (integer.isNullOrEmpty()) null else "$integer.${fraction?.ifEmpty { "00" } ?: "00"}".toDoubleOrNull()

        val oldPrice = card.selectFirst(".offer-price-tag__old-price")?.text()?.let(IkiParser::parsePrice)
        val discount = (
            card.selectFirst(".offer-price-tag__bottom-discount")?.text()
                ?: card.selectFirst(".offer-price-tag__discount-value")?.text()
            )?.let(IkiParser::parsePercent)
        val benefit = card.selectFirst(".offer-price-tag__benefit")?.text()?.trim()?.ifBlank { null }
        val unitPrice = card.selectFirst(".offer-price-tag__meta-comparison")?.text()?.trim()?.ifBlank { null }
        val (validFrom, validTo) = parseValidity(card.selectFirst(".offer-price-tag__meta-date")?.text(), today)

        val categoryNumber = Regex("SG_CATEGORY_(\\d+)")
            .find(card.attr("data-categories-multiple"))?.groupValues?.get(1)?.toIntOrNull()

        val image = card.selectFirst(".offer-image img")?.let { img ->
            img.absUrl("src").ifBlank { img.absUrl("data-src") }
        }?.ifBlank { null }

        return Deal(
            id = "maxima-$id",
            store = Store.MAXIMA,
            title = title.substringBefore(", ").trim().ifEmpty { title },
            details = title.substringAfter(", ", "").trim(),
            category = Category.fromMaximaNumber(categoryNumber),
            price = price,
            oldPrice = oldPrice,
            discountPercent = discount,
            offerLabel = benefit,
            unitPrice = unitPrice,
            imageUrl = image,
            url = PAGE_URL,
            validFrom = validFrom,
            validTo = validTo,
        )
    }

    /** "Iki 12.14" → (null, 12-14); "12.08 - 12.14" → (12-08, 12-14). The year is picked closest to [today]. */
    internal fun parseValidity(text: String?, today: LocalDate): Pair<LocalDate?, LocalDate?> {
        if (text.isNullOrBlank()) return null to null
        val dates = Regex("(\\d{1,2})\\.(\\d{1,2})").findAll(text).mapNotNull { m ->
            val month = m.groupValues[1].toInt()
            val day = m.groupValues[2].toInt()
            runCatching { closestDate(MonthDay.of(month, day), today) }.getOrNull()
        }.toList()
        return when (dates.size) {
            0 -> null to null
            1 -> null to dates[0]
            else -> dates.first() to dates.last()
        }
    }

    private fun closestDate(monthDay: MonthDay, today: LocalDate): LocalDate =
        listOf(today.year - 1, today.year, today.year + 1)
            .map { monthDay.atYear(it) }
            .minBy { kotlin.math.abs(it.toEpochDay() - today.toEpochDay()) }

    /** Removes the "*" footnote markers MAXIMA puts after product names. */
    private fun cleanTitle(text: String): String =
        text.replace("*", "").replace(Regex("\\s+"), " ").replace(" ,", ",").trim()
}
