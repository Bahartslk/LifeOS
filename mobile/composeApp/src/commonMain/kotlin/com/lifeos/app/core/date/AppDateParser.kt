package com.lifeos.app.core.date

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus

/**
 * Parses the free-text Turkish due-date vocabulary of Create Task's
 * `DueDateField`:
 * - a bare time: "14:00" or "14.00";
 * - "Bugün"/"Yarın"/"Gelecek hafta", a weekday name ("Pazartesi"), or a day
 *   and Turkish month with an optional four-digit year ("12 Kasım",
 *   "12 Kasım 2025");
 * - any of those followed by a time, with or without a comma:
 *   "Yarın, 14:00", "bugün 14:00", "19 aralık 14.00".
 *
 * Words match without Turkish letters and in any case ("yarin", "YARIN",
 * "bugun", "aralik"; see [AppDateFormatter.foldTurkish]). Returns `null` for
 * anything else ("25:00", "32 Aralık", "19 Aralık 14", "yarın, akşam"), so
 * the caller can show a field-level error instead of ever constructing a
 * [com.lifeos.app.features.planner.domain.model.Task] from text nobody can
 * be sure means what it looks like it means.
 *
 * Returns a plain `Pair<LocalDate, LocalTime?>` rather than
 * [com.lifeos.app.features.planner.domain.model.TaskDueDate] — this parser
 * has no [com.lifeos.app.features.planner.domain.model.Task] knowledge, so
 * Home or Travel can reuse it unchanged for their own due-date-shaped free
 * text; Planner wraps the result into its own domain type at the call site.
 */
object AppDateParser {

    fun parse(input: String, today: LocalDate = AppToday.date): Pair<LocalDate, LocalTime?>? {
        // Mobile keyboards routinely substitute a non-breaking space (U+00A0) for a
        // regular space after autocomplete/word-suggestion taps — normalizing every
        // whitespace run to a single ASCII space up front keeps every token-splitting
        // check below (day/month, "gelecek hafta") from silently failing on that input.
        val trimmed = input.replace(WHITESPACE_REGEX, " ").trim()
        if (trimmed.isEmpty()) return null

        val (dateText, time) = splitTime(trimmed) ?: return null
        if (dateText.isEmpty()) return time?.let { today to it }
        val date = parseDate(dateText, today) ?: return null
        return date to time
    }

    /**
     * "15.09.2026" -> 15 September 2026: the numeric day.month.year shape of
     * Travel's date fields. `null` unless it is exactly that and a real date.
     */
    fun parseNumericDate(input: String): LocalDate? {
        val match = NUMERIC_DATE_REGEX.matchEntire(input.trim()) ?: return null
        val (day, month, year) = match.destructured
        return try {
            LocalDate(year.toInt(), month.toInt(), day.toInt())
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Splits off the time: after a comma ("Yarın, 14:00"), or as the last
     * word ("bugün 14:00"), or the whole text ("14.00", date part empty).
     * `null` when a comma is followed by anything but a time, or nothing
     * comes before it — the whole input is malformed then.
     */
    private fun splitTime(text: String): Pair<String, LocalTime?>? {
        val commaIndex = text.indexOf(',')
        if (commaIndex >= 0) {
            val dateText = text.substring(0, commaIndex).trim()
            val time = parseTime(text.substring(commaIndex + 1)) ?: return null
            return if (dateText.isEmpty()) null else dateText to time
        }
        parseTime(text)?.let { return "" to it }
        val lastSpace = text.lastIndexOf(' ')
        if (lastSpace > 0) {
            parseTime(text.substring(lastSpace + 1))?.let { time ->
                return text.substring(0, lastSpace).trim() to time
            }
        }
        return text to null
    }

    private fun parseDate(text: String, today: LocalDate): LocalDate? {
        when (AppDateFormatter.foldTurkish(text)) {
            TODAY_KEYWORD -> return today
            TOMORROW_KEYWORD -> return today.plus(1, DateTimeUnit.DAY)
            NEXT_WEEK_KEYWORD -> return today.plus(7, DateTimeUnit.DAY)
        }
        AppDateFormatter.weekdayFromTurkishName(text)?.let { weekday ->
            return nextOccurrenceOf(weekday, after = today)
        }
        return parseDayMonth(text, today)
    }

    private fun parseTime(text: String): LocalTime? {
        val match = TIME_REGEX.matchEntire(text.trim()) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        return try {
            LocalTime(hour, minute)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun parseDayMonth(text: String, today: LocalDate): LocalDate? {
        val parts = text.split(WHITESPACE_REGEX).filter { it.isNotBlank() }
        if (parts.size !in 2..3) return null

        val day = parts[0].toIntOrNull() ?: return null
        val month = AppDateFormatter.monthNumberFromTurkishName(parts[1]) ?: return null
        // A year is four digits: "19 Aralık 14" is a forgotten ":00", not the year 14.
        val explicitYear = if (parts.size == 3) {
            parts[2].takeIf { YEAR_REGEX.matches(it) }?.toInt() ?: return null
        } else {
            null
        }

        return try {
            if (explicitYear != null) {
                LocalDate(explicitYear, month, day)
            } else {
                val candidate = LocalDate(today.year, month, day)
                if (candidate < today) LocalDate(today.year + 1, month, day) else candidate
            }
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun nextOccurrenceOf(weekday: DayOfWeek, after: LocalDate): LocalDate {
        var candidate = after.plus(1, DateTimeUnit.DAY)
        while (candidate.dayOfWeek != weekday) {
            candidate = candidate.plus(1, DateTimeUnit.DAY)
        }
        return candidate
    }

    /** "14:00" or "14.00": hour and two-digit minute, separated by a colon or a dot. */
    private val TIME_REGEX = Regex("""(\d{1,2})[:.](\d{2})""")
    private val NUMERIC_DATE_REGEX = Regex("""(\d{1,2})\.(\d{1,2})\.(\d{4})""")
    private val YEAR_REGEX = Regex("""\d{4}""")
    private val WHITESPACE_REGEX = Regex("[\\s\u00A0]+")

    // Folded forms (see AppDateFormatter.foldTurkish): "Bugün", "BUGUN", "bugun" all match.
    private const val TODAY_KEYWORD = "bugun"
    private const val TOMORROW_KEYWORD = "yarin"
    private const val NEXT_WEEK_KEYWORD = "gelecek hafta"
}
