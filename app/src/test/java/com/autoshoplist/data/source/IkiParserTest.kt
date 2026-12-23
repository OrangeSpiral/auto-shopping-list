package com.autoshoplist.data.source

import com.autoshoplist.data.Category
import com.autoshoplist.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class IkiParserTest {

    private val feed = """
        {
          "text": {"weekly": "Šios savaitės pasiūlymai"},
          "weekly": [
            {
              "promo_id": 101, "post_id": 1, "title": "Pienas DVARO", "description": "2,5 % rieb., 1 l",
              "image_url": "https://example.com/milk.jpg", "meta_price": "0.99", "meta_price_old": "1.49",
              "meta_price-text": "Įprasta kaina", "meta_sales_note": "TIK",
              "active_from": "2026-12-07 00:05:00", "active_to": "2026-12-13 23:55:00",
              "categories": ["pieno-gaminiai-ir-kiausiniai"], "badge_text": "",
              "permalink": "https://iki.lt/akcijos/pienas/"
            },
            {
              "promo_id": 102, "post_id": 2, "title": "Sviestinis kruasanas", "description": "60 g",
              "meta_price": "1.20", "meta_price_old": "0.40", "meta_price-text": "SUTAUPOTE",
              "meta_sales_note": "3+1", "active_from": "2026-12-07 00:05:00", "active_to": "2026-12-13 23:55:00",
              "categories": ["duona-ir-jos-gaminiai"]
            },
            {
              "promo_id": 103, "post_id": 3, "title": "Šampūnams &amp; balzamams NIVEA", "description": "Įvairių rūšių",
              "meta_price": "", "meta_price_old": "", "meta_discount": "-40%",
              "active_from": "2026-12-10 00:05:00", "active_to": "2026-12-13 23:55:00",
              "categories": ["kosmetikos-ir-higienos-prekes"], "badge_text": "Šį savaitgalį"
            },
            {
              "promo_id": 104, "post_id": 4, "title": "Skintoms gėlėms", "description": "",
              "meta_price": "", "meta_discount": "-20%", "categories": ["augalai"],
              "active_from": "2026-12-07 00:05:00", "active_to": "2026-12-13 23:55:00"
            },
            {"promo_id": 101, "title": "Duplicate of the milk deal", "categories": []},
            {"title": "No id, skipped"}
          ],
          "monthly": []
        }
    """.trimIndent()

    @Test
    fun parsesAllValidDealsOnce() {
        val deals = IkiParser.parse(feed)
        assertEquals(listOf("iki-101", "iki-102", "iki-103", "iki-104"), deals.map { it.id })
        deals.forEach { assertEquals(Store.IKI, it.store) }
    }

    @Test
    fun readsPricesDatesAndCategory() {
        val milk = IkiParser.parse(feed).first { it.id == "iki-101" }
        assertEquals("Pienas DVARO", milk.title)
        assertEquals("2,5 % rieb., 1 l", milk.details)
        assertEquals(0.99, milk.price!!, 0.001)
        assertEquals(1.49, milk.oldPrice!!, 0.001)
        assertEquals(34, milk.effectiveDiscount)
        assertNull(milk.offerLabel) // "TIK" (only) is not shown as a label
        assertEquals(Category.DAIRY_EGGS, milk.category)
        assertEquals(LocalDate.of(2026, 12, 7), milk.validFrom)
        assertEquals(LocalDate.of(2026, 12, 13), milk.validTo)
        assertEquals("https://example.com/milk.jpg", milk.imageUrl)
    }

    @Test
    fun savedAmountIsTurnedIntoOldPrice() {
        val croissant = IkiParser.parse(feed).first { it.id == "iki-102" }
        assertEquals(1.20, croissant.price!!, 0.001)
        assertEquals(1.60, croissant.oldPrice!!, 0.001)
        assertEquals("3+1", croissant.offerLabel)
    }

    @Test
    fun percentOnlyDealsAndBadges() {
        val shampoo = IkiParser.parse(feed).first { it.id == "iki-103" }
        assertNull(shampoo.price)
        assertEquals(40, shampoo.effectiveDiscount)
        assertEquals("Šampūnams & balzamams NIVEA", shampoo.title)
        assertEquals("Šį savaitgalį", shampoo.offerLabel)
        assertEquals(Category.COSMETICS, shampoo.category)
        assertEquals(Category.PLANTS, IkiParser.parse(feed).first { it.id == "iki-104" }.category)
    }

    @Test
    fun pigintuvasOffersAndPercentageInThePriceField() {
        val deals = IkiParser.parse(
            """{"weekly": [
              {"promo_id": 1, "title": "Ghee AMRITA", "description": "500 g", "meta_price": "7.29", "meta_price_old": "10.99", "market": "true", "market_price_text": "5,99"},
              {"promo_id": 2, "title": "Sausainiams BIRŽŲ DUONA", "description": "4 rūšių", "meta_price": "-20%", "market": "true", "market_price_text": "-40%"},
              {"promo_id": 3, "title": "Pienas", "meta_price": "0.99", "market": "false", "market_price_text": "0,89"},
              {"promo_id": 4, "title": "Duona", "meta_price": "0.99", "market": true, "market_price_text": ""}
            ]}""",
        )
        assertEquals(listOf("5,99", "-40%", null, null), deals.map { it.pigintuvas })
        // The price everyone pays, and its history, stay as they are.
        assertEquals(7.29, deals[0].price!!, 0.001)
        assertEquals(7.29, deals[0].followedValue!!, 0.001)
        assertEquals(deals[0].copy(pigintuvas = null).priceKey, deals[0].priceKey)
        assertNull(deals[1].price)
        assertEquals(20, deals[1].effectiveDiscount)
    }

    @Test
    fun emptyFeedGivesNoDeals() {
        assertEquals(0, IkiParser.parse("""{"weekly": []}""").size)
        assertEquals(0, IkiParser.parse("""{}""").size)
    }
}
