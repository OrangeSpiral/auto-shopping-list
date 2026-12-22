package com.autoshoplist.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class PriceHistoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val monday = LocalDate.of(2026, 12, 21)

    private fun offer(price: Double, from: LocalDate?, to: LocalDate?, details: String = "855 ml") =
        Deal(id = "$from$price$details", store = Store.IKI, title = "Majonezas", details = details, price = price, validFrom = from, validTo = to)

    private fun week(start: LocalDate, price: Double) = offer(price, start, start.plusDays(6))
    private fun PriceHistory.of(deal: Deal) = products.getValue(deal.priceKey!!)

    @Test
    fun openingTheAppOftenSavesAnOfferOnce() {
        val deal = week(monday, 3.79)
        val first = PriceHistory().record(listOf(deal), monday.plusDays(1))
        assertEquals(listOf(PricePeriod(monday, monday.plusDays(6), 3.79)), first.of(deal))
        assertEquals(monday.plusDays(1), first.since)
        assertSame(first, first.record(listOf(deal), monday.plusDays(3)))
    }

    @Test
    fun laterOffersAreAddedAndRepeatsOfOnePriceAreOneOffer() {
        val later = monday.plusWeeks(4)
        var h = PriceHistory().record(listOf(week(monday, 3.79)), monday)
        h = h.record(listOf(week(monday.plusWeeks(1), 3.79)), monday.plusWeeks(1))
        h = h.record(listOf(week(later, 4.29)), later)
        assertEquals(
            listOf(PricePeriod(monday, monday.plusDays(13), 3.79), PricePeriod(later, later.plusDays(6), 4.29)),
            h.of(week(later, 4.29)),
        )
    }

    @Test
    fun priceChangesDuringAnOffer() {
        val first = PriceHistory().record(listOf(week(monday, 3.79)), monday)
        // Same first day: the store corrected it.
        assertEquals(listOf(4.79), first.record(listOf(week(monday, 4.79)), monday.plusDays(1)).of(week(monday, 1.0)).map { it.value })
        // A new offer that starts before the old one ends.
        val overlap = first.record(listOf(week(monday.plusDays(3), 2.99)), monday.plusDays(3)).of(week(monday, 1.0))
        assertEquals(listOf(PricePeriod(monday, monday.plusDays(2), 3.79), PricePeriod(monday.plusDays(3), monday.plusDays(9), 2.99)), overlap)
    }

    @Test
    fun aShorterCheaperOfferIsNotForgotten() {
        val short = offer(1.99, monday, monday.plusDays(3))
        val long = offer(2.49, monday, monday.plusDays(6))
        var h = PriceHistory().record(listOf(long, short), monday)
        assertEquals(listOf(1.99), h.of(short).map { it.value })
        h = h.record(listOf(long, short), monday.plusDays(4))
        assertEquals(listOf(PricePeriod(monday, monday.plusDays(3), 1.99), PricePeriod(monday.plusDays(4), monday.plusDays(6), 2.49)), h.of(long))
    }

    @Test
    fun offerWithoutStartDateBeginsWhenFirstSeen() {
        val deal = offer(2.99, null, monday.plusDays(10))
        val h = PriceHistory().record(listOf(deal), monday.plusDays(2))
        assertEquals(listOf(PricePeriod(monday.plusDays(2), monday.plusDays(10), 2.99)), h.of(deal))
        assertSame(h, h.record(listOf(deal), monday.plusDays(4)))
    }

    @Test
    fun onlyClearCurrentPricesAreSaved() {
        val ended = week(monday.minusWeeks(2), 1.0)
        val several = offer(2.0, monday, monday.plusDays(6), details = "300 ml, 855 ml")
        val noPrice = week(monday, 1.0).copy(price = null)
        val empty = PriceHistory()
        assertSame(empty, empty.record(listOf(ended, several, noPrice), monday))
        assertNull(empty.check(several, monday))
        assertNull(empty.check(noPrice, monday))
        // A price that is not saved yet is shown on its own.
        assertEquals(PriceCheck(listOf(PricePeriod(monday, monday.plusDays(6), 3.0)), PriceVerdict.First, monday), empty.check(week(monday, 3.0), monday))
    }

    @Test
    fun sizesAreNotMixed() {
        val big = week(monday, 3.79)
        val small = offer(1.99, monday, monday.plusDays(6), details = "300 ml")
        val h = PriceHistory().record(listOf(big, small), monday)
        assertEquals(PriceVerdict.First, h.check(big, monday)!!.verdict)
        assertEquals(listOf(3.79), h.of(big).map { it.value })
        assertEquals(listOf(1.99), h.of(small).map { it.value })
    }

    @Test
    fun verdictComparesWithEarlierPrices() {
        fun verdict(since: LocalDate, vararg weeksAgoAndPrice: Pair<Long, Double>): PriceVerdict {
            val now = week(monday, 3.79)
            val periods = weeksAgoAndPrice.map { (weeks, price) -> monday.minusWeeks(weeks).let { PricePeriod(it, it.plusDays(6), price) } }
            return PriceHistory(since, mapOf(now.priceKey!! to periods)).record(listOf(now), monday).check(now, monday)!!.verdict
        }
        val long = monday.minusYears(2)
        assertEquals(PriceVerdict.First, verdict(long))
        assertEquals(PriceVerdict.Best(PriceVerdict.Span.SO_FAR), verdict(monday.minusWeeks(5), 5L to 4.29))
        assertEquals(PriceVerdict.Best(PriceVerdict.Span.THREE_MONTHS), verdict(long, 30L to 2.99, 5L to 4.29))
        assertEquals(3.59, (verdict(long, 8L to 3.59, 5L to 4.29) as PriceVerdict.BetterBefore).period.value, 0.0)
        assertEquals(PriceVerdict.Same, verdict(long, 8L to 3.79, 5L to 3.79))
        // Bought once a year: nothing in three months, so a year is compared.
        assertEquals(PriceVerdict.Best(PriceVerdict.Span.YEAR), verdict(long, 40L to 4.99))
        assertEquals(2.99, (verdict(long, 40L to 2.99) as PriceVerdict.BetterBefore).period.value, 0.0)
    }

    @Test
    fun oldPricesAreDroppedAfterMoreThanTwoYears() {
        val deal = week(monday, 3.79)
        val old = monday.minusDays(900).let { PricePeriod(it, it, 1.0) }
        val yearAgo = monday.minusDays(380).let { PricePeriod(it, it, 2.0) }
        val h = PriceHistory(old.from, mapOf(deal.priceKey!! to listOf(old, yearAgo), "gone" to listOf(old))).record(listOf(deal), monday)
        assertEquals(listOf(2.0, 3.79), h.of(deal).map { it.value })
        assertTrue("gone" !in h.products)
    }

    @Test
    fun historyIsSavedAndAnUnreadableFileIsKept() {
        val file = File(folder.root, "prices.json")
        val store = PriceHistoryStore(file)
        assertEquals(PriceHistory(), store.load())
        val h = PriceHistory().record(listOf(week(monday, 3.79)), monday)
        store.save(h)
        assertEquals(h, store.load())
        assertEquals(h, PriceHistory.fromJson(JSONObject(h.toJson().toString())))
        file.writeText("{broken")
        assertEquals(PriceHistory(), store.load())
        assertEquals("{broken", File(folder.root, "prices.json.unreadable").readText())
    }

    private fun percent(off: Int, from: LocalDate = monday, title: String = "Elementams DURACELL", details: String = "", label: String? = null, store: Store = Store.MAXIMA) =
        Deal(id = "$title$off$from", store = store, title = title, details = details, discountPercent = off, offerLabel = label, validFrom = from, validTo = from.plusDays(6))

    @Test
    fun withoutAPriceTheDiscountIsFollowed() {
        val start = monday.minusWeeks(10)
        var h = PriceHistory().record(listOf(week(start.minusWeeks(1), 3.79)), start.minusWeeks(1))
        assertNull(h.discountsSince)
        h = h.record(listOf(percent(50, start)), start)
        h = h.record(listOf(percent(30, monday.minusWeeks(5))), monday.minusWeeks(5))
        // Prices were saved before discounts were, and each counts from its own first day.
        assertEquals(start.minusWeeks(1), h.since)
        assertEquals(start, h.discountsSince)

        val less = h.check(percent(40), monday)!!
        assertEquals(PriceVerdict.BetterBefore(PricePeriod(start, start.plusDays(6), 50.0)), less.verdict)
        assertEquals(Followed.DISCOUNT, less.followed)
        assertEquals(start, less.since)
        assertEquals(50.0, less.best, 0.0)
        assertEquals(40.0, less.average, 0.0)
        assertEquals(PriceVerdict.Best(PriceVerdict.Span.SO_FAR), h.check(percent(60), monday)!!.verdict)
        assertEquals(PriceVerdict.Best(PriceVerdict.Span.THREE_MONTHS), h.copy(discountsSince = monday.minusYears(1)).check(percent(60), monday)!!.verdict)
        assertEquals(h, PriceHistory.fromJson(JSONObject(h.toJson().toString())))
    }

    @Test
    fun theBiggestOfTwoDiscountsIsSaved() {
        val h = PriceHistory().record(listOf(percent(30), percent(50), percent(40)), monday)
        assertEquals(listOf(50.0), h.of(percent(30)).map { it.value })
    }

    @Test
    fun discountsAreOnlyComparedWithTheSameOffer() {
        fun same(a: Deal, b: Deal) = a.priceKey == b.priceKey
        // A condition makes it another offer; "this weekend" does not.
        assertTrue(!same(percent(40), percent(40, label = "Perkant 2 ar daugiau")))
        assertTrue(same(percent(40), percent(40, label = "Šį savaitgalį")))
        // The rest of MAXIMA's name counts, IKI's number of kinds does not.
        assertTrue(!same(percent(20, title = "Sultims", details = "nektarams WELL DONE"), percent(20, title = "SULTIMS", details = "SULČIŲ GĖRIMAMS")))
        assertTrue(same(percent(20, details = "4 rūšių", store = Store.IKI), percent(20, details = "Įvairių rūšių. Ir IKI EXPRESS", store = Store.IKI)))
        assertTrue(!same(percent(20, details = "1 l, 5 rūšių", store = Store.IKI), percent(20, details = "500 ml, 5 rūšių", store = Store.IKI)))
        // Never with a price, nor for "1+1", which has neither.
        assertTrue(!same(percent(20, details = "1 l"), percent(20, details = "1 l").copy(price = 1.0)))
        assertNull(percent(20, label = "1+1").copy(discountPercent = null).priceKey)
        assertNull(PriceHistory().check(percent(0), monday))
    }

    @Test
    fun pricesSavedBeforeDiscountsWereFollowedAreKept() {
        val file = File(folder.root, "prices.json")
        val key = week(monday, 3.79).priceKey!!
        file.writeText("""{"version":1,"since":"2026-12-14","products":{"$key":[["2026-12-14","2026-12-20",3.59]]}}""")
        val h = PriceHistoryStore(file).load().record(listOf(week(monday, 3.79), percent(50)), monday)
        assertEquals(LocalDate.of(2026, 12, 14), h.since)
        assertEquals(monday, h.discountsSince)
        assertEquals(listOf(3.59, 3.79), h.of(week(monday, 3.79)).map { it.value })
    }
}
