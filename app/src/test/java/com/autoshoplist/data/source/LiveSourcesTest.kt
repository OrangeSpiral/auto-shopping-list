package com.autoshoplist.data.source

import com.autoshoplist.data.Category
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Checks the real store websites. Skipped by default; run with
 * `LIVE_TESTS=1 ./gradlew testDebugUnitTest --tests '*LiveSourcesTest*'`.
 */
class LiveSourcesTest {

    private fun live() = assumeTrue("Set LIVE_TESTS=1 to run", System.getenv("LIVE_TESTS") == "1")

    @Test
    fun ikiFeedHasDeals() {
        live()
        val deals = IkiParser.parse(Http.get(IkiParser.FEED_URL, "application/json"))
        println("IKI: ${deals.size} deals, ${deals.groupingBy { it.category }.eachCount()}")
        assertTrue("expected many IKI deals, got ${deals.size}", deals.size > 50)
        assertTrue(deals.count { it.category != Category.OTHER } > deals.size * 0.9)
        assertTrue(deals.count { it.price != null || it.effectiveDiscount != null } > deals.size * 0.8)
        assertTrue(deals.all { it.validTo != null })
        // Some weeks may have none, so only what is there is checked.
        val pigintuvas = deals.filter { it.pigintuvas != null }
        pigintuvas.forEach { println("PIGINTUVAS ${it.title} | ${it.price} ${it.effectiveDiscount} | ${it.pigintuvas} | ${it.priceKey}") }
        assertTrue("too many Pigintuvas deals: ${pigintuvas.size}", pigintuvas.size < 40)
    }

    @Test
    fun maximaPageHasDeals() {
        live()
        val deals = MaximaParser.parse(Http.get(MaximaParser.PAGE_URL, "text/html"), LocalDate.now())
        println("MAXIMA: ${deals.size} deals, ${deals.groupingBy { it.category }.eachCount()}")
        assertTrue("expected many MAXIMA deals, got ${deals.size}", deals.size > 50)
        assertTrue(deals.count { it.category != Category.OTHER } > deals.size * 0.8)
        assertTrue(deals.count { it.price != null || it.effectiveDiscount != null } > deals.size * 0.9)
        assertTrue(deals.count { it.imageUrl != null } > deals.size * 0.9)
        assertTrue(deals.all { it.validTo != null })
    }

    @Test
    fun mostPricesCanBeFollowed() {
        live()
        val deals = IkiParser.parse(Http.get(IkiParser.FEED_URL, "application/json")) +
            MaximaParser.parse(Http.get(MaximaParser.PAGE_URL, "text/html"), LocalDate.now())
        val priced = deals.filter { it.price != null }
        val followed = priced.filter { it.priceKey != null }
        println("PRICES: ${deals.size} deals, ${priced.size} with a price, ${followed.size} followed")
        priced.forEach { println("SIZE ${it.priceKey ?: it.packSize} << ${it.title} | ${it.details} | ${it.price} ${it.offerLabel} ${it.unitPrice}") }
        assertTrue("only ${followed.size} of ${priced.size}", followed.size > priced.size * 0.7)
    }

    @Test
    fun discountsWithoutAPriceCanBeFollowed() {
        live()
        val deals = IkiParser.parse(Http.get(IkiParser.FEED_URL, "application/json")) +
            MaximaParser.parse(Http.get(MaximaParser.PAGE_URL, "text/html"), LocalDate.now())
        val percent = deals.filter { it.price == null && it.discountPercent != null }
        val followed = percent.filter { it.priceKey != null }
        println("DISCOUNTS: ${deals.count { it.price == null }} without a price, ${percent.size} with a percentage, ${followed.size} followed")
        followed.forEach { println("PERCENT ${it.priceKey} << ${it.title} | ${it.details} | ${it.discountPercent} ${it.offerLabel}") }
        val mixed = followed.groupBy { it.priceKey }.filterValues { same -> same.distinctBy { it.discountPercent }.size > 1 }
        assertTrue("two discounts under one key: $mixed", mixed.size <= 2)
        assertTrue("only ${followed.size} of ${percent.size}", percent.isNotEmpty() && followed.size == percent.size)
    }
}
