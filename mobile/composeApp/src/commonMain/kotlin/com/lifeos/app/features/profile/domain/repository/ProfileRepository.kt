package com.lifeos.app.features.profile.domain.repository

import com.lifeos.app.core.storage.ThemeMode
import com.lifeos.app.features.auth.domain.model.SessionTokens
import com.lifeos.app.features.profile.domain.model.NotificationPreferenceType
import com.lifeos.app.features.profile.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

/**
 * The signed-in user's profile and preferences, per
 * docs/12-project-architecture.md#repository-pattern. Backed by the
 * backend's `/users` routes; the theme is also kept on the device so it
 * applies before (and without) any network call.
 *
 * Reuses [ThemeMode] directly rather than a Profile-local duplicate: it's a
 * `core/storage` type, shared infrastructure rather than a feature type.
 */
interface ProfileRepository {
    fun observeThemeMode(): Flow<ThemeMode>

    /** Saves the theme on the device, then copies it to the backend (best effort). */
    suspend fun setThemeMode(mode: ThemeMode)

    /** Throws [com.lifeos.app.features.profile.domain.model.ProfileUnavailableException] when the backend answers with an error. */
    suspend fun getProfile(): UserProfile

    suspend fun updateDisplayName(displayName: String): UserProfile

    /** Throws [com.lifeos.app.features.profile.domain.model.TimezoneRejectedException] when the backend refuses the name. */
    suspend fun updateTimezone(timezone: String)

    /** Turns one push kind on or off for this account (all devices). */
    suspend fun updateNotificationPreference(type: NotificationPreferenceType, enabled: Boolean)

    /**
     * Permanently deletes the account and all of its data.
     * Throws [com.lifeos.app.features.profile.domain.model.IncorrectPasswordException] on a wrong password and
     * [com.lifeos.app.features.profile.domain.model.TooManyAttemptsException] when rate limited.
     */
    suspend fun deleteAccount(password: String)

    /**
     * Changes the password. The backend signs out every session and returns
     * a new token pair for this one. A wrong current password (403) and rate
     * limiting (429) throw the same exceptions as [deleteAccount].
     */
    suspend fun changePassword(currentPassword: String, newPassword: String): SessionTokens
}
