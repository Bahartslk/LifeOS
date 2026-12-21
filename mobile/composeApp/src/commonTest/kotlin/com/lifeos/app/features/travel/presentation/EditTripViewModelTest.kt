package com.lifeos.app.features.travel.presentation

import com.lifeos.app.features.travel.RecordingTravelRepository
import com.lifeos.app.features.travel.domain.model.TripProgramOutsideDatesException
import com.lifeos.app.features.travel.domain.model.UpdateTripRequest
import com.lifeos.app.features.travel.domain.usecase.GetTripDetailUseCase
import com.lifeos.app.features.travel.domain.usecase.UpdateTripUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The sample trip: "Kapadokya Seyahati", Kapadokya, Türkiye, 12-13 Kasım 2026, with an AI plan. */
@OptIn(ExperimentalCoroutinesApi::class)
class EditTripViewModelTest {

    private val repository = RecordingTravelRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theForm_isFilledFromTheTrip() {
        assertEquals(
            EditTripUiState(
                isLoading = false,
                name = "Kapadokya Seyahati",
                country = "Türkiye",
                city = "Kapadokya",
                startDate = "12.11.2026",
                endDate = "13.11.2026",
                hasProgram = true,
                hasAiPlan = true,
            ),
            viewModel().uiState.value,
        )
    }

    @Test
    fun onlyChangedFields_areSent_thenTheScreenCloses() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EditTripEvent.NameChanged("  Balon Turu "))
        viewModel.onEvent(EditTripEvent.CityChanged("Göreme"))
        viewModel.onEvent(EditTripEvent.EndDateChanged("15.11.2026"))
        viewModel.onEvent(EditTripEvent.SaveClicked)

        assertEquals(
            listOf(
                "trip-1" to UpdateTripRequest(
                    title = "Balon Turu",
                    destination = "Göreme",
                    endDate = LocalDate(2026, 11, 15),
                ),
            ),
            repository.updates,
        )
        assertEquals(EditTripAction.NavigateBack, viewModel.actions.first())
    }

    @Test
    fun withoutAChange_nothingIsSent() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(EditTripEvent.SaveClicked)

        assertTrue(repository.updates.isEmpty())
        assertEquals(EditTripAction.NavigateBack, viewModel.actions.first())
    }

    @Test
    fun aMistakeInTheForm_isExplained_andNothingIsSent() = runTest {
        val mistakes = mapOf(
            EditTripEvent.NameChanged(" ") to TravelStrings.EDIT_NAME_REQUIRED_MESSAGE,
            EditTripEvent.CityChanged("") to TravelStrings.CREATE_DESTINATION_REQUIRED_MESSAGE,
            EditTripEvent.CountryChanged("") to TravelStrings.CREATE_DESTINATION_REQUIRED_MESSAGE,
            EditTripEvent.StartDateChanged("31.02.2027") to TravelStrings.CREATE_DATES_INVALID_MESSAGE,
            EditTripEvent.EndDateChanged("11.11.2026") to TravelStrings.CREATE_DATE_ORDER_MESSAGE,
        )
        mistakes.forEach { (event, message) ->
            val viewModel = viewModel()
            viewModel.onEvent(event)
            viewModel.onEvent(EditTripEvent.SaveClicked)
            assertEquals(EditTripAction.ShowMessage(message), viewModel.actions.first())
        }
        assertTrue(repository.updates.isEmpty())
    }

    @Test
    fun aShorterTrip_asksBeforeItsProgramIsCut() = runTest {
        repository.updateResult = Result.failure(TripProgramOutsideDatesException())
        val viewModel = viewModel()
        viewModel.onEvent(EditTripEvent.EndDateChanged("12.11.2026"))
        viewModel.onEvent(EditTripEvent.SaveClicked)

        assertEquals(1, viewModel.uiState.value.shortenedDayCount)
        assertFalse(viewModel.uiState.value.isSaving)

        // "Vazgeç" keeps the form and sends nothing more.
        viewModel.onEvent(EditTripEvent.ShorteningDismissed)
        assertNull(viewModel.uiState.value.shortenedDayCount)
        assertEquals("12.11.2026", viewModel.uiState.value.endDate)
        assertEquals(listOf(false), repository.updates.map { it.second.removeItineraryOutsideDates })

        viewModel.onEvent(EditTripEvent.SaveClicked)
        repository.updateResult = Result.success(Unit)
        viewModel.onEvent(EditTripEvent.ShorteningConfirmed)

        assertEquals(listOf(false, false, true), repository.updates.map { it.second.removeItineraryOutsideDates })
        assertEquals(EditTripAction.NavigateBack, viewModel.actions.first())
        assertNull(viewModel.uiState.value.shortenedDayCount)
    }

    @Test
    fun aFailedSave_keepsTheForm() = runTest {
        repository.updateResult = Result.failure(Exception("offline"))
        val viewModel = viewModel()
        viewModel.onEvent(EditTripEvent.NameChanged("Yeni"))
        viewModel.onEvent(EditTripEvent.SaveClicked)

        assertEquals(
            EditTripAction.ShowMessage(TravelStrings.EDIT_SAVE_ERROR_MESSAGE),
            viewModel.actions.first(),
        )
        assertEquals("Yeni", viewModel.uiState.value.name)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun aTripThatDidNotLoad_canBeRetried_butNotSaved() {
        val loaded = repository.detail
        repository.detail = Result.failure(Exception("offline"))
        val viewModel = viewModel()
        assertEquals(TravelStrings.EDIT_LOAD_ERROR_MESSAGE, viewModel.uiState.value.loadError)

        viewModel.onEvent(EditTripEvent.NameChanged("x"))
        viewModel.onEvent(EditTripEvent.SaveClicked)
        assertTrue(repository.updates.isEmpty())

        repository.detail = loaded
        viewModel.onEvent(EditTripEvent.RetryLoadClicked)
        assertNull(viewModel.uiState.value.loadError)
        assertEquals("Kapadokya Seyahati", viewModel.uiState.value.name)
    }

    private fun viewModel() = EditTripViewModel(
        tripId = "trip-1",
        getTripDetail = GetTripDetailUseCase(repository),
        updateTrip = UpdateTripUseCase(repository),
    )
}
