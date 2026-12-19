package com.lifeos.app.features.notifications.data.local

import com.lifeos.app.core.storage.PreferencesStorage
import com.lifeos.app.features.notifications.domain.repository.NotificationPermissionPromptRepository
import kotlinx.coroutines.flow.first

class NotificationPermissionPromptRepositoryImpl(
    private val preferencesStorage: PreferencesStorage,
) : NotificationPermissionPromptRepository {

    override suspend fun isPromptShown(): Boolean = preferencesStorage.observeBoolean(KEY_PROMPT_SHOWN).first()

    override suspend fun markPromptShown() = preferencesStorage.putBoolean(KEY_PROMPT_SHOWN, true)

    private companion object {
        const val KEY_PROMPT_SHOWN = "push_permission_prompt_shown"
    }
}
