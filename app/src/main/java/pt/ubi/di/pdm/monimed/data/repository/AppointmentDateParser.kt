package pt.ubi.di.pdm.monimed.data.repository

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

internal val PT_LOCALE: Locale = Locale.forLanguageTag("pt-PT")
private val SHORT_DATE_OUTPUT_FORMATTER = DateTimeFormatter.ofPattern("dd MMM", PT_LOCALE)
private val SHORT_DATE_INPUT_FORMATTERS = listOf(
    DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
    DateTimeFormatter.ofPattern("d-M-uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
    DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT)
)

internal fun parseAppointmentDate(rawDate: String): LocalDate? {
    val trimmed = rawDate.trim()
    if (trimmed.isEmpty()) return null
    return SHORT_DATE_INPUT_FORMATTERS.firstNotNullOfOrNull { formatter ->
        runCatching { LocalDate.parse(trimmed, formatter) }.getOrNull()
    }
}

internal fun parseDateSortKey(date: String): String =
    parseAppointmentDate(date)?.toString() ?: date

private val APPOINTMENT_TIME = Regex("""([01]?[0-9]|2[0-3]):([0-5][0-9])""")

internal fun parseAppointmentTime(rawTime: String): LocalTime? {
    val match = APPOINTMENT_TIME.matchEntire(rawTime.trim()) ?: return null
    return LocalTime.of(match.groupValues[1].toInt(), match.groupValues[2].toInt())
}

internal fun parseAppointmentDateMillisOrToday(
    rawDate: String,
    today: LocalDate = LocalDate.now()
): Long = (parseAppointmentDate(rawDate) ?: today)
    .atStartOfDay(ZoneOffset.UTC)
    .toInstant()
    .toEpochMilli()

internal fun extractShortDate(date: String): String {
    val parsed = parseAppointmentDate(date) ?: return date.trim().take(6)
    val formatted = parsed.format(SHORT_DATE_OUTPUT_FORMATTER).replace(".", "")
    return formatted.split(" ").joinToString(" ") { token ->
        token.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(PT_LOCALE) else ch.toString()
        }
    }
}
