package com.lifeos.app.features.planner.domain.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

/**
 * A [Task]'s due date, now a real domain value instead of a pre-formatted
 * Turkish display string (this sprint's refactor — see [Task]'s KDoc for
 * why). [time] is nullable rather than this being two separate required
 * fields: some tasks are genuinely all-day ("12 Kasım" — Kapadokya
 * Seyahati has no meaningful time-of-day), others are timed ("15:30" —
 * Proje Çalışması). [com.lifeos.app.core.date.RelativeDateFormatter]
 * turns this back into the Turkish text every screen shows; nothing in
 * `domain` ever formats it.
 */
data class TaskDueDate(
    val date: LocalDate,
    val time: LocalTime? = null,
)

/** True when this moment has passed at [now]; without a time, when its whole day has. */
fun TaskDueDate.isPast(now: Instant, timeZone: TimeZone): Boolean {
    val time = time ?: return date < now.toLocalDateTime(timeZone).date
    return LocalDateTime(date, time).toInstant(timeZone) < now
}

/** True when a reminder [leadMinutes] before this time is already past at [now]. There is none without a time or a lead. */
fun TaskDueDate.isReminderPast(leadMinutes: Int?, now: Instant, timeZone: TimeZone): Boolean {
    val time = time ?: return false
    if (leadMinutes == null) return false
    return LocalDateTime(date, time).toInstant(timeZone) - leadMinutes.minutes < now
}
