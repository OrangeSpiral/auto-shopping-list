package com.autoshoplist.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    private val lt: Locale = Locale.forLanguageTag("lt-LT")
    private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val timeFormat = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH)

    fun price(value: Double): String = String.format(lt, "%.2f €", value)

    fun validUntil(date: LocalDate?, today: LocalDate = LocalDate.now()): String? = when {
        date == null -> null
        date == today -> "Ends today"
        date == today.plusDays(1) -> "Ends tomorrow"
        else -> "Until ${date.format(dayFormat)}"
    }

    fun updated(epochMillis: Long?): String =
        if (epochMillis == null || epochMillis <= 0) "never"
        else Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(timeFormat)
}
