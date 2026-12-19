package com.lifeos.app.features.notifications

import com.lifeos.app.features.notifications.domain.model.PushPlatform
import com.lifeos.app.features.notifications.domain.repository.PushTokenSource
import com.lifeos.app.features.notifications.domain.repository.SystemNotificationSettings

/** No push on iOS yet: it would need APNs and an iOS app in Firebase. Registration simply never happens. */
class IosPushTokenSource : PushTokenSource {
    override val platform: PushPlatform = PushPlatform.IOS
    override val isAvailable: Boolean = false
    override suspend fun currentToken(): String? = null
}

/** Profile shows "not available on this device" instead of settings it can't honour. */
class IosSystemNotificationSettings : SystemNotificationSettings {
    override val isPushSupported: Boolean = false
    override fun areNotificationsEnabled(): Boolean = false
    override fun needsRuntimePermission(): Boolean = false
    override fun openSettings() = Unit
}
