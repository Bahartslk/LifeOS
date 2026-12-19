package com.lifeos.app.features.profile.domain.usecase

import com.lifeos.app.features.profile.domain.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.TimeZone

/**
 * Keeps the backend's time zone in step with the device's. The backend uses
 * it to decide where "today" starts, e.g. for the daily chat limit.
 * Best effort: the backend accepts any IANA name (including "UTC" and
 * "GMT") and rejects the rest, such as a custom "GMT+03:00" id, and a
 * rejected or failed update changes nothing on the device.
 *
 * Runs from two places: Profile, with the timezone it just loaded, and the
 * signed-in shell at every entry (after sign-in, at app start), which reads
 * the stored one first (see the no-argument [invoke]). Push reminders fire
 * in the stored time zone, so this must not wait for the user to open
 * Profile.
 */
class SyncDeviceTimezoneUseCase(
    private val profileRepository: ProfileRepository,
    private val deviceTimezone: () -> String = { TimeZone.currentSystemDefault().id },
) {
    /** Reads the stored time zone (`GET /users/me`), then syncs; any failure is ignored. */
    suspend operator fun invoke() {
        val storedTimezone = try {
            profileRepository.getProfile().timezone
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return
        }
        invoke(storedTimezone)
    }

    suspend operator fun invoke(storedTimezone: String) {
        val timezone = deviceTimezone()
        if (timezone == storedTimezone) return
        try {
            profileRepository.updateTimezone(timezone)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}
