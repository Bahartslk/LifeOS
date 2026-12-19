package com.lifeos.app.features.profile.presentation.timezone

import com.lifeos.app.features.profile.domain.model.TimezoneRejectedException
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** The signed-in shell copies the device time zone to the backend without Profile being opened. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimezoneSyncViewModelTest {

    private val repository = FakeProfileRepository()
    private val main = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(main)
    }

    private fun advance(duration: Duration) {
        main.scheduler.advanceTimeBy(duration)
        main.scheduler.runCurrent()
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
    fun aRejectedUpdate_isNotRetried() {
        repository.updateTimezoneFailure = TimezoneRejectedException()

        val viewModel = enterShell(deviceTimezone = "GMT+03:00")
        advance(1.hours)
        viewModel.onAppForegrounded()

        assertEquals(listOf("GMT+03:00"), repository.updatedTimezones)
    }

    @Test
    fun aFailedSync_isRetriedAtGrowingIntervals_untilItWorks() {
        repository.getProfileFailure = IllegalStateException("offline")
        enterShell(deviceTimezone = "GMT")
        assertEquals(1, repository.getProfileCalls)

        advance(10.seconds)
        assertEquals(2, repository.getProfileCalls)

        repository.getProfileFailure = null
        advance(30.seconds)
        assertEquals(3, repository.getProfileCalls)
        assertEquals(listOf("GMT"), repository.updatedTimezones)

        advance(1.hours)
        assertEquals(3, repository.getProfileCalls)
    }

    @Test
    fun aFailedUpdate_isRetried() {
        repository.updateTimezoneFailure = IllegalStateException("offline")
        enterShell(deviceTimezone = "GMT")

        repository.updateTimezoneFailure = null
        advance(10.seconds)

        assertEquals(listOf("GMT", "GMT"), repository.updatedTimezones)
    }

    @Test
    fun retriesAreLimited_andTheForegroundTriesAgain_onlyAfterAFailure() {
        repository.getProfileFailure = IllegalStateException("offline")
        val viewModel = enterShell(deviceTimezone = "GMT")
        advance(1.hours)
        assertEquals(6, repository.getProfileCalls) // the attempt and its 5 retries

        repository.getProfileFailure = null
        viewModel.onAppForegrounded()
        assertEquals(7, repository.getProfileCalls)
        assertEquals(listOf("GMT"), repository.updatedTimezones)

        viewModel.onAppForegrounded() // settled: nothing more
        assertEquals(7, repository.getProfileCalls)
    }
}
