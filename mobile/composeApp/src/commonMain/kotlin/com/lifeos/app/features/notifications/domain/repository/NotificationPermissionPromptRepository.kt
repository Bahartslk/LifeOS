package com.lifeos.app.features.notifications.domain.repository

/** Whether the app already explained why it asks for the notification permission (shown once per install). */
interface NotificationPermissionPromptRepository {
    suspend fun isPromptShown(): Boolean

    suspend fun markPromptShown()
}
