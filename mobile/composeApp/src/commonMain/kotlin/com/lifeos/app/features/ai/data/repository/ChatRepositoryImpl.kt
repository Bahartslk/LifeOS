package com.lifeos.app.features.ai.data.repository

import com.lifeos.app.features.ai.data.dto.ChatRequestDto
import com.lifeos.app.features.ai.data.dto.ChatTaskSuggestionDto
import com.lifeos.app.features.ai.data.dto.ChatTurnDto
import com.lifeos.app.features.ai.data.remote.ChatRemoteDataSource
import com.lifeos.app.features.ai.domain.model.ChatReply
import com.lifeos.app.features.ai.domain.model.ChatRole
import com.lifeos.app.features.ai.domain.model.ChatTurn
import com.lifeos.app.features.ai.domain.repository.ChatRepository
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskType
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/** Nothing is cached or stored: the conversation lives in the chat screen's ViewModel. */
class ChatRepositoryImpl(private val remoteDataSource: ChatRemoteDataSource) : ChatRepository {

    override suspend fun sendMessage(message: String, history: List<ChatTurn>): Result<ChatReply> = try {
        val response = remoteDataSource.sendMessage(
            ChatRequestDto(message = message, history = history.map { it.toDto() }),
        )
        Result.success(
            ChatReply(
                reply = response.reply.trim(),
                remainingMessages = response.remainingMessages,
                suggestion = response.suggestion?.toDraft(),
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e.toAiFailure())
    }

    override suspend fun getRemainingMessages(): Result<Int> = try {
        Result.success(remoteDataSource.getUsage().remainingMessages)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

/** Null when the app can't read it (e.g. a type it doesn't know): the reply is still shown, without a card. */
private fun ChatTaskSuggestionDto.toDraft(): TaskDraft? = try {
    TaskDraft(
        type = TaskType.valueOf(type),
        title = title.trim(),
        date = LocalDate.parse(date),
        time = time?.let { LocalTime.parse(it) },
        reminderMinutesBefore = reminderMinutesBefore,
    ).takeIf { it.title.isNotEmpty() }
} catch (_: IllegalArgumentException) {
    null
}

private fun ChatTurn.toDto() = ChatTurnDto(
    role = when (role) {
        ChatRole.USER -> "user"
        ChatRole.ASSISTANT -> "assistant"
    },
    text = text,
)
