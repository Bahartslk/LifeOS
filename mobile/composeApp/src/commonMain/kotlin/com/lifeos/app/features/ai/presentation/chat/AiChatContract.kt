package com.lifeos.app.features.ai.presentation.chat

import com.lifeos.app.features.ai.domain.model.ChatRole
import com.lifeos.app.features.ai.presentation.chat.voice.VoiceInputResult
import com.lifeos.app.features.planner.domain.model.TaskDraft

enum class ChatMessageStatus { SENT, SENDING, FAILED }

/** [FAILED] can be tried again; [ADDED] is final, so one suggestion never becomes two tasks. */
enum class SuggestionStatus { READY, ADDING, ADDED, FAILED }

data class SuggestedTaskUi(
    val draft: TaskDraft,
    val status: SuggestionStatus = SuggestionStatus.READY,
) {
    val canAdd: Boolean get() = status == SuggestionStatus.READY || status == SuggestionStatus.FAILED
}

data class ChatMessageUi(
    val id: Long,
    val role: ChatRole,
    val text: String,
    val status: ChatMessageStatus = ChatMessageStatus.SENT,
    /** The task the assistant prepared with this answer, shown as a card under it. */
    val suggestedTask: SuggestedTaskUi? = null,
)

/**
 * The chat screen's state. The conversation lives only here (the backend
 * keeps none); [remainingMessages] is null until the count is loaded.
 * [isLimitReached] closes the input for the rest of the day.
 */
data class AiChatUiState(
    val messages: List<ChatMessageUi> = emptyList(),
    val input: String = "",
    val isSending: Boolean = false,
    val remainingMessages: Int? = null,
    val isLimitReached: Boolean = false,
    val errorMessage: String? = null,
    /** Why the last try at speaking gave no text. Separate from [errorMessage], which belongs to sending. */
    val voiceMessage: String? = null,
    /** The message whose suggested task is already in the past; the user confirms before it is added. */
    val pastWarningMessageId: Long? = null,
) {
    val canSend: Boolean get() = input.isNotBlank() && !isSending && !isLimitReached
    val canUseVoice: Boolean get() = !isSending && !isLimitReached
    val showSuggestions: Boolean get() = messages.isEmpty()

    /** The last message failed and can be sent again (not when today's limit is used up). */
    val canRetry: Boolean
        get() = !isSending && !isLimitReached && messages.lastOrNull()?.status == ChatMessageStatus.FAILED
}

sealed interface AiChatEvent {
    data class InputChanged(val value: String) : AiChatEvent
    /** The speech screen closed. Its text only goes into the input; sending stays the user's tap. */
    data class VoiceInputFinished(val result: VoiceInputResult) : AiChatEvent
    data object SendClicked : AiChatEvent
    data class SuggestionClicked(val text: String) : AiChatEvent
    data object RetryClicked : AiChatEvent
    data class AddSuggestedTaskClicked(val messageId: Long) : AiChatEvent
    data class EditSuggestedTaskClicked(val messageId: Long) : AiChatEvent
    data object PastTaskConfirmed : AiChatEvent
    data object PastTaskDismissed : AiChatEvent
    /** The form opened with "Düzenle" saved the task. */
    data object EditedTaskSaved : AiChatEvent
}

sealed interface AiChatAction {
    /** Open Create Task filled with [draft]. */
    data class EditDraft(val draft: TaskDraft) : AiChatAction
}
