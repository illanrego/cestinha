package br.com.cestinha.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun appLocale(): Locale = when (LocalConfiguration.current.locales[0]?.language) {
    "en" -> Locale.ENGLISH
    else -> Locale("pt", "BR")
}

fun fullDate(date: LocalDate, locale: Locale): String = date.format(
    DateTimeFormatter.ofPattern(if (locale.language == "pt") "EEEE, d 'de' MMMM" else "EEEE, MMMM d", locale)
)

fun shortDate(instant: Instant, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofPattern(if (locale.language == "pt") "d MMM" else "MMM d", locale).withZone(zone).format(instant)

fun scheduleDate(instant: Instant, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofPattern(if (locale.language == "pt") "dd MMM" else "MMM d", locale).withZone(zone).format(instant)

fun weekday(date: LocalDate, locale: Locale): String =
    date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".")

fun dayMonth(instant: Instant, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofPattern(if (locale.language == "pt") "EEE, d MMM" else "EEE, MMM d", locale).withZone(zone).format(instant)
