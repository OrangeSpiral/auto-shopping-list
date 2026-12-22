package com.autoshoplist.ui

import com.autoshoplist.data.Store
import com.autoshoplist.ui.theme.storeColors
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class FormatTest {

    @Test
    fun countedWordsFollowTheNumber() {
        assertEquals("1 akcija", Format.deals(1))
        assertEquals("2 akcijos", Format.deals(2))
        assertEquals("9 akcijos", Format.deals(9))
        assertEquals("0 akcijų", Format.deals(0))
        assertEquals("10 akcijų", Format.deals(10))
        assertEquals("11 akcijų", Format.deals(11))
        assertEquals("12 akcijų", Format.deals(12))
        assertEquals("21 akcija", Format.deals(21))
        assertEquals("111 akcijų", Format.deals(111))
        assertEquals("342 akcijos", Format.deals(342))
    }

    @Test
    fun datesAreLithuanian() {
        val today = LocalDate.of(2026, 12, 22)
        assertEquals("Baigiasi šiandien", Format.validUntil(today, today))
        assertEquals("Baigiasi rytoj", Format.validUntil(today.plusDays(1), today))
        assertEquals("Iki gruodžio 28\u00A0d.", Format.validUntil(LocalDate.of(2026, 12, 28), today))
        assertEquals("Iki sausio 4\u00A0d.", Format.validUntil(LocalDate.of(2027, 1, 4), today))
    }

    @Test
    fun updateTimeIsRelativeToToday() {
        val now = LocalDateTime.of(2026, 12, 22, 13, 0)
        fun millis(day: Int) = LocalDateTime.of(2026, 12, day, 9, 5).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals("atnaujinta šiandien 09:05", Format.updated(millis(22), now, ZoneOffset.UTC))
        assertEquals("atnaujinta vakar 09:05", Format.updated(millis(21), now, ZoneOffset.UTC))
        assertEquals("atnaujinta gruodžio 15\u00A0d. 09:05", Format.updated(millis(15), now, ZoneOffset.UTC))
        assertEquals("dar neatnaujinta", Format.updated(null))
    }

    @Test
    fun pricesAndUnitPrices() {
        assertEquals("2,19\u00A0€", Format.price(2.19))
        assertEquals("16,61\u00A0€/kg", Format.unitPrice("1 kg – 16,61 €"))
        assertEquals("iki 13,73\u00A0€/kg", Format.unitPrice("1 kg ≤ 13,73 €"))
        assertEquals("0,25\u00A0€/vnt.", Format.unitPrice("1 vnt. – 0,25 €"))
        assertEquals("kita kaina", Format.unitPrice("kita kaina"))
    }

    @Test
    fun iconsAreReadableOnEveryStoreColour() {
        for (store in Store.entries) {
            val (light, dark) = storeColors(store)
            val contrast = (light.luminance() + 0.05f) / (dark.luminance() + 0.05f)
            assertTrue("$store contrast is $contrast", contrast >= 4.5f)
        }
    }
}
