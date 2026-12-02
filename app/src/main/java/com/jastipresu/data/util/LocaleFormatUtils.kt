package com.jastipresu.data.util

import com.jastipresu.data.preferences.AppLocaleManager
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

/**
 * Locale-aware formatting helpers for numbers, dates, and IDR currency.
 * Transaction currency always remains IDR ("Rp") across all supported locales.
 */
object LocaleFormatUtils {

    fun formatInteger(
        value: Int,
        locale: Locale = AppLocaleManager.currentFormattingLocale(),
    ): String {
        return NumberFormat.getIntegerInstance(locale).format(value)
    }

    fun formatDecimal(
        value: Float,
        fractionDigits: Int = 1,
        locale: Locale = AppLocaleManager.currentFormattingLocale(),
    ): String {
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = fractionDigits
            maximumFractionDigits = fractionDigits
        }
        return formatter.format(value.toDouble())
    }

    fun formatIdr(
        amount: Long,
        locale: Locale = AppLocaleManager.currentFormattingLocale(),
    ): String {
        val safeAmount = amount.coerceAtLeast(0L)
        val formatter = NumberFormat.getNumberInstance(locale)
        return "Rp ${formatter.format(safeAmount)}"
    }

    fun formatDateTime(
        date: Date,
        locale: Locale = AppLocaleManager.currentFormattingLocale(),
    ): String {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(date)
    }
}
