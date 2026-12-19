package com.lifeos.app.features.profile.domain.usecase

import com.lifeos.app.features.profile.domain.model.TimezoneRejectedException
import com.lifeos.app.features.profile.domain.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.TimeZone

/**
 * Keeps the backend's time zone in step with the device's. The backend uses
 * it to decide where "today" starts, e.g. for the daily chat limit.
 * The backend accepts any IANA name (including "UTC" and "GMT") and
 * rejects the rest, such as a custom "GMT+03:00" id; a rejected or failed
 * update changes nothing on the device.
 *
 * Runs from two places: Profile, with the timezone it just loaded, and the
 * signed-in shell at every entry (after sign-in, at app start), which reads
 * the stored one first (see the no-argument [invoke]) and retries a failed
 * sync. Push reminders fire in the stored time zone, so this must not wait
 * for the user to open Profile.
 *
 * Both return whether the sync is settled: `true` when the zones match, the
 * update went through, or the backend refused the name (sending it again
 * won't help); `false` when the backend couldn't be reached or failed, so
 * a later try may succeed.
 */
class SyncDeviceTimezoneUseCase(
    private val profileRepository: ProfileRepository,
    private val deviceTimezone: () -> String = { TimeZone.currentSystemDefault().id },
) {
    /** Reads the stored time zone (`GET /users/me`), then syncs. */
    suspend operator fun invoke(): Boolean {
        val storedTimezone = try {
            profileRepository.getProfile().timezone
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
        return invoke(storedTimezone)
    }

    suspend operator fun invoke(storedTimezone: String): Boolean {
        val timezone = deviceTimezone()
        if (timezone == storedTimezone) return true
        return try {
            profileRepository.updateTimezone(timezone)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: TimezoneRejectedException) {
            true
        } catch (_: Exception) {
            false
        }
    }
}
