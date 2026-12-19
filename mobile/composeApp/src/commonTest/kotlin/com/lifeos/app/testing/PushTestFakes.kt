package com.lifeos.app.testing

import com.lifeos.app.core.util.ApplicationScope
import com.lifeos.app.features.notifications.domain.model.PushRegistrationResult
import com.lifeos.app.features.notifications.domain.repository.PushDeviceRepository
import com.lifeos.app.features.notifications.domain.repository.SystemNotificationSettings
import com.lifeos.app.features.notifications.domain.usecase.RegisterPushDeviceUseCase
import com.lifeos.app.features.notifications.domain.usecase.UnregisterPushDeviceUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * Records the calls in order, e.g. `["register", "mark", "flush"]`.
 * [register] answers from [registerResults] in turn, then [REGISTERED][PushRegistrationResult.REGISTERED].
 */
class FakePushDeviceRepository : PushDeviceRepository {
    val calls = mutableListOf<String>()
    var markFailure: Exception? = null
    val registerResults = ArrayDeque<PushRegistrationResult>()

    override suspend fun register(): PushRegistrationResult {
        calls += "register"
        return registerResults.removeFirstOrNull() ?: PushRegistrationResult.REGISTERED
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

/**
 * Runs launched work at once, so tests can assert right after the call.
 * Pass the test's `testScheduler` for work that waits (`delay`) in virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun eagerApplicationScope(scheduler: TestCoroutineScheduler? = null): ApplicationScope =
    ApplicationScope(CoroutineScope(UnconfinedTestDispatcher(scheduler)))

fun registerPushDevice(
    repository: PushDeviceRepository = FakePushDeviceRepository(),
    applicationScope: ApplicationScope = eagerApplicationScope(),
) = RegisterPushDeviceUseCase(repository, applicationScope)

fun unregisterPushDevice(
    repository: PushDeviceRepository = FakePushDeviceRepository(),
    registerPushDevice: RegisterPushDeviceUseCase = registerPushDevice(repository),
) = UnregisterPushDeviceUseCase(repository, registerPushDevice, eagerApplicationScope())
