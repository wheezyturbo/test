package com.wheezyturbo.kit

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

/** Amounts are whole hundredths, so sums never pick up rounding errors. */
object Money {
    val defaultSymbol: String
        get() = runCatching { Currency.getInstance(Locale.getDefault()).getSymbol(Locale.getDefault()) }.getOrDefault("$")

    fun parse(text: String): Long? = runCatching {
        BigDecimal(text.trim().trimEnd('.')).movePointRight(2).longValueExact()
    }.getOrNull()

    /** Plain text for editing, such as 1250 or 12.50. */
    fun edit(minor: Long): String =
        if (minor % 100 == 0L) "${minor / 100}" else BigDecimal(minor).movePointLeft(2).toPlainString()

    fun format(minor: Long, symbol: String, locale: Locale = Locale.getDefault()): String {
        val format = NumberFormat.getNumberInstance(locale)
        val digits = if (minor % 100 == 0L) 0 else 2
        format.minimumFractionDigits = digits
        format.maximumFractionDigits = digits
        val number = format.format(BigDecimal(abs(minor)).movePointLeft(2))
        return (if (minor < 0) "\u2212" else "") + symbol + number
    }
}
