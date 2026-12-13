package com.autoshoplist.data.source

import com.autoshoplist.data.Category
import com.autoshoplist.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class MaximaParserTest {

    private val today = LocalDate.of(2026, 12, 13)

    private fun card(id: String, categories: String, title: String, priceTag: String, meta: String) = """
        <div class="swiper-slide" data-controller="offerCard" data-offerCard-offer-id="$id"
             data-categories-multiple="[&quot;SG_100_1&quot;,&quot;$categories&quot;]">
          <div class="card card-small is-pointer h-100"><div class="card-body offer-card d-flex flex-column">
            <div class="offer-image w-100"><img src="https://offers.example.com/media/$id.png" alt=""></div>
            <div class="w-100 mb-auto"><h4 class="mt-4"> $title </h4></div>
            <div class="offer-footer">
              <div class="offer-price-tag-wrapper">$priceTag</div>
              <div class="offer-price-tag-meta-wrapper"><div class="offer-price-tag__meta">$meta</div></div>
            </div>
          </div></div>
        </div>
    """

    private val html = """
        <html><body><div class="swiper-wrapper">
        ${card(
        "a1", "SG_CATEGORY_1", "Mandarinai*, 1 kg",
        """<div class="offer-price-tag offer-price-tag--specialWithRegularAndPercentage">
             <div class="offer-price-tag__price"><span class="offer-price-tag__price-integer">1</span>
               <div class="offer-price-tag__price-meta"><span class="offer-price-tag__price-fraction">29</span><span>€</span></div></div>
             <div class="offer-price-tag__bottom"><span class="offer-price-tag__old-price"> 1,99 € </span>
               <span class="offer-price-tag__bottom-discount"> -35% </span></div></div>""",
        """<div class="offer-price-tag__meta-line offer-price-tag__meta-date">Iki 12.14</div>""",
    )}
        ${card(
        "b2", "SG_CATEGORY_3", "Virtas kumpis BIOVELA*, 3 rūšių, 2 pak. × 90 g",
        """<div class="offer-price-tag offer-price-tag--quantityOrBundle">
             <div class="offer-price-tag__price"><span class="offer-price-tag__price-integer">2</span>
               <div class="offer-price-tag__price-meta"><span class="offer-price-tag__price-fraction">99</span></div></div>
             <div class="offer-price-tag__bottom"><span class="offer-price-tag__benefit">2 vnt. už</span></div></div>""",
        """<div class="offer-price-tag__meta-line offer-price-tag__meta-comparison">1 kg – 16,61 €</div>
           <div class="offer-price-tag__meta-line offer-price-tag__meta-date">Iki 12.14</div>""",
    )}
        ${card(
        "c3", "SG_CATEGORY_15", "Dušo želė NIVEA*",
        """<div class="offer-price-tag offer-price-tag--topPercentage">
             <div class="offer-price-tag__discount"><span class="offer-price-tag__discount-value">-25</span>
               <span class="offer-price-tag__discount-percent">%</span></div></div>""",
        """<div class="offer-price-tag__meta-line offer-price-tag__meta-date">12.29 - 01.04</div>""",
    )}
        ${card("a1", "SG_CATEGORY_1", "Mandarinai*, 1 kg", "", "")}
        </div></body></html>
    """

    @Test
    fun findsEachOfferOnce() {
        val deals = MaximaParser.parse(html, today)
        assertEquals(listOf("maxima-a1", "maxima-b2", "maxima-c3"), deals.map { it.id })
        deals.forEach { assertEquals(Store.MAXIMA, it.store) }
    }

    @Test
    fun priceWithOldPriceAndPercent() {
        val d = MaximaParser.parse(html, today).first { it.id == "maxima-a1" }
        assertEquals("Mandarinai", d.title)
        assertEquals("1 kg", d.details)
        assertEquals(1.29, d.price!!, 0.001)
        assertEquals(1.99, d.oldPrice!!, 0.001)
        assertEquals(35, d.discountPercent)
        assertEquals(Category.FRUIT_VEG, d.category)
        assertEquals(LocalDate.of(2026, 12, 14), d.validTo)
        assertNull(d.validFrom)
        assertEquals("https://offers.example.com/media/a1.png", d.imageUrl)
    }

    @Test
    fun bundleOffer() {
        val d = MaximaParser.parse(html, today).first { it.id == "maxima-b2" }
        assertEquals("Virtas kumpis BIOVELA", d.title)
        assertEquals("3 rūšių, 2 pak. × 90 g", d.details)
        assertEquals(2.99, d.price!!, 0.001)
        assertEquals("2 vnt. už", d.offerLabel)
        assertEquals("1 kg – 16,61 €", d.unitPrice)
        assertEquals(Category.MEAT, d.category)
    }

    @Test
    fun percentOnlyOfferAcrossNewYear() {
        val d = MaximaParser.parse(html, today).first { it.id == "maxima-c3" }
        assertNull(d.price)
        assertEquals(25, d.discountPercent)
        assertEquals(Category.COSMETICS, d.category)
        assertEquals(LocalDate.of(2026, 12, 29), d.validFrom)
        assertEquals(LocalDate.of(2027, 1, 4), d.validTo)
    }

    @Test
    fun validityYearIsClosestToToday() {
        val jan = LocalDate.of(2027, 1, 2)
        assertEquals(LocalDate.of(2026, 12, 31), MaximaParser.parseValidity("Iki 12.31", jan).second)
        assertEquals(null to null, MaximaParser.parseValidity("", jan))
    }

    @Test
    fun pageWithoutOffers() {
        assertEquals(0, MaximaParser.parse("<html><body>Nothing here</body></html>", today).size)
    }
}
