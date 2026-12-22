package com.autoshoplist.ui

import com.autoshoplist.data.Deal
import com.autoshoplist.data.PricePeriod
import com.autoshoplist.data.PriceVerdict
import com.autoshoplist.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PriceTextsTest {

    private fun deal(details: String, price: Double? = 3.79, unitPrice: String? = null, store: Store = Store.IKI) =
        Deal(id = "x", store = store, title = "Prekė", details = details, price = price, unitPrice = unitPrice)

    @Test
    fun pricePerLitreOrKilo() {
        assertEquals("4,43\u00A0€/l", PriceTexts.perUnit(deal("855 ml, 4,43 Eur/l")))
        assertEquals("0,17\u00A0€/vnt.", PriceTexts.perUnit(deal("10 vnt., 0,17 Eur/vnt.")))
        assertEquals("16,61\u00A0€/kg", PriceTexts.perUnit(deal("300 g", unitPrice = "1 kg – 16,61 €", store = Store.MAXIMA)))
        assertEquals("7,58\u00A0€/kg", PriceTexts.perUnit(deal("500 g")))
        assertNull(PriceTexts.perUnit(deal("1 kg"))) // the same as the price itself
        assertNull(PriceTexts.perUnit(deal("300 g, 500 g")))
        assertNull(PriceTexts.perUnit(deal("500 g", price = null)))
    }

    @Test
    fun detailsLeaveOutThePricePerUnit() {
        assertEquals("IKI, 855 ml", PriceTexts.details(deal("855 ml, 4,43 Eur/l")))
        assertEquals("IKI, 250 g. Ir IKI EXPRESS", PriceTexts.details(deal("250 g, 7,96 Eur/kg. Ir IKI EXPRESS")))
        assertEquals("IKI, 10 vnt.", PriceTexts.details(deal("10 vnt., 0,17 Eur/vnt.")))
        assertEquals("IKI, Ir IKI EXPRESS", PriceTexts.details(deal("5,16 Eur/kg. Ir IKI EXPRESS")))
        assertEquals("IKI", PriceTexts.details(deal("5,16 Eur/kg")))
    }

    @Test
    fun cardsOnlyPointOutSomethingUseful() {
        val day = LocalDate.of(2026, 11, 17)
        assertEquals("Mažiausia per 3 mėn.", PriceTexts.note(PriceVerdict.Lowest(PriceVerdict.Span.THREE_MONTHS)))
        val cheaper = PriceVerdict.CheaperBefore(PricePeriod(day, day.plusDays(6), 1.59))
        assertEquals("Buvo pigiau: 1,59\u00A0€", PriceTexts.note(cheaper))
        assertEquals("Buvo pigiau: 1,59\u00A0€ (lapkričio 17\u00A0d.)", PriceTexts.full(cheaper))
        assertNull(PriceTexts.note(PriceVerdict.First))
        assertNull(PriceTexts.note(PriceVerdict.Same))
        assertEquals("lap.\u00A017", Format.shortDay(day, LocalDate.of(2026, 12, 22)))
        assertEquals("lap.\u00A017\n2026", Format.shortDay(day, LocalDate.of(2027, 12, 22)))
    }
}
