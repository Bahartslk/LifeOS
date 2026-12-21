package com.lifeos.app.features.ai.presentation.chat

import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.ai.domain.model.ChatDailyLimitReachedException
import com.lifeos.app.features.ai.domain.model.ChatReply
import com.lifeos.app.features.ai.domain.model.ChatRole
import com.lifeos.app.features.ai.domain.model.ChatTurn
import com.lifeos.app.features.ai.domain.model.TaskAction
import com.lifeos.app.features.ai.domain.repository.ChatRepository
import com.lifeos.app.features.ai.domain.usecase.AddSuggestedTaskUseCase
import com.lifeos.app.features.ai.domain.usecase.ApplyTaskActionUseCase
import com.lifeos.app.features.ai.domain.usecase.GetRemainingChatMessagesUseCase
import com.lifeos.app.features.ai.domain.usecase.SendChatMessageUseCase
import com.lifeos.app.features.ai.presentation.AiAssistantStrings
import com.lifeos.app.features.ai.presentation.chat.voice.VoiceInputResult
import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskChanges
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.model.TaskNotFoundException
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskSource
import com.lifeos.app.features.planner.domain.model.TaskStatus
import com.lifeos.app.features.planner.domain.model.TaskType
import com.lifeos.app.features.planner.domain.usecase.CompleteTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.CreateTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.UpdateTaskUseCase
import com.lifeos.app.features.planner.presentation.RecordingPlannerRepository
import com.lifeos.app.features.planner.presentation.fixedClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AiChatViewModelTest {

    private val repository = FakeChatRepository()
    private val planner = RecordingPlannerRepository()
    private lateinit var viewModel: AiChatViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = createViewModel()
    }

    private fun createViewModel() = AiChatViewModel(
        sendChatMessage = SendChatMessageUseCase(repository),
        getRemainingMessages = GetRemainingChatMessagesUseCase(repository),
        addSuggestedTask = AddSuggestedTaskUseCase(
            createTask = CreateTaskUseCase(planner),
            clock = fixedClock("2026-12-20T12:00:00Z"),
            timeZone = { TimeZone.UTC },
        ),
        applyTaskAction = ApplyTaskActionUseCase(
            updateTask = UpdateTaskUseCase(planner),
            completeTask = CompleteTaskUseCase(planner),
            clock = fixedClock("2026-12-20T12:00:00Z"),
            timeZone = { TimeZone.UTC },
        ),
    )

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun send_success_addsBothMessages_clearsInput_andShowsRemaining() = runTest {
        repository.results += Result.success(ChatReply("Önce raporu bitir.", remainingMessages = 4))

        viewModel.onEvent(AiChatEvent.InputChanged("  Bugün neye odaklanmalıyım?  "))
        viewModel.onEvent(AiChatEvent.SendClicked)

        val state = viewModel.uiState.value
        assertEquals(
            listOf(
                ChatRole.USER to "Bugün neye odaklanmalıyım?",
                ChatRole.ASSISTANT to "Önce raporu bitir.",
            ),
            state.messages.map { it.role to it.text },
        )
        assertTrue(state.messages.all { it.status == ChatMessageStatus.SENT })
        assertEquals("", state.input)
        assertEquals(4, state.remainingMessages)
        assertFalse(state.isSending)
        assertNull(state.errorMessage)
        assertEquals(emptyList(), repository.requests.single().history)
    }

    @Test
    fun opening_showsTheRemainingMessages_withoutSendingOne() = runTest {
        repository.remaining = Result.success(3)

        val state = createViewModel().uiState.value

        assertEquals(3, state.remainingMessages)
        assertFalse(state.isLimitReached)
        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun opening_withNothingLeft_closesTheInput() = runTest {
        repository.remaining = Result.success(0)

        val viewModel = createViewModel()
        viewModel.onEvent(AiChatEvent.SuggestionClicked("Soru"))

        assertTrue(viewModel.uiState.value.isLimitReached)
        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun opening_whenTheCountFails_staysUsable_withoutACountOrAnError() = runTest {
        repository.remaining = Result.failure(Exception("404 from an older backend"))
        repository.results += Result.success(ChatReply("Cevap", remainingMessages = 4))

        val viewModel = createViewModel()
        assertEquals(AiChatUiState(), viewModel.uiState.value)

        viewModel.onEvent(AiChatEvent.SuggestionClicked("Soru"))
        assertEquals(4, viewModel.uiState.value.remainingMessages)
    }

    @Test
    fun aLateCount_neverReplacesTheOneFromAReply() = runTest {
        repository.remaining = Result.success(5)
        repository.remainingGate = CompletableDeferred()
        repository.results += Result.success(ChatReply("Cevap", remainingMessages = 4))

        val viewModel = createViewModel()
        viewModel.onEvent(AiChatEvent.SuggestionClicked("Soru"))
        repository.remainingGate?.complete(Unit)

        assertEquals(4, viewModel.uiState.value.remainingMessages)
    }

    @Test
    fun suggestion_isSentDirectly() = runTest {
        repository.results += Result.success(ChatReply("Cevap", remainingMessages = 4))

        viewModel.onEvent(AiChatEvent.SuggestionClicked("Bugün neye odaklanmalıyım?"))

        assertEquals("Bugün neye odaklanmalıyım?", repository.requests.single().message)
    }

    @Test
    fun blankInput_andTapsWhileSending_sendNothing() = runTest {
        viewModel.onEvent(AiChatEvent.InputChanged("   "))
        viewModel.onEvent(AiChatEvent.SendClicked)
        assertTrue(repository.requests.isEmpty())

        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        repository.results += Result.success(ChatReply("Cevap", remainingMessages = 4))
        viewModel.onEvent(AiChatEvent.SuggestionClicked("Birinci"))
        assertTrue(viewModel.uiState.value.isSending)
        viewModel.onEvent(AiChatEvent.SuggestionClicked("İkinci"))
        gate.complete(Unit)

        assertEquals(listOf("Birinci"), repository.requests.map { it.message })
    }

    @Test
    fun input_isLimitedTo500Characters() = runTest {
        viewModel.onEvent(AiChatEvent.InputChanged("a".repeat(520)))

        assertEquals(500, viewModel.uiState.value.input.length)
    }

    private fun speak(result: VoiceInputResult) = viewModel.onEvent(AiChatEvent.VoiceInputFinished(result))

    @Test
    fun speech_goesIntoTheInput_andIsNotSent() = runTest {
        speak(VoiceInputResult.Recognized("yarın toplantı ekle"))

        assertEquals("yarın toplantı ekle", viewModel.uiState.value.input)
        assertTrue(viewModel.uiState.value.canSend)
        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun speech_isAddedAfterTypedText_withinTheLimit() = runTest {
        viewModel.onEvent(AiChatEvent.InputChanged("Merhaba, "))
        speak(VoiceInputResult.Recognized("yarın ne var"))
        assertEquals("Merhaba, yarın ne var", viewModel.uiState.value.input)

        viewModel.onEvent(AiChatEvent.InputChanged("a".repeat(495)))
        speak(VoiceInputResult.Recognized("toplantı"))
        assertEquals("a".repeat(495) + " topl", viewModel.uiState.value.input)
    }

    @Test
    fun cancelledSpeech_keepsTheInput_withoutAMessage() = runTest {
        viewModel.onEvent(AiChatEvent.InputChanged("Yarım kalan"))
        speak(VoiceInputResult.Cancelled)

        assertEquals("Yarım kalan", viewModel.uiState.value.input)
        assertNull(viewModel.uiState.value.voiceMessage)
    }

    @Test
    fun failedSpeech_keepsTheInput_andSaysWhy_untilTheNextInput() = runTest {
        viewModel.onEvent(AiChatEvent.InputChanged("Yarım kalan"))
        speak(VoiceInputResult.NotUnderstood)
        assertEquals(AiChatStrings.VOICE_NOT_UNDERSTOOD_MESSAGE, viewModel.uiState.value.voiceMessage)

        speak(VoiceInputResult.Failed)
        assertEquals(AiChatStrings.VOICE_FAILED_MESSAGE, viewModel.uiState.value.voiceMessage)
        assertEquals("Yarım kalan", viewModel.uiState.value.input)

        viewModel.onEvent(AiChatEvent.InputChanged("Yarım kalan mesaj"))
        assertNull(viewModel.uiState.value.voiceMessage)
    }

    @Test
    fun voice_isOff_whileSendingAndWithNothingLeftToday() = runTest {
        assertTrue(viewModel.uiState.value.canUseVoice)
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        repository.results += Result.success(ChatReply("Son cevap", remainingMessages = 0))

        viewModel.onEvent(AiChatEvent.SuggestionClicked("Son soru"))
        assertFalse(viewModel.uiState.value.canUseVoice)
        gate.complete(Unit)

        assertTrue(viewModel.uiState.value.isLimitReached)
        assertFalse(viewModel.uiState.value.canUseVoice)
    }

    @Test
    fun failure_marksTheMessageFailed_andRetrySendsItAgainWithoutItInTheHistory() = runTest {
        repository.results += Result.success(ChatReply("İlk cevap", remainingMessages = 4))
        viewModel.onEvent(AiChatEvent.SuggestionClicked("İlk soru"))
        repository.results += Result.failure(RuntimeException("timeout"))

        viewModel.onEvent(AiChatEvent.SuggestionClicked("İkinci soru"))

        var state = viewModel.uiState.value
        assertEquals(ChatMessageStatus.FAILED, state.messages.last().status)
        assertEquals(AiChatStrings.SEND_ERROR_MESSAGE, state.errorMessage)
        assertTrue(state.canRetry)

        repository.results += Result.success(ChatReply("İkinci cevap", remainingMessages = 3))
        viewModel.onEvent(AiChatEvent.RetryClicked)

        state = viewModel.uiState.value
        assertEquals(listOf("İlk soru", "İlk cevap", "İkinci soru", "İkinci cevap"), state.messages.map { it.text })
        assertTrue(state.messages.all { it.status == ChatMessageStatus.SENT })
        val retried = repository.requests.last()
        assertEquals("İkinci soru", retried.message)
        assertEquals(listOf("İlk soru", "İlk cevap"), retried.history.map { it.text })
    }

    @Test
    fun history_sendsOnlyTheLast8Turns() = runTest {
        repeat(5) { i ->
            repository.results += Result.success(ChatReply("cevap $i", remainingMessages = 10))
            viewModel.onEvent(AiChatEvent.SuggestionClicked("soru $i"))
        }
        repository.results += Result.success(ChatReply("cevap 5", remainingMessages = 10))

        viewModel.onEvent(AiChatEvent.SuggestionClicked("soru 5"))

        val history = repository.requests.last().history
        assertEquals(SendChatMessageUseCase.MAX_HISTORY_TURNS, history.size)
        assertEquals("soru 1", history.first().text)
        assertEquals("cevap 4", history.last().text)
        assertEquals(ChatRole.ASSISTANT, history.last().role)
    }

    @Test
    fun dailyChatLimit_closesTheInputForToday() = runTest {
        repository.results += Result.failure(ChatDailyLimitReachedException())

        viewModel.onEvent(AiChatEvent.SuggestionClicked("Bir soru"))

        val state = viewModel.uiState.value
        assertTrue(state.isLimitReached)
        assertEquals(0, state.remainingMessages)
        assertEquals(AiChatStrings.LIMIT_REACHED_MESSAGE, state.errorMessage)
        assertFalse(state.canRetry)

        viewModel.onEvent(AiChatEvent.InputChanged("Yine de"))
        viewModel.onEvent(AiChatEvent.SendClicked)
        viewModel.onEvent(AiChatEvent.RetryClicked)
        assertEquals(1, repository.requests.size)
    }

    @Test
    fun aiQuota_showsTheAiQuotaMessage_andKeepsTheInputOpen() = runTest {
        repository.results += Result.failure(AiQuotaExceededException())

        viewModel.onEvent(AiChatEvent.SuggestionClicked("Bir soru"))

        val state = viewModel.uiState.value
        assertFalse(state.isLimitReached)
        assertEquals(AiAssistantStrings.AI_QUOTA_EXCEEDED_MESSAGE, state.errorMessage)
        assertTrue(state.canRetry)
    }

    @Test
    fun lastAllowedMessage_closesTheInputWithoutAnotherRequest() = runTest {
        repository.results += Result.success(ChatReply("Son cevap", remainingMessages = 0))

        viewModel.onEvent(AiChatEvent.SuggestionClicked("Son soru"))

        val state = viewModel.uiState.value
        assertTrue(state.isLimitReached)
        assertEquals("Son cevap", state.messages.last().text)
        assertEquals(AiChatStrings.LIMIT_REACHED_MESSAGE, state.errorMessage)
    }

    /** Sends a message answered with [draft] and returns the answer's id. */
    private fun receiveSuggestion(draft: TaskDraft = DRAFT): Long {
        repository.results += Result.success(ChatReply("Hazırladım.", remainingMessages = 4, suggestion = draft))
        viewModel.onEvent(AiChatEvent.SuggestionClicked("ajandaya ekle"))
        return viewModel.uiState.value.messages.last().id
    }

    private fun suggestionStatus() = viewModel.uiState.value.messages.last().suggestedTask?.status

    @Test
    fun aSuggestedTask_isOnlyShown_untilTheUserAddsIt() = runTest {
        val id = receiveSuggestion()
        assertEquals(SuggestionStatus.READY, suggestionStatus())
        assertTrue(planner.requests.isEmpty())

        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))

        assertEquals(SuggestionStatus.ADDED, suggestionStatus())
        assertEquals("Diş randevusu", planner.requests.single().title)
    }

    @Test
    fun tappingAddAgain_whileSavingOrAfterwards_createsOneTask() = runTest {
        val gate = CompletableDeferred<Unit>()
        planner.createGate = gate
        val id = receiveSuggestion()

        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))
        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))
        viewModel.onEvent(AiChatEvent.EditSuggestedTaskClicked(id))
        assertEquals(SuggestionStatus.ADDING, suggestionStatus())
        gate.complete(Unit)
        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))

        assertEquals(1, planner.requests.size)
        assertEquals(SuggestionStatus.ADDED, suggestionStatus())
    }

    @Test
    fun aFailedAdd_canBeTriedAgain() = runTest {
        planner.createFailure = RuntimeException("offline")
        val id = receiveSuggestion()
        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))
        assertEquals(SuggestionStatus.FAILED, suggestionStatus())

        planner.createFailure = null
        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))
        assertEquals(SuggestionStatus.ADDED, suggestionStatus())
    }

    @Test
    fun aPastTime_isAddedOnlyAfterConfirming() = runTest {
        val id = receiveSuggestion(DRAFT.copy(date = LocalDate(2026, 12, 20), time = LocalTime(9, 0)))

        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))
        assertEquals(id, viewModel.uiState.value.pastWarningMessageId)
        viewModel.onEvent(AiChatEvent.PastTaskDismissed)
        assertNull(viewModel.uiState.value.pastWarningMessageId)
        assertTrue(planner.requests.isEmpty())

        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))
        viewModel.onEvent(AiChatEvent.PastTaskConfirmed)
        assertNull(viewModel.uiState.value.pastWarningMessageId)
        assertEquals(1, planner.requests.size)
        assertEquals(SuggestionStatus.ADDED, suggestionStatus())
    }

    @Test
    fun edit_opensTheFormWithTheDraft_andMarksItAddedOnceSavedThere() = runTest {
        val id = receiveSuggestion()
        viewModel.onEvent(AiChatEvent.EditSuggestedTaskClicked(id))
        assertEquals(AiChatAction.EditDraft(DRAFT), viewModel.actions.first())
        assertEquals(SuggestionStatus.READY, suggestionStatus())

        viewModel.onEvent(AiChatEvent.EditedTaskSaved)
        viewModel.onEvent(AiChatEvent.AddSuggestedTaskClicked(id))

        assertEquals(SuggestionStatus.ADDED, suggestionStatus())
        assertTrue(planner.requests.isEmpty())
    }

    /** Sends a message answered with [action] and returns the answer's id. */
    private fun receiveAction(action: TaskAction = MOVE): Long {
        planner.task = TASK
        repository.results += Result.success(ChatReply("Hazırladım.", remainingMessages = 4, taskAction = action))
        viewModel.onEvent(AiChatEvent.SuggestionClicked("yarına ertele"))
        return viewModel.uiState.value.messages.last().id
    }

    private fun actionStatus() = viewModel.uiState.value.messages.last().taskAction?.status

    @Test
    fun aPreparedMove_changesNothing_untilApproved_andThenSendsOnlyTheNewDate() = runTest {
        val id = receiveAction()
        assertEquals(TaskActionStatus.READY, actionStatus())
        assertTrue(planner.updates.isEmpty())

        viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))

        assertEquals(TaskActionStatus.APPLIED, actionStatus())
        assertEquals(listOf("task-1" to TaskChanges(dueDate = LocalDate(2026, 12, 22))), planner.updates)
        assertTrue(planner.requests.isEmpty())
    }

    @Test
    fun aPreparedCompletion_completesTheTask_onceApproved() = runTest {
        val id = receiveAction(COMPLETION)
        assertTrue(planner.completions.isEmpty())

        viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))

        assertEquals(TaskActionStatus.APPLIED, actionStatus())
        assertEquals(listOf("task-1"), planner.completions)
        assertTrue(planner.updates.isEmpty())
    }

    @Test
    fun tappingApproveAgain_whileSavingOrAfterwards_sendsOneRequest() = runTest {
        listOf(MOVE, COMPLETION).forEach { action ->
            val gate = CompletableDeferred<Unit>()
            planner.updateGate = gate
            val id = receiveAction(action)

            viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))
            viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))
            viewModel.onEvent(AiChatEvent.TaskActionDismissed(id))
            assertEquals(TaskActionStatus.APPLYING, actionStatus())
            gate.complete(Unit)
            viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))
            assertEquals(TaskActionStatus.APPLIED, actionStatus())
        }

        assertEquals(1, planner.updates.size)
        assertEquals(1, planner.completions.size)
    }

    @Test
    fun aDismissedChange_isNeverApplied() = runTest {
        val id = receiveAction()

        viewModel.onEvent(AiChatEvent.TaskActionDismissed(id))
        viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))

        assertEquals(TaskActionStatus.DISMISSED, actionStatus())
        assertTrue(planner.updates.isEmpty())
    }

    @Test
    fun aFailedChange_canBeTriedAgain_butNotForADeletedTask() = runTest {
        planner.updateFailure = RuntimeException("offline")
        val id = receiveAction()
        viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))
        assertEquals(TaskActionStatus.FAILED, actionStatus())

        planner.updateFailure = TaskNotFoundException("task-1")
        viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))
        assertEquals(TaskActionStatus.TASK_GONE, actionStatus())

        viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))
        assertEquals(2, planner.updates.size)
    }

    @Test
    fun aMoveIntoThePast_isAppliedOnlyAfterConfirming() = runTest {
        val id = receiveAction(MOVE.copy(newDate = LocalDate(2026, 12, 20), newTime = LocalTime(9, 0)))

        viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))
        assertEquals(id, viewModel.uiState.value.pastWarningMessageId)
        assertTrue(viewModel.uiState.value.isPastWarningForChange)
        viewModel.onEvent(AiChatEvent.PastTaskDismissed)
        assertEquals(TaskActionStatus.READY, actionStatus())
        assertTrue(planner.updates.isEmpty())

        viewModel.onEvent(AiChatEvent.TaskActionConfirmed(id))
        viewModel.onEvent(AiChatEvent.PastTaskConfirmed)
        assertEquals(TaskActionStatus.APPLIED, actionStatus())
        assertEquals(1, planner.updates.size)
    }

    private companion object {
        val DRAFT = TaskDraft(TaskType.TASK, "Diş randevusu", LocalDate(2026, 12, 21), LocalTime(15, 0), 0)
        val TASK = Task(
            id = "task-1",
            title = "Dişçi randevusu",
            description = null,
            dueDate = TaskDueDate(LocalDate(2026, 12, 21), LocalTime(15, 0)),
            priority = TaskPriority.MEDIUM,
            category = TaskCategory.PERSONAL,
            status = TaskStatus.TODO,
            source = TaskSource.PLANNER,
            createdAt = LocalDate(2026, 12, 1),
        )
        val MOVE = TaskAction.Reschedule("task-1", TASK.title, TASK.dueDate, LocalDate(2026, 12, 22), null, 30)
        val COMPLETION = TaskAction.Complete("task-1", TASK.title, TASK.dueDate)
    }

    private class FakeChatRepository : ChatRepository {
        data class Request(val message: String, val history: List<ChatTurn>)

        val requests = mutableListOf<Request>()
        val results = ArrayDeque<Result<ChatReply>>()
        var gate: CompletableDeferred<Unit>? = null
        var remaining: Result<Int> = Result.failure(Exception("not set"))
        var remainingGate: CompletableDeferred<Unit>? = null

        override suspend fun getRemainingMessages(): Result<Int> {
            remainingGate?.await()
            return remaining
        }

        override suspend fun sendMessage(message: String, history: List<ChatTurn>): Result<ChatReply> {
            requests += Request(message, history)
            gate?.await()
            return results.removeFirst()
        }
    }
}
