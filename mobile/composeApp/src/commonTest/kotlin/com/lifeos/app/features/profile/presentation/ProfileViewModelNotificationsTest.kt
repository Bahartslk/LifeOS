package com.lifeos.app.features.profile.presentation

import com.lifeos.app.features.profile.domain.model.NotificationPreferenceType
import com.lifeos.app.features.profile.domain.model.NotificationPreferences
import com.lifeos.app.features.profile.domain.model.ProfileUnavailableException
import com.lifeos.app.testing.FakeSystemNotificationSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelNotificationsTest {

    private val profileRepository = FakeProfileRepository()
    private val settings = FakeSystemNotificationSettings()

    private fun createViewModel() =
        createProfileViewModel(profileRepository = profileRepository, systemNotificationSettings = settings)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun theSwitches_showTheBackendPreferences_onceTheProfileLoads() {
        profileRepository.profile = profileRepository.profile.copy(
            notificationPreferences = NotificationPreferences(taskReminders = false, dailySummary = true),
        )

        val notifications = createViewModel().uiState.value.notifications

        assertTrue(notifications.arePreferencesLoaded)
        assertFalse(notifications.taskReminders)
        assertTrue(notifications.dailySummary)
    }

    @Test
    fun theSwitches_stayDisabled_whenTheProfileFailsToLoad() {
        profileRepository.getProfileFailure = IllegalStateException("offline")
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileEvent.DailySummaryToggled(false))

        assertFalse(viewModel.uiState.value.notifications.arePreferencesLoaded)
        assertTrue(profileRepository.notificationPreferenceUpdates.isEmpty())
    }

    @Test
    fun aProfileThatFailsToLoad_saysWhy_inTheNotificationSection() {
        profileRepository.getProfileFailure = IllegalStateException("offline")
        assertEquals(
            ProfileStrings.NOTIFICATION_PREFERENCES_CONNECTION_ERROR,
            createViewModel().uiState.value.notifications.loadErrorMessage,
        )

        profileRepository.getProfileFailure = ProfileUnavailableException()
        val notifications = createViewModel().uiState.value.notifications
        assertEquals(ProfileStrings.NOTIFICATION_PREFERENCES_SERVER_ERROR, notifications.loadErrorMessage)
        assertFalse(notifications.isLoadingPreferences)
        // The rest of the screen still works with the session's values.
        assertEquals(null, createViewModel().uiState.value.errorMessage)
    }

    @Test
    fun tryAgain_loadsThePreferences_andUnlocksTheSwitches() {
        profileRepository.getProfileFailure = IllegalStateException("offline")
        val viewModel = createViewModel()

        profileRepository.getProfileFailure = null
        viewModel.onEvent(ProfileEvent.NotificationPreferencesRetryClicked)

        val notifications = viewModel.uiState.value.notifications
        assertTrue(notifications.arePreferencesLoaded)
        assertEquals(null, notifications.loadErrorMessage)
        viewModel.onEvent(ProfileEvent.DailySummaryToggled(false))
        assertEquals(
            listOf(NotificationPreferenceType.DAILY_SUMMARY to false),
            profileRepository.notificationPreferenceUpdates,
        )
    }

    @Test
    fun returningToTheScreen_reloadsOnlyWhileThePreferencesAreMissing() {
        profileRepository.getProfileFailure = IllegalStateException("offline")
        val viewModel = createViewModel()
        assertEquals(1, profileRepository.getProfileCalls)

        profileRepository.getProfileFailure = null
        viewModel.onEvent(ProfileEvent.ScreenResumed)
        assertEquals(2, profileRepository.getProfileCalls)
        assertTrue(viewModel.uiState.value.notifications.arePreferencesLoaded)

        viewModel.onEvent(ProfileEvent.ScreenResumed)
        assertEquals(2, profileRepository.getProfileCalls)
    }

    @Test
    fun toggling_savesThatOnePreference() {
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileEvent.DailySummaryToggled(false))
        viewModel.onEvent(ProfileEvent.TaskRemindersToggled(false))

        assertEquals(
            listOf(NotificationPreferenceType.DAILY_SUMMARY to false, NotificationPreferenceType.TASK_REMINDERS to false),
            profileRepository.notificationPreferenceUpdates,
        )
        assertFalse(viewModel.uiState.value.notifications.dailySummary)
        assertFalse(viewModel.uiState.value.notifications.taskReminders)
    }

    @Test
    fun aFailedSave_flipsTheSwitchBack_andSaysSo() = runTest {
        val viewModel = createViewModel()
        profileRepository.notificationPreferenceFailure = IllegalStateException("offline")

        viewModel.onEvent(ProfileEvent.TaskRemindersToggled(false))

        assertTrue(viewModel.uiState.value.notifications.taskReminders)
        assertEquals(
            ProfileAction.ShowMessage(ProfileStrings.NOTIFICATION_PREFERENCE_ERROR),
            viewModel.actions.first(),
        )
    }

    @Test
    fun systemNotificationsOff_isShown_andReReadOnResume() {
        settings.enabled = false
        val viewModel = createViewModel()
        assertFalse(viewModel.uiState.value.notifications.areSystemNotificationsEnabled)

        settings.enabled = true // the user turned them on in the system settings
        viewModel.onEvent(ProfileEvent.ScreenResumed)

        assertTrue(viewModel.uiState.value.notifications.areSystemNotificationsEnabled)
    }

    @Test
    fun openSettings_opensTheSystemNotificationSettings() {
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileEvent.OpenSystemNotificationSettingsClicked)

        assertEquals(1, settings.openSettingsCalls)
    }

    @Test
    fun withoutPushSupport_theSectionSaysSo() {
        settings.isPushSupported = false

        assertFalse(createViewModel().uiState.value.notifications.isPushSupported)
    }
}
