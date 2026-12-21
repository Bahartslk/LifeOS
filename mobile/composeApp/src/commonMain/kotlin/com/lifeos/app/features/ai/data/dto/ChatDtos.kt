package com.lifeos.app.features.ai.data.dto

import kotlinx.serialization.Serializable

/** Body of the backend's `POST /ai/chat` (`backend/src/modules/assistant-chat/dto/chat-request.dto.ts`). */
@Serializable
data class ChatRequestDto(
    val message: String,
    val history: List<ChatTurnDto>,
)

/** `role` is `"user"` or `"assistant"`. */
@Serializable
data class ChatTurnDto(
    val role: String,
    val text: String,
)

/** `GET /ai/chat/usage`'s response. */
@Serializable
data class ChatUsageDto(val remainingMessages: Int)

@Serializable
data class ChatResponseDto(
    val reply: String,
    val remainingMessages: Int,
    /** Null (or missing, from an older backend) when there is nothing to offer. */
    val suggestion: ChatTaskSuggestionDto? = null,
    /** Null (or missing, from an older backend) when no task is to be changed. */
    val taskAction: ChatTaskActionDto? = null,
)

/**
 * `type` is `"RESCHEDULE"` or `"COMPLETE"`; dates are `YYYY-MM-DD`, times
 * `HH:mm`. A null `newDate` or `newTime` stays as it is.
 */
@Serializable
data class ChatTaskActionDto(
    val type: String,
    val taskId: String,
    val title: String,
    val currentDate: String,
    val currentTime: String? = null,
    val reminderMinutesBefore: Int? = null,
    val newDate: String? = null,
    val newTime: String? = null,
)

/** `type` is `"TASK"` or `"MEETING"`, `date` `YYYY-MM-DD`, `time` `HH:mm`. */
@Serializable
data class ChatTaskSuggestionDto(
    val type: String,
    val title: String,
    val date: String,
    val time: String? = null,
    val reminderMinutesBefore: Int? = null,
)
