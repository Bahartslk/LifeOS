package com.lifeos.app.core.date

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/**
 * Converts between a calendar day and the milliseconds Material 3's date
 * picker works in. The picker treats a day as **UTC midnight**, whatever
 * the device's time zone is, so both directions use UTC and never the
 * device zone. Using the device zone instead shifts the day: in
 * Europe/Istanbul (UTC+3) local midnight of 19 December is 18 December
 * 21:00 UTC, so the picker would show and return the 18th.
 */
object PickerDates {

    fun toPickerMillis(date: LocalDate): Long = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

    fun fromPickerMillis(millis: Long): LocalDate =
        Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC).date
}
