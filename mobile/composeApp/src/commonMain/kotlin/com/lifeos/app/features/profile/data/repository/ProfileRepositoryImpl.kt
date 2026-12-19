package com.lifeos.app.features.profile.data.repository

import com.lifeos.app.core.network.ApiException
import com.lifeos.app.core.storage.ThemeMode
import com.lifeos.app.core.storage.ThemePreferenceStorage
import com.lifeos.app.features.auth.domain.model.SessionTokens
import com.lifeos.app.features.profile.data.dto.ChangePasswordRequestDto
import com.lifeos.app.features.profile.data.dto.DeleteAccountRequestDto
import com.lifeos.app.features.profile.data.dto.UpdateDisplayNameRequestDto
import com.lifeos.app.features.profile.data.dto.UpdateThemePreferenceRequestDto
import com.lifeos.app.features.profile.data.dto.UpdateTimezoneRequestDto
import com.lifeos.app.features.profile.data.dto.UserProfileDto
import com.lifeos.app.features.profile.data.remote.UsersRemoteDataSource
import com.lifeos.app.features.profile.domain.model.IncorrectPasswordException
import com.lifeos.app.features.profile.domain.model.ProfileUnavailableException
import com.lifeos.app.features.profile.domain.model.TimezoneRejectedException
import com.lifeos.app.features.profile.domain.model.NotificationPreferenceType
import com.lifeos.app.features.profile.domain.model.NotificationPreferences
import com.lifeos.app.features.profile.domain.model.TooManyAttemptsException
import com.lifeos.app.features.profile.domain.model.UserProfile
import com.lifeos.app.features.profile.domain.repository.ProfileRepository
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * [ProfileRepository] backed by the backend's `/users` routes via
 * [UsersRemoteDataSource]. The theme stays device-first through
 * [ThemePreferenceStorage], so it still applies offline; the backend copy
 * is only kept in step.
 */
class ProfileRepositoryImpl(
    private val themePreferenceStorage: ThemePreferenceStorage,
    private val remoteDataSource: UsersRemoteDataSource,
) : ProfileRepository {

    override fun observeThemeMode(): Flow<ThemeMode> = themePreferenceStorage.observeThemeMode()

    override suspend fun setThemeMode(mode: ThemeMode) {
        themePreferenceStorage.setThemeMode(mode)
        // Best effort: the device setting is what the app uses, so a failed
        // sync must not undo or block the change the user just made.
        try {
            remoteDataSource.updateThemePreference(UpdateThemePreferenceRequestDto(themePreference = mode.name))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    override suspend fun getProfile(): UserProfile = try {
        remoteDataSource.getMe().toDomain()
    } catch (e: ApiException) {
        throw ProfileUnavailableException(e)
    }

    override suspend fun updateDisplayName(displayName: String): UserProfile =
        remoteDataSource.updateDisplayName(UpdateDisplayNameRequestDto(displayName = displayName)).toDomain()

    override suspend fun updateTimezone(timezone: String) {
        try {
            remoteDataSource.updateTimezone(UpdateTimezoneRequestDto(timezone = timezone))
        } catch (e: ApiException) {
            if (e.statusCode == HttpStatusCode.BadRequest.value) throw TimezoneRejectedException()
            throw e
        }
    }

    override suspend fun updateNotificationPreference(type: NotificationPreferenceType, enabled: Boolean) {
        remoteDataSource.updateNotificationPreferences(
            buildJsonObject { putJsonObject("notificationPreferences") { put(type.key, enabled) } },
        )
    }

    override suspend fun deleteAccount(password: String) {
        withPasswordCheckErrors { remoteDataSource.deleteMe(DeleteAccountRequestDto(password = password)) }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): SessionTokens {
        val tokens = withPasswordCheckErrors {
            remoteDataSource.changePassword(
                ChangePasswordRequestDto(currentPassword = currentPassword, newPassword = newPassword),
            )
        }
        return SessionTokens(accessToken = tokens.accessToken, refreshToken = tokens.refreshToken)
    }

    /** Both password-confirmed routes answer a wrong password with 403 and rate limiting with 429. */
    private suspend fun <T> withPasswordCheckErrors(call: suspend () -> T): T = try {
        call()
    } catch (e: ApiException) {
        throw when (e.statusCode) {
            HttpStatusCode.Forbidden.value -> IncorrectPasswordException()
            HttpStatusCode.TooManyRequests.value -> TooManyAttemptsException()
            else -> e
        }
    }

    private fun UserProfileDto.toDomain() = UserProfile(
        email = email,
        displayName = displayName,
        timezone = timezone,
        notificationPreferences = NotificationPreferences(
            taskReminders = notificationPreferences.taskReminders != false,
            dailySummary = notificationPreferences.dailySummary != false,
        ),
    )
}
