package com.lifeos.app.core.date

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The date picker's day <-> milliseconds conversion must not shift the day in Europe/Istanbul. */
class PickerDatesTest {

    private val istanbul = TimeZone.of("Europe/Istanbul")
    private val day = LocalDate(2026, 12, 19)

    @Test
    fun aDayIsUtcMidnight_andComesBackAsTheSameDay() {
        val millis = PickerDates.toPickerMillis(day)

        assertEquals(Instant.parse("2026-12-19T00:00:00Z").toEpochMilliseconds(), millis)
        assertEquals(day, PickerDates.fromPickerMillis(millis))
    }

    @Test
    fun istanbulMidnight_wouldBeTheDayBefore_whichIsWhyTheDeviceZoneIsNotUsed() {
        val istanbulMidnight = day.atStartOfDayIn(istanbul)

        assertEquals(LocalDate(2026, 12, 18), istanbulMidnight.toLocalDateTime(TimeZone.UTC).date)
        assertNotEquals(istanbulMidnight.toEpochMilliseconds(), PickerDates.toPickerMillis(day))
    }

    @Test
    fun everyDayOfAYear_roundTrips_includingMonthAndYearEdges() {
        var date = LocalDate(2026, 1, 1)
        while (date.year == 2026) {
            assertEquals(date, PickerDates.fromPickerMillis(PickerDates.toPickerMillis(date)))
            date = LocalDate.fromEpochDays(date.toEpochDays() + 1)
        }
        val leapDay = LocalDate(2028, 2, 29)
        assertEquals(leapDay, PickerDates.fromPickerMillis(PickerDates.toPickerMillis(leapDay)))
    }
}
