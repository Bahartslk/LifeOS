package com.lifeos.app.core.date

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class RelativeDateFormatterTest {

    private val today = LocalDate(2026, 12, 20)
    private val time = LocalTime(15, 50)

    @Test
    fun today_isOnlyTheTimeInLists_butNamesTheDayWhenAsked() {
        assertEquals("15:50", RelativeDateFormatter.format(today, time, today))
        assertEquals("Bugün, 15:50", RelativeDateFormatter.format(today, time, today, alwaysShowDay = true))
    }

    @Test
    fun otherDays_alwaysNameTheDay() {
        for (alwaysShowDay in listOf(true, false)) {
            assertEquals("Bugün", RelativeDateFormatter.format(today, null, today, alwaysShowDay))
            assertEquals("Yarın, 15:50", RelativeDateFormatter.format(LocalDate(2026, 12, 21), time, today, alwaysShowDay))
            assertEquals("Cuma, 15:50", RelativeDateFormatter.format(LocalDate(2026, 12, 25), time, today, alwaysShowDay))
        }
    }
}
