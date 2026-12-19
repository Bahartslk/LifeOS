package com.lifeos.app.features.notifications.data.local

import com.lifeos.app.core.storage.PreferencesStorage
import kotlinx.coroutines.flow.first

/**
 * What the device remembers about push between runs: the token last
 * registered for the signed-in user and a token still waiting to be
 * unregistered.
 */
class PushDeviceLocalDataSource(private val preferencesStorage: PreferencesStorage) {

    suspend fun registeredToken(): String? = preferencesStorage.observeString(KEY_REGISTERED_TOKEN).first()

    suspend fun setRegisteredToken(token: String?) = put(KEY_REGISTERED_TOKEN, token)

    suspend fun pendingUnregisterToken(): String? = preferencesStorage.observeString(KEY_PENDING_UNREGISTER).first()

    suspend fun setPendingUnregisterToken(token: String?) = put(KEY_PENDING_UNREGISTER, token)

    private suspend fun put(key: String, value: String?) {
        if (value == null) preferencesStorage.remove(key) else preferencesStorage.putString(key, value)
    }

    private companion object {
        const val KEY_REGISTERED_TOKEN = "push_registered_token"
        const val KEY_PENDING_UNREGISTER = "push_pending_unregister_token"
    }
}
