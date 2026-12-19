package com.lifeos.app.testing

import com.lifeos.app.core.util.ApplicationScope
import com.lifeos.app.features.notifications.domain.repository.PushDeviceRepository
import com.lifeos.app.features.notifications.domain.repository.SystemNotificationSettings
import com.lifeos.app.features.notifications.domain.usecase.RegisterPushDeviceUseCase
import com.lifeos.app.features.notifications.domain.usecase.UnregisterPushDeviceUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/** Records the calls in order, e.g. `["register", "mark", "flush"]`. */
class FakePushDeviceRepository : PushDeviceRepository {
    val calls = mutableListOf<String>()
    var markFailure: Exception? = null

    override suspend fun register() {
        calls += "register"
    }

    override suspend fun markForUnregister() {
        calls += "mark"
        markFailure?.let { throw it }
    }

    override suspend fun flushPendingUnregister() {
        calls += "flush"
    }
}

class FakeSystemNotificationSettings(
    override var isPushSupported: Boolean = true,
    var enabled: Boolean = true,
    var needsPermission: Boolean = false,
) : SystemNotificationSettings {
    var openSettingsCalls = 0

    override fun areNotificationsEnabled(): Boolean = enabled

    override fun needsRuntimePermission(): Boolean = needsPermission

    override fun openSettings() {
        openSettingsCalls++
    }
}

/** Runs launched work at once, so tests can assert right after the call. */
@OptIn(ExperimentalCoroutinesApi::class)
fun eagerApplicationScope(): ApplicationScope = ApplicationScope(CoroutineScope(UnconfinedTestDispatcher()))

fun registerPushDevice(repository: PushDeviceRepository = FakePushDeviceRepository()) =
    RegisterPushDeviceUseCase(repository, eagerApplicationScope())

fun unregisterPushDevice(repository: PushDeviceRepository = FakePushDeviceRepository()) =
    UnregisterPushDeviceUseCase(repository, eagerApplicationScope())
