package com.autoshoplist.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PackSizeTest {

    private fun deal(title: String, details: String, price: Double? = 1.99, store: Store = Store.IKI, label: String? = null) =
        Deal(id = title + details, store = store, title = title, details = details, price = price, offerLabel = label)

    private fun key(text: String, price: Double? = null) = (PackSize.parse(text, price) as PackSize.Known).key

    @Test
    fun sizesAreReadTheWayTheStoresWriteThem() {
        assertEquals("855ml", key("Majonezas | 855 ml, 4,43 Eur/l"))
        assertEquals("1000ml", key("Pienas | 2,5 % rieb., 1 l"))
        assertEquals(key("Pienas | 1 l"), key("Pienas | 1000 ml"))
        assertEquals("500g", key("RAUGO DUONA 500G | 500 g, 3,98 Eur/kg. Ir IKI EXPRESS"))
        assertEquals("250g", key("Kepta duona | 250 g, 7,96 Eur/kg. Pasiūlymas galioja iki 2027 01 03"))
        assertEquals("10vnt", key("Kiaušiniai, rudu lukštu, Nr 2 | 10 vnt., 0,17 Eur/vnt."))
        assertEquals("24vnt", key("Tualetinis popierius | 3 sluoksnių, 1 rit. (24 vnt.)"))
        assertEquals("6200ml", key("Gruzdintuvė | 1 vnt., 6,2 l"))
        assertEquals("15ska", key("Skalbiklis | 15 skalb., 3 rūšių"))
    }

    @Test
    fun multipacksAreTheirOwnSize() {
        assertEquals(PackSize.Known("2x300g", 0.6, "kg"), PackSize.parse("Lazdelės | 2 pak. × 300 g"))
        assertEquals(PackSize.Known("8x100g", 0.8, "kg"), PackSize.parse("Grikiai | 1 dėž. (8 pak. × 100 g)"))
        assertEquals(PackSize.Known("2x120-130g", null, null), PackSize.parse("Traškučiai | 18 rūšių, 2 pak. × 120–130 g"))
    }

    @Test
    fun severalOrMissingSizesAreNotGuessed() {
        assertEquals(PackSize.Several, PackSize.parse("Varškei | 180 g, 500 g, 1 kg, 5 rūšių"))
        assertEquals(PackSize.Several, PackSize.parse("Padažas | 500 ml, 500 g"))
        assertEquals(PackSize.Several, PackSize.parse("Kapsulės | 3 rūšių, 1 pak. (60; 71; 81 vnt.)"))
        assertEquals(PackSize.Several, PackSize.parse("Skintos TULPĖS 9 vnt | 7 vnt., 35 cm"))
        assertEquals(PackSize.Unknown, PackSize.parse("Kavos kapsulės | 7 rūšių"))
        assertEquals(PackSize.Unknown, PackSize.parse("Mandarinai | 10 gėlių"))
    }

    @Test
    fun weightOfLooseGoodsComesFromThePricePerKilo() {
        assertEquals("500g", key("Briuselio kopūstai | 4,26 Eur/kg", 2.13))
        assertEquals("25g", key("Žirnių daigai | 51,60 Eur/kg", 1.29))
        assertEquals(PackSize.Unknown, PackSize.parse("Kopūstai | 4,26 Eur/kg"))
    }

    @Test
    fun everySizeHasItsOwnPriceHistory() {
        val big = deal("Majonezas HELLMANN'S ORIGINAL", "855 ml, 4,43 Eur/l")
        val small = big.copy(details = "300 ml, 6,63 Eur/l")
        assertEquals(big.productKey, small.productKey) // a thumbs up still counts for both
        assertNotEquals(big.priceKey, small.priceKey)
        assertNotEquals(big.priceKey, big.copy(store = Store.MAXIMA).priceKey)
        assertEquals(big.priceKey, big.copy(id = "x", details = "855 ml, 5,83 Eur/l", price = 4.99).priceKey)
        assertNotEquals(deal("DVARO grietinė", "30 % rieb., 380 g").priceKey, deal("DVARO grietinė", "15 % rieb., 380 g").priceKey)
        assertNotEquals(big.priceKey, big.copy(offerLabel = "2+1").priceKey)
        assertNull((big.copy(offerLabel = "2+1").packSize as PackSize.Known).amount)
        assertNull(big.copy(price = null).priceKey)
        assertNull(big.copy(details = "300 ml, 855 ml").priceKey)
    }
}
