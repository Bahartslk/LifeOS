package com.lifeos.app.core.date

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The free-text due dates Create Task accepts, measured against a fixed Saturday 19 December 2026. */
class AppDateParserTest {

    private val today = LocalDate(2026, 12, 19)
    private val tomorrow = LocalDate(2026, 12, 20)

    private fun parse(text: String) = AppDateParser.parse(text, today)

    @Test
    fun theFormsThatAlreadyWorked_stillParse() {
        assertEquals(today to LocalTime(14, 0), parse("14:00"))
        assertEquals(today to null, parse("Bugün"))
        assertEquals(tomorrow to null, parse("Yarın"))
        assertEquals(tomorrow to LocalTime(14, 0), parse("Yarın, 14:00"))
        assertEquals(tomorrow to LocalTime(9, 5), parse("yarın,9:05"))
        assertEquals(LocalDate(2026, 12, 26) to null, parse("Gelecek hafta"))
        assertEquals(LocalDate(2026, 12, 21) to null, parse("Pazartesi"))
        assertEquals(LocalDate(2027, 11, 12) to null, parse("12 Kasım"))
        assertEquals(LocalDate(2025, 11, 12) to null, parse("12 Kasım 2025"))
        assertEquals(LocalDate(2027, 11, 12) to LocalTime(14, 0), parse("12 Kasım, 14:00"))
        // A keyboard's non-breaking space counts as a space.
        assertEquals(LocalDate(2026, 12, 25) to null, parse("25 Aralık"))
    }

    @Test
    fun aTimeWithADot_parses() {
        assertEquals(today to LocalTime(14, 0), parse("14.00"))
        assertEquals(tomorrow to LocalTime(9, 30), parse("Yarın, 9.30"))
        // Read as a time, not as 19 December: a typed date needs the month's name.
        assertEquals(today to LocalTime(19, 12), parse("19.12"))
    }

    @Test
    fun aTimeAfterTheDateWithoutAComma_parses() {
        assertEquals(today to LocalTime(14, 0), parse("bugün 14:00"))
        assertEquals(LocalDate(2026, 12, 19) to LocalTime(14, 0), parse("19 aralık 14.00"))
        assertEquals(LocalDate(2026, 12, 26) to LocalTime(10, 0), parse("gelecek hafta 10:00"))
        assertEquals(LocalDate(2027, 1, 5) to LocalTime(8, 15), parse("5 Ocak 2027 08:15"))
        assertEquals(LocalDate(2026, 12, 22) to LocalTime(18, 0), parse("Salı 18:00"))
    }

    @Test
    fun wordsTypedWithoutTurkishLettersOrInCapitals_parse() {
        assertEquals(tomorrow to null, parse("yarin"))
        assertEquals(today to null, parse("bugun"))
        assertEquals(tomorrow to null, parse("YARIN"))
        assertEquals(tomorrow to null, parse("YARİN"))
        assertEquals(today to LocalTime(9, 0), parse("BUGÜN 09:00"))
        assertEquals(LocalDate(2026, 12, 24) to null, parse("24 aralik"))
        assertEquals(LocalDate(2026, 12, 24) to null, parse("24 ARALIK"))
        assertEquals(LocalDate(2027, 2, 3) to null, parse("3 subat"))
        assertEquals(LocalDate(2027, 8, 30) to null, parse("30 agustos"))
        assertEquals(LocalDate(2026, 12, 23) to null, parse("carsamba"))
        assertEquals(LocalDate(2026, 12, 26) to null, parse("GELECEK HAFTA"))
    }

    @Test
    fun invalidTextIsRejected() {
        listOf(
            "", "  ", "akşam", "25:00", "14:60", "14.0", "1400",
            "bugün 25:00", "yarın, akşam", ", 14:00", "yarın 14:00 15:00",
            "32 Aralık", "30 Şubat 2027", "12 Kasımm", "19 Aralık 14", "19 Aralık 202",
            "yarınlar", "15.09.2026",
        ).forEach { text -> assertNull(parse(text), "\"$text\" should be rejected") }
    }

    @Test
    fun numericDates_parseOnlyWhenTheyAreRealDays() {
        assertEquals(LocalDate(2026, 9, 15), AppDateParser.parseNumericDate("15.09.2026"))
        assertEquals(LocalDate(2026, 9, 5), AppDateParser.parseNumericDate(" 5.9.2026 "))
        assertNull(AppDateParser.parseNumericDate("31.09.2026"))
        assertNull(AppDateParser.parseNumericDate("15.09.26"))
        assertNull(AppDateParser.parseNumericDate("15/09/2026"))
        assertNull(AppDateParser.parseNumericDate("14.00"))
    }

    @Test
    fun theNumericLabel_parsesBackToTheSameDay() {
        val date = LocalDate(2027, 1, 5)
        assertEquals("05.01.2027", AppDateFormatter.toNumericLabel(date))
        assertEquals(date, AppDateParser.parseNumericDate(AppDateFormatter.toNumericLabel(date)))
    }
}
