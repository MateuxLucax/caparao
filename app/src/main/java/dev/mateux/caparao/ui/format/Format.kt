package dev.mateux.caparao.ui.format

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object Format {
    fun grams(value: Double, locale: Locale): String = String.format(locale, "%.1f", value)

    fun flow(gramsPerSecond: Double, locale: Locale): String = String.format(locale, "%.1f", gramsPerSecond)

    fun dateTime(epochMs: Long, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale).format(Instant.ofEpochMilli(epochMs).atZone(zone))

    fun time(epochMs: Long, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(Instant.ofEpochMilli(epochMs).atZone(zone))

    fun ratio(value: Double, locale: Locale): String = String.format(locale, "%.1f", value)

    fun oneDecimal(value: Double, locale: Locale): String = String.format(locale, "%.1f", value)

    fun timer(seconds: Int): String {
        val clamped = seconds.coerceAtLeast(0)
        return String.format(Locale.ROOT, "%02d:%02d", clamped / 60, clamped % 60)
    }
}
