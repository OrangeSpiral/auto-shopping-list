package com.autoshoplist.ui

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/** Prices, dates and counted words the way they are written in Lithuanian. */
object Format {
    val lt: Locale = Locale.forLanguageTag("lt-LT")

    /** Genitive month names, as used in dates: "gruodžio 28 d.". */
    private val months = listOf(
        "sausio", "vasario", "kovo", "balandžio", "gegužės", "birželio",
        "liepos", "rugpjūčio", "rugsėjo", "spalio", "lapkričio", "gruodžio",
    )

    fun price(value: Double): String = String.format(lt, "%.2f\u00A0€", value)

    /** The old price next to the new one, without the euro sign. */
    fun oldPrice(value: Double): String = String.format(lt, "%.2f", value)

    fun day(date: LocalDate): String = "${months[date.monthValue - 1]} ${date.dayOfMonth}\u00A0d."

    private val shortMonths = listOf("sau", "vas", "kov", "bal", "geg", "bir", "lie", "rgp", "rgs", "spa", "lap", "gru")

    /** For the price chart: "gru. 21", with the year below it when that is long ago. */
    fun shortDay(date: LocalDate, today: LocalDate = LocalDate.now()): String =
        "${shortMonths[date.monthValue - 1]}.\u00A0${date.dayOfMonth}" + if (date < today.minusMonths(10)) "\n${date.year}" else ""

    fun validUntil(date: LocalDate?, today: LocalDate = LocalDate.now()): String? = when {
        date == null -> null
        date == today -> "Baigiasi šiandien"
        date == today.plusDays(1) -> "Baigiasi rytoj"
        else -> "Iki ${day(date)}"
    }

    fun updated(epochMillis: Long?, now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        if (epochMillis == null || epochMillis <= 0) return "dar neatnaujinta"
        val time = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDateTime()
        val clock = String.format(lt, "%02d:%02d", time.hour, time.minute)
        return when (time.toLocalDate()) {
            now.toLocalDate() -> "atnaujinta šiandien $clock"
            now.toLocalDate().minusDays(1) -> "atnaujinta vakar $clock"
            else -> "atnaujinta ${day(time.toLocalDate())} $clock"
        }
    }

    /** "1 kg – 16,61 €" → "16,61 €/kg"; anything else is shown as the store wrote it. */
    fun unitPrice(text: String): String {
        val m = Regex("^1 (\\p{L}+\\.?) ([–-]|≤) ([\\d,.]+) ?€$").find(text.trim()) ?: return text
        val (unit, sign, amount) = m.destructured
        return (if (sign == "≤") "iki " else "") + "$amount\u00A0€/$unit"
    }

    /** Picks the form that goes with [n]: 1 akcija, 2 akcijos, 10 akcijų. */
    fun plural(n: Int, one: String, few: String, many: String): String {
        val form = when {
            n % 10 == 1 && n % 100 != 11 -> one
            n % 10 == 0 || n % 100 in 11..19 -> many
            else -> few
        }
        return "$n $form"
    }

    fun deals(n: Int): String = plural(n, "akcija", "akcijos", "akcijų")
}
