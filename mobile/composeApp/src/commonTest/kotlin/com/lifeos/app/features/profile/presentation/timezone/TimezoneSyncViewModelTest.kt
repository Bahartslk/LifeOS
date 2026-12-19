package com.lifeos.app.features.profile.presentation.timezone

import com.lifeos.app.features.profile.domain.usecase.SyncDeviceTimezoneUseCase
import com.lifeos.app.features.profile.presentation.FakeProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The signed-in shell copies the device time zone to the backend without Profile being opened. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimezoneSyncViewModelTest {

    private val repository = FakeProfileRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun enterShell(deviceTimezone: String) =
        TimezoneSyncViewModel(SyncDeviceTimezoneUseCase(repository, deviceTimezone = { deviceTimezone }))

    @Test
    fun aDifferentDeviceZone_isSentOnce() {
        enterShell(deviceTimezone = "GMT")

        assertEquals(listOf("GMT"), repository.updatedTimezones)
    }

    @Test
    fun theSameZone_sendsNothing() {
        enterShell(deviceTimezone = "Europe/Istanbul")

        assertTrue(repository.updatedTimezones.isEmpty())
    }

    @Test
    fun whenTheProfileCannotBeRead_nothingIsSent_andNothingFails() {
        repository.getProfileFailure = IllegalStateException("offline")

        enterShell(deviceTimezone = "GMT")

        assertTrue(repository.updatedTimezones.isEmpty())
    }

    @Test
    fun aRejectedUpdate_isIgnored() {
        repository.updateTimezoneFailure = IllegalStateException("400")

        enterShell(deviceTimezone = "GMT+03:00")

        assertEquals(listOf("GMT+03:00"), repository.updatedTimezones)
    }
}
