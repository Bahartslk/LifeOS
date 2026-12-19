package com.lifeos.app.features.notifications.presentation

import com.lifeos.app.features.notifications.data.repository.InMemoryPendingNotificationTargetRepository
import com.lifeos.app.features.notifications.domain.model.NotificationTarget
import com.lifeos.app.features.notifications.domain.usecase.OpenNotificationUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationNavigationViewModelTest {

    private val pending = InMemoryPendingNotificationTargetRepository()
    private val openNotification = OpenNotificationUseCase(pending)
    private val taskTap = mapOf("type" to "TASK_REMINDER", "taskId" to "task-1")

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun aTap_isOpenedOnce_evenWhenTheShellCollectsAgain() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = NotificationNavigationViewModel(pending)
        val opened = mutableListOf<NotificationTarget>()

        openNotification(taskTap)
        val first = viewModel.targets.onEach { opened += it }.launchIn(backgroundScope)
        first.cancel()
        // E.g. the shell recomposed after a rotation: nothing is replayed.
        viewModel.targets.onEach { opened += it }.launchIn(backgroundScope)

        assertEquals(listOf<NotificationTarget>(NotificationTarget.Task("task-1")), opened)
        assertNull(pending.target.value)
    }

    @Test
    fun aTapWhileSignedOut_isDropped_andNotOpenedForTheNextUser() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = NotificationNavigationViewModel(pending)
        viewModel.onSignedOutScreenVisible(true)

        openNotification(taskTap)
        assertNull(pending.target.value)

        viewModel.onSignedOutScreenVisible(false) // someone signs in
        val opened = mutableListOf<NotificationTarget>()
        viewModel.targets.onEach { opened += it }.launchIn(backgroundScope)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun signingOut_dropsATargetThatWasNotOpenedYet() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = NotificationNavigationViewModel(pending)
        openNotification(mapOf("type" to "DAILY_SUMMARY"))

        viewModel.onSignedOutScreenVisible(true)

        assertNull(pending.target.value)
    }

    @Test
    fun aSecondTapOfTheSameKind_opensAgain() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = NotificationNavigationViewModel(pending)
        val opened = mutableListOf<NotificationTarget>()
        viewModel.targets.onEach { opened += it }.launchIn(backgroundScope)

        openNotification(mapOf("type" to "DAILY_SUMMARY"))
        openNotification(mapOf("type" to "DAILY_SUMMARY"))

        assertEquals(listOf<NotificationTarget>(NotificationTarget.DailyBrief, NotificationTarget.DailyBrief), opened)
    }
}
