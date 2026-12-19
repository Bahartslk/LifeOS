package com.lifeos.app.features.profile.presentation

import com.lifeos.app.core.storage.ThemeMode
import com.lifeos.app.features.auth.data.SessionExpiryRepositoryImpl
import com.lifeos.app.features.auth.domain.model.AuthSession
import com.lifeos.app.features.auth.domain.model.AuthUser
import com.lifeos.app.features.auth.domain.model.SessionTokens
import com.lifeos.app.features.auth.domain.repository.AuthRepository
import com.lifeos.app.features.auth.domain.usecase.GetSessionUseCase
import com.lifeos.app.features.auth.domain.usecase.LogoutUseCase
import com.lifeos.app.features.profile.domain.model.NotificationPreferenceType
import com.lifeos.app.features.profile.domain.model.UserProfile
import com.lifeos.app.features.profile.domain.repository.ProfileRepository
import com.lifeos.app.features.profile.domain.usecase.DeleteAccountUseCase
import com.lifeos.app.features.profile.domain.usecase.GetUserProfileUseCase
import com.lifeos.app.features.profile.domain.usecase.ObserveThemeModeUseCase
import com.lifeos.app.features.profile.domain.usecase.SetThemeModeUseCase
import com.lifeos.app.features.profile.domain.usecase.SyncDeviceTimezoneUseCase
import com.lifeos.app.features.profile.domain.usecase.UpdateDisplayNameUseCase
import com.lifeos.app.features.profile.domain.usecase.UpdateNotificationPreferenceUseCase
import com.lifeos.app.testing.FakePushDeviceRepository
import com.lifeos.app.testing.FakeSystemNotificationSettings
import com.lifeos.app.testing.unregisterPushDevice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal fun createProfileViewModel(
    authRepository: FakeAuthRepository = FakeAuthRepository(),
    profileRepository: FakeProfileRepository = FakeProfileRepository(),
    sessionExpiry: SessionExpiryRepositoryImpl = SessionExpiryRepositoryImpl(),
    deviceTimezone: String = "Europe/Istanbul",
    pushDevices: FakePushDeviceRepository = FakePushDeviceRepository(),
    systemNotificationSettings: FakeSystemNotificationSettings = FakeSystemNotificationSettings(),
) = ProfileViewModel(
    getSession = GetSessionUseCase(authRepository),
    getUserProfile = GetUserProfileUseCase(profileRepository),
    syncDeviceTimezone = SyncDeviceTimezoneUseCase(profileRepository, deviceTimezone = { deviceTimezone }),
    observeThemeMode = ObserveThemeModeUseCase(profileRepository),
    setThemeMode = SetThemeModeUseCase(profileRepository),
    updateDisplayName = UpdateDisplayNameUseCase(profileRepository, authRepository),
    deleteAccount = DeleteAccountUseCase(profileRepository, authRepository, sessionExpiry),
    logout = LogoutUseCase(authRepository, unregisterPushDevice(pushDevices)),
    updateNotificationPreference = UpdateNotificationPreferenceUseCase(profileRepository),
    systemNotificationSettings = systemNotificationSettings,
)

internal class FakeAuthRepository : AuthRepository {
    var sessionName = "Session Name"
    var clearSessionCalls = 0
    var clearLocalSessionCalls = 0
    var onClearSession: suspend () -> Unit = {}

    override suspend fun login(email: String, password: String): Result<AuthSession> = error("unused")
    override suspend fun register(fullName: String, email: String, password: String): Result<AuthSession> =
        error("unused")
    override suspend fun requestPasswordReset(email: String): Result<Unit> = error("unused")
    override suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit> =
        error("unused")
    override suspend fun getSession(): AuthSession =
        AuthSession(accessToken = "a", refreshToken = "r", user = AuthUser(email = "u@example.com", fullName = sessionName))

    override suspend fun clearSession() {
        clearSessionCalls++
        onClearSession()
    }

    override suspend fun clearLocalSession() {
        clearLocalSessionCalls++
    }

    override suspend fun updateSessionDisplayName(fullName: String) {
        sessionName = fullName
    }

    var sessionTokens = SessionTokens(accessToken = "a", refreshToken = "r")

    override suspend fun replaceSessionTokens(tokens: SessionTokens) {
        sessionTokens = tokens
    }
}

internal class FakeProfileRepository : ProfileRepository {
    var profile = UserProfile(email = "u@example.com", displayName = "Backend Name", timezone = "Europe/Istanbul")
    var getProfileFailure: Exception? = null
    var updateNameFailure: Exception? = null
    var deleteFailure: Exception? = null
    var onDelete: suspend () -> Unit = {}
    val deletePasswords = mutableListOf<String>()
    val updatedTimezones = mutableListOf<String>()
    private val mode = MutableStateFlow(ThemeMode.SYSTEM)

    override fun observeThemeMode(): Flow<ThemeMode> = mode

    override suspend fun setThemeMode(mode: ThemeMode) {
        this.mode.value = mode
    }

    var getProfileCalls = 0

    override suspend fun getProfile(): UserProfile {
        getProfileCalls++
        getProfileFailure?.let { throw it }
        return profile
    }

    override suspend fun updateDisplayName(displayName: String): UserProfile {
        updateNameFailure?.let { throw it }
        profile = profile.copy(displayName = displayName)
        return profile
    }

    var updateTimezoneFailure: Exception? = null

    override suspend fun updateTimezone(timezone: String) {
        updatedTimezones += timezone
        updateTimezoneFailure?.let { throw it }
    }

    var notificationPreferenceFailure: Exception? = null
    val notificationPreferenceUpdates = mutableListOf<Pair<NotificationPreferenceType, Boolean>>()

    override suspend fun updateNotificationPreference(type: NotificationPreferenceType, enabled: Boolean) {
        notificationPreferenceUpdates += type to enabled
        notificationPreferenceFailure?.let { throw it }
    }

    var changePasswordFailure: Exception? = null
    var onChangePassword: suspend () -> Unit = {}
    val passwordChanges = mutableListOf<Pair<String, String>>()

    override suspend fun changePassword(currentPassword: String, newPassword: String): SessionTokens {
        passwordChanges += currentPassword to newPassword
        onChangePassword()
        changePasswordFailure?.let { throw it }
        return SessionTokens(accessToken = "new-access", refreshToken = "new-refresh")
    }

    override suspend fun deleteAccount(password: String) {
        deletePasswords += password
        onDelete()
        deleteFailure?.let { throw it }
    }
}
