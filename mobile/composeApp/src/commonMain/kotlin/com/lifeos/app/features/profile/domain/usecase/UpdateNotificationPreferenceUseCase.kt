package com.lifeos.app.features.profile.domain.usecase

import com.lifeos.app.features.profile.domain.model.NotificationPreferenceType
import com.lifeos.app.features.profile.domain.repository.ProfileRepository
import kotlinx.coroutines.CancellationException

/** Saves one push preference on the backend, which reads it before every push. */
class UpdateNotificationPreferenceUseCase(private val profileRepository: ProfileRepository) {
    suspend operator fun invoke(type: NotificationPreferenceType, enabled: Boolean): Result<Unit> = try {
        profileRepository.updateNotificationPreference(type, enabled)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
