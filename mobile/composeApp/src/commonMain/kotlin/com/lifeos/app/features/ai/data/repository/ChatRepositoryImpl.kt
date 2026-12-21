package com.lifeos.app.features.ai.data.repository

import com.lifeos.app.features.ai.data.dto.ChatRequestDto
import com.lifeos.app.features.ai.data.dto.ChatTaskActionDto
import com.lifeos.app.features.ai.data.dto.ChatTaskSuggestionDto
import com.lifeos.app.features.ai.data.dto.ChatTurnDto
import com.lifeos.app.features.ai.data.remote.ChatRemoteDataSource
import com.lifeos.app.features.ai.domain.model.ChatReply
import com.lifeos.app.features.ai.domain.model.ChatRole
import com.lifeos.app.features.ai.domain.model.ChatTurn
import com.lifeos.app.features.ai.domain.model.TaskAction
import com.lifeos.app.features.ai.domain.repository.ChatRepository
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskDueDate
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
                taskAction = response.taskAction?.toDomainOrNull(),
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

/** Null when the app can't read it, or a move that changes nothing: the reply is still shown, without a card. */
private fun ChatTaskActionDto.toDomainOrNull(): TaskAction? = try {
    val current = TaskDueDate(date = LocalDate.parse(currentDate), time = currentTime?.let { LocalTime.parse(it) })
    when (type) {
        "RESCHEDULE" -> TaskAction.Reschedule(
            taskId = taskId,
            title = title,
            current = current,
            newDate = newDate?.let { LocalDate.parse(it) },
            newTime = newTime?.let { LocalTime.parse(it) },
            reminderMinutesBefore = reminderMinutesBefore,
        ).takeIf { it.updated != current }
        "COMPLETE" -> TaskAction.Complete(taskId = taskId, title = title, current = current)
        else -> null
    }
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
