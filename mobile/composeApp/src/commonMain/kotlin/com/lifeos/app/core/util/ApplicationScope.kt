package com.lifeos.app.core.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * A scope that lives as long as the app process, for work that must outlive
 * the screen that started it (e.g. unregistering this device for push at
 * sign-out, after the Profile screen is gone). A Koin `single`; tests pass
 * their own scope instead.
 */
class ApplicationScope(
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : CoroutineScope by scope
