package com.lifeos.app.features.ai.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.ai.domain.model.ChatDailyLimitReachedException
import com.lifeos.app.features.ai.domain.model.ChatRole
import com.lifeos.app.features.ai.domain.model.ChatTurn
import com.lifeos.app.features.ai.domain.usecase.AddSuggestedTaskUseCase
import com.lifeos.app.features.ai.domain.usecase.ApplyTaskActionUseCase
import com.lifeos.app.features.ai.domain.usecase.GetRemainingChatMessagesUseCase
import com.lifeos.app.features.ai.domain.usecase.SendChatMessageUseCase
import com.lifeos.app.features.ai.presentation.AiAssistantStrings
import com.lifeos.app.features.ai.presentation.chat.voice.VoiceInputResult
import com.lifeos.app.features.planner.domain.model.TaskNotFoundException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A short chat with the assistant. The conversation is kept only here, for
 * as long as the screen lives; every message sends the recent successful
 * turns along (the use case keeps the last
 * [SendChatMessageUseCase.MAX_HISTORY_TURNS]).
 *
 * A failed message stays in the list marked as failed and can be sent again.
 * The two kinds of `429` are told apart: the daily chat limit closes the
 * input for today, while the AI provider's quota shows the same message as
 * the Daily Brief and still allows a retry.
 *
 * A task the assistant prepared becomes a real one only when the user taps
 * "Ajandaya ekle" (or saves it in the form opened with "Düzenle"). Its status
 * lives with the message, so a second tap can't add it again. A change to an
 * existing task works the same way: only "Onayla" applies it, once.
 */
class AiChatViewModel(
    private val sendChatMessage: SendChatMessageUseCase,
    private val getRemainingMessages: GetRemainingChatMessagesUseCase,
    private val addSuggestedTask: AddSuggestedTaskUseCase,
    private val applyTaskAction: ApplyTaskActionUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    private val _actions = Channel<AiChatAction>(Channel.BUFFERED)
    val actions = _actions.receiveAsFlow()

    private var nextMessageId = 0L

    /** The message whose suggested task is open in the form. */
    private var editedMessageId: Long? = null

    init {
        loadRemainingMessages()
    }

    /**
     * Shows today's remaining messages before the first one is sent. Once a
     * message is on its way its own reply brings the newer count, so a late
     * answer here is ignored. If this fails the count just stays hidden.
     */
    private fun loadRemainingMessages() {
        viewModelScope.launch {
            getRemainingMessages().onSuccess { remaining ->
                _uiState.update {
                    if (it.messages.isNotEmpty()) return@update it
                    it.copy(remainingMessages = remaining, isLimitReached = remaining <= 0)
                }
            }
        }
    }

    fun onEvent(event: AiChatEvent) {
        when (event) {
            is AiChatEvent.InputChanged -> _uiState.update {
                it.copy(
                    input = event.value.take(SendChatMessageUseCase.MAX_MESSAGE_LENGTH),
                    voiceMessage = null,
                )
            }
            is AiChatEvent.VoiceInputFinished -> onVoiceInputFinished(event.result)
            AiChatEvent.SendClicked -> send(_uiState.value.input)
            is AiChatEvent.SuggestionClicked -> send(event.text)
            AiChatEvent.RetryClicked -> retry()
            is AiChatEvent.AddSuggestedTaskClicked -> addTask(event.messageId)
            is AiChatEvent.EditSuggestedTaskClicked -> editTask(event.messageId)
            is AiChatEvent.TaskActionConfirmed -> applyAction(event.messageId)
            is AiChatEvent.TaskActionDismissed ->
                if (openAction(event.messageId) != null) setActionStatus(event.messageId, TaskActionStatus.DISMISSED)
            AiChatEvent.PastTaskConfirmed -> {
                val messageId = _uiState.value.pastWarningMessageId ?: return
                _uiState.update { it.copy(pastWarningMessageId = null) }
                // A message has one card at most; the call for the other kind does nothing.
                addTask(messageId, pastConfirmed = true)
                applyAction(messageId, pastConfirmed = true)
            }
            AiChatEvent.PastTaskDismissed -> _uiState.update { it.copy(pastWarningMessageId = null) }
            AiChatEvent.EditedTaskSaved -> {
                editedMessageId?.let { setSuggestionStatus(it, SuggestionStatus.ADDED) }
                editedMessageId = null
            }
        }
    }

    /** Adds recognized speech to the end of the input. Without any, the input stays as it was. */
    private fun onVoiceInputFinished(result: VoiceInputResult) = _uiState.update { state ->
        when (result) {
            is VoiceInputResult.Recognized -> {
                val typed = state.input.trimEnd()
                val spoken = result.text.trim()
                val input = if (typed.isEmpty()) spoken else "$typed $spoken"
                state.copy(input = input.take(SendChatMessageUseCase.MAX_MESSAGE_LENGTH), voiceMessage = null)
            }
            VoiceInputResult.Cancelled -> state.copy(voiceMessage = null)
            VoiceInputResult.NotUnderstood -> state.copy(voiceMessage = AiChatStrings.VOICE_NOT_UNDERSTOOD_MESSAGE)
            VoiceInputResult.Failed -> state.copy(voiceMessage = AiChatStrings.VOICE_FAILED_MESSAGE)
        }
    }

    private fun addTask(messageId: Long, pastConfirmed: Boolean = false) {
        val task = addableTask(messageId) ?: return
        if (!pastConfirmed && addSuggestedTask.isPast(task.draft)) {
            _uiState.update { it.copy(pastWarningMessageId = messageId) }
            return
        }
        setSuggestionStatus(messageId, SuggestionStatus.ADDING)
        viewModelScope.launch {
            addSuggestedTask(task.draft)
                .onSuccess { setSuggestionStatus(messageId, SuggestionStatus.ADDED) }
                .onFailure { setSuggestionStatus(messageId, SuggestionStatus.FAILED) }
        }
    }

    private fun editTask(messageId: Long) {
        val task = addableTask(messageId) ?: return
        editedMessageId = messageId
        viewModelScope.launch { _actions.send(AiChatAction.EditDraft(task.draft)) }
    }

    /** The message's suggested task, unless it is being added or already was. */
    private fun addableTask(messageId: Long): SuggestedTaskUi? =
        _uiState.value.messages.find { it.id == messageId }?.suggestedTask?.takeIf { it.canAdd }

    private fun setSuggestionStatus(messageId: Long, status: SuggestionStatus) =
        updateMessage(messageId) { it.copy(suggestedTask = it.suggestedTask?.copy(status = status)) }

    private fun applyAction(messageId: Long, pastConfirmed: Boolean = false) {
        val task = openAction(messageId) ?: return
        if (!pastConfirmed && applyTaskAction.isPast(task.action)) {
            _uiState.update { it.copy(pastWarningMessageId = messageId) }
            return
        }
        setActionStatus(messageId, TaskActionStatus.APPLYING)
        viewModelScope.launch {
            applyTaskAction(task.action)
                .onSuccess { setActionStatus(messageId, TaskActionStatus.APPLIED) }
                .onFailure { error ->
                    val isGone = error is TaskNotFoundException
                    setActionStatus(messageId, if (isGone) TaskActionStatus.TASK_GONE else TaskActionStatus.FAILED)
                }
        }
    }

    /** The message's change to a task, unless it is being applied or was already decided. */
    private fun openAction(messageId: Long): TaskActionUi? =
        _uiState.value.messages.find { it.id == messageId }?.taskAction?.takeIf { it.canDecide }

    private fun setActionStatus(messageId: Long, status: TaskActionStatus) =
        updateMessage(messageId) { it.copy(taskAction = it.taskAction?.copy(status = status)) }

    private fun updateMessage(messageId: Long, transform: (ChatMessageUi) -> ChatMessageUi) = _uiState.update { state ->
        state.copy(messages = state.messages.map { if (it.id == messageId) transform(it) else it })
    }

    private fun send(text: String) {
        val state = _uiState.value
        val message = text.trim()
        if (message.isEmpty() || state.isSending || state.isLimitReached) return

        val pending = ChatMessageUi(
            id = nextMessageId++,
            role = ChatRole.USER,
            text = message,
            status = ChatMessageStatus.SENDING,
        )
        _uiState.update {
            it.copy(
                messages = it.messages + pending,
                input = "",
                isSending = true,
                errorMessage = null,
                voiceMessage = null,
            )
        }
        request(pending)
    }

    private fun retry() {
        val failed = _uiState.value.messages.lastOrNull() ?: return
        if (!_uiState.value.canRetry) return
        _uiState.update {
            it.copy(
                messages = it.messages.withStatus(failed.id, ChatMessageStatus.SENDING),
                isSending = true,
                errorMessage = null,
            )
        }
        request(failed)
    }

    /** Sends [message] with every earlier successful turn as history. */
    private fun request(message: ChatMessageUi) {
        val history = _uiState.value.messages
            .filter { it.status == ChatMessageStatus.SENT && it.id != message.id }
            .map { ChatTurn(role = it.role, text = it.text) }

        viewModelScope.launch {
            sendChatMessage(message.text, history)
                .onSuccess { reply ->
                    _uiState.update {
                        val answer = ChatMessageUi(
                            id = nextMessageId++,
                            role = ChatRole.ASSISTANT,
                            text = reply.reply,
                            suggestedTask = reply.suggestion?.let { draft -> SuggestedTaskUi(draft) },
                            taskAction = reply.taskAction?.let { action -> TaskActionUi(action) },
                        )
                        it.copy(
                            messages = it.messages.withStatus(message.id, ChatMessageStatus.SENT) + answer,
                            isSending = false,
                            remainingMessages = reply.remainingMessages,
                            // Nothing left today: close the input now instead of failing the next message.
                            isLimitReached = reply.remainingMessages <= 0,
                            errorMessage = if (reply.remainingMessages <= 0) AiChatStrings.LIMIT_REACHED_MESSAGE else null,
                        )
                    }
                }
                .onFailure { error ->
                    val limitReached = error is ChatDailyLimitReachedException
                    _uiState.update {
                        it.copy(
                            messages = it.messages.withStatus(message.id, ChatMessageStatus.FAILED),
                            isSending = false,
                            isLimitReached = it.isLimitReached || limitReached,
                            remainingMessages = if (limitReached) 0 else it.remainingMessages,
                            errorMessage = when (error) {
                                is ChatDailyLimitReachedException -> AiChatStrings.LIMIT_REACHED_MESSAGE
                                is AiQuotaExceededException -> AiAssistantStrings.AI_QUOTA_EXCEEDED_MESSAGE
                                else -> AiChatStrings.SEND_ERROR_MESSAGE
                            },
                        )
                    }
                }
        }
    }

    private fun List<ChatMessageUi>.withStatus(id: Long, status: ChatMessageStatus) =
        map { if (it.id == id) it.copy(status = status) else it }
}
