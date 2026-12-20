package com.lifeos.app.features.travel.presentation

import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.travel.domain.model.AccommodationPreference
import com.lifeos.app.features.travel.domain.model.TransportationType
import com.lifeos.app.features.travel.domain.model.TravelCompanions
import com.lifeos.app.features.travel.domain.model.TravelListData
import com.lifeos.app.features.travel.domain.model.TravelStyle
import com.lifeos.app.features.travel.domain.model.TripCurrency
import com.lifeos.app.features.travel.domain.model.TripDetail
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest
import com.lifeos.app.features.travel.domain.model.TripPlanLimitReachedException
import com.lifeos.app.features.travel.domain.model.UpdateTripRequest
import com.lifeos.app.features.travel.domain.repository.TravelRepository
import com.lifeos.app.features.travel.domain.repository.TripGenerationRepository
import com.lifeos.app.features.travel.domain.usecase.GenerateTripUseCase
import com.lifeos.app.features.travel.domain.usecase.SaveTripUseCase
import com.lifeos.app.features.travel.testDraft
import com.lifeos.app.features.travel.testRequest
import kotlinx.coroutines.CompletableDeferred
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CreateTripViewModelTest {

    private val generation = FakeGeneration()
    private val travel = RecordingTravelRepository()
    private lateinit var viewModel: CreateTripViewModel
    private val state get() = viewModel.uiState.value

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = CreateTripViewModel(GenerateTripUseCase(generation), SaveTripUseCase(travel))
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun generate_sendsTheForm_andShowsThePlan() = runTest {
        fillForm()

        viewModel.onEvent(CreateTripEvent.GenerateClicked)

        assertEquals(testRequest, generation.requests.single())
        assertEquals(testDraft, state.generatedDraft)
        assertEquals(2, state.remainingPlans)
        assertFalse(state.isGenerating)
        assertNull(state.generationError)
    }

    @Test
    fun currency_isTurkishLiraByDefault() {
        assertEquals(TripCurrency.TRY, state.currency)
    }

    @Test
    fun tapsWhileGenerating_startNoSecondCall() = runTest {
        fillForm()
        val gate = CompletableDeferred<Unit>()
        generation.gate = gate

        viewModel.onEvent(CreateTripEvent.GenerateClicked)
        assertTrue(state.isGenerating)
        viewModel.onEvent(CreateTripEvent.GenerateClicked)
        gate.complete(Unit)

        assertEquals(1, generation.requests.size)
        assertFalse(state.isGenerating)
    }

    @Test
    fun failure_showsAnErrorAndNoPlan_andRetryingWorks() = runTest {
        fillForm()
        generation.result = Result.failure(RuntimeException("timeout"))

        viewModel.onEvent(CreateTripEvent.GenerateClicked)

        assertEquals(TravelStrings.CREATE_GENERATION_ERROR_MESSAGE, state.generationError)
        assertNull(state.generatedDraft)
        assertEquals(" Kyoto ", state.destinationCity)

        generation.result = Result.success(testDraft)
        viewModel.onEvent(CreateTripEvent.GenerateClicked)

        assertNull(state.generationError)
        assertEquals(testDraft, state.generatedDraft)
    }

    @Test
    fun aiQuota_hasItsOwnMessage_andCanBeRetried() = runTest {
        fillForm()
        generation.result = Result.failure(AiQuotaExceededException())

        viewModel.onEvent(CreateTripEvent.GenerateClicked)

        assertEquals(TravelStrings.CREATE_AI_QUOTA_MESSAGE, state.generationError)
        assertNull(state.remainingPlans)
    }

    @Test
    fun dailyLimit_isShownAsNoPlansLeft() = runTest {
        fillForm()
        generation.result = Result.failure(TripPlanLimitReachedException())

        viewModel.onEvent(CreateTripEvent.GenerateClicked)

        assertEquals(0, state.remainingPlans)
        assertNull(state.generationError)
        assertNull(state.generatedDraft)
    }

    @Test
    fun failedRegeneration_keepsTheEarlierPlan() = runTest {
        fillForm()
        viewModel.onEvent(CreateTripEvent.GenerateClicked)
        generation.result = Result.failure(RuntimeException("timeout"))

        viewModel.onEvent(CreateTripEvent.RegenerateClicked)

        assertEquals(testDraft, state.generatedDraft)
        assertEquals(TravelStrings.CREATE_GENERATION_ERROR_MESSAGE, state.generationError)
    }

    @Test
    fun invalidForm_explainsWhatToFix_andUsesNoPlan() = runTest {
        val cases = listOf(
            CreateTripEvent.CityChanged("  ") to TravelStrings.CREATE_DESTINATION_REQUIRED_MESSAGE,
            CreateTripEvent.StartDateChanged("31.02.2027") to TravelStrings.CREATE_DATES_INVALID_MESSAGE,
            CreateTripEvent.EndDateChanged("27.02.2027") to TravelStrings.CREATE_DATE_ORDER_MESSAGE,
            CreateTripEvent.EndDateChanged("14.03.2027") to TravelStrings.CREATE_TOO_LONG_MESSAGE,
            CreateTripEvent.BudgetAmountChanged("0") to TravelStrings.CREATE_BUDGET_INVALID_MESSAGE,
            CreateTripEvent.BudgetAmountChanged("10,5") to TravelStrings.CREATE_BUDGET_INVALID_MESSAGE,
            CreateTripEvent.BudgetAmountChanged("100000001") to TravelStrings.CREATE_BUDGET_INVALID_MESSAGE,
        )
        cases.forEach { (change, message) ->
            fillForm()
            viewModel.onEvent(change)

            viewModel.onEvent(CreateTripEvent.GenerateClicked)

            assertEquals(CreateTripAction.ShowMessage(message), viewModel.actions.first())
        }
        assertTrue(generation.requests.isEmpty())
    }

    @Test
    fun fourteenDays_andThousandsSeparators_areAccepted() = runTest {
        fillForm()
        viewModel.onEvent(CreateTripEvent.EndDateChanged("13.03.2027"))
        viewModel.onEvent(CreateTripEvent.BudgetAmountChanged("1.250.000"))

        viewModel.onEvent(CreateTripEvent.GenerateClicked)

        assertEquals(14, generation.requests.single().dayCount)
        assertEquals(1_250_000, generation.requests.single().budgetAmount)
    }

    @Test
    fun notes_areLimitedTo500Characters() {
        viewModel.onEvent(CreateTripEvent.NotesChanged("a".repeat(520)))

        assertEquals(500, state.additionalNotes.length)
    }

    @Test
    fun save_storesTheDraft_andOpensTheTrip() = runTest {
        fillForm()
        viewModel.onEvent(CreateTripEvent.GenerateClicked)

        viewModel.onEvent(CreateTripEvent.SaveClicked)

        assertEquals(listOf(testDraft), travel.saved)
        assertEquals(CreateTripAction.NavigateToTripDetail("trip-1"), viewModel.actions.first())
    }

    @Test
    fun failedSave_keepsThePlan() = runTest {
        fillForm()
        viewModel.onEvent(CreateTripEvent.GenerateClicked)
        travel.saveResult = Result.failure(RuntimeException("offline"))

        viewModel.onEvent(CreateTripEvent.SaveClicked)

        assertEquals(testDraft, state.generatedDraft)
        assertFalse(state.isSaving)
        assertEquals(
            CreateTripAction.ShowMessage(TravelStrings.CREATE_SAVE_ERROR_MESSAGE),
            viewModel.actions.first(),
        )
    }

    @Test
    fun money_usesTurkishSeparators() {
        assertEquals("60.000 ₺", TravelStrings.moneyLabel(60_000, TripCurrency.TRY))
        assertEquals("950 €", TravelStrings.moneyLabel(950, TripCurrency.EUR))
        assertEquals("1.250.000 $", TravelStrings.moneyLabel(1_250_000, TripCurrency.USD))
    }

    /** The form that produces [testRequest]. */
    private fun fillForm() = listOf(
        CreateTripEvent.CountryChanged("Japonya"),
        CreateTripEvent.CityChanged(" Kyoto "),
        CreateTripEvent.StartDateChanged("28.02.2027"),
        CreateTripEvent.EndDateChanged("01.03.2027"),
        CreateTripEvent.StyleSelected(TravelStyle.ADVENTURE),
        CreateTripEvent.BudgetAmountChanged("60000"),
        CreateTripEvent.CurrencySelected(TripCurrency.EUR),
        CreateTripEvent.CompanionsSelected(TravelCompanions.COUPLE),
        CreateTripEvent.TransportationSelected(TransportationType.TRAIN),
        CreateTripEvent.AccommodationPreferenceSelected(AccommodationPreference.BOUTIQUE),
        CreateTripEvent.NotesChanged("Az yürüyelim."),
    ).forEach(viewModel::onEvent)

    private class FakeGeneration : TripGenerationRepository {
        val requests = mutableListOf<TripGenerationRequest>()
        var result: Result<TripDraft> = Result.success(testDraft)
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun generateTrip(request: TripGenerationRequest): Result<TripDraft> {
            requests += request
            gate?.await()
            return result
        }
    }

    private class RecordingTravelRepository : TravelRepository {
        val saved = mutableListOf<TripDraft>()
        var saveResult: Result<String> = Result.success("trip-1")

        override suspend fun saveTrip(draft: TripDraft): Result<String> {
            saved += draft
            return saveResult
        }

        override suspend fun getTravelList(): Result<TravelListData> = error("not used")
        override suspend fun getTripDetail(tripId: String): Result<TripDetail> = error("not used")
        override suspend fun updateTrip(tripId: String, request: UpdateTripRequest): Result<Unit> = error("not used")
        override suspend fun deleteTrip(tripId: String): Result<Unit> = error("not used")
    }
}
