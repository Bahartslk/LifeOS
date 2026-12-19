package com.lifeos.app.core.util

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The waits before each retry of background work the user doesn't watch,
 * such as registering for push or syncing the time zone: growing, and
 * limited to about 9 minutes in all, long enough for a server waking from
 * sleep or a phone getting its connection back. After the last one, the
 * next return to the foreground tries again.
 */
val BACKGROUND_RETRY_DELAYS: List<Duration> = listOf(10.seconds, 30.seconds, 1.minutes, 2.minutes, 5.minutes)
