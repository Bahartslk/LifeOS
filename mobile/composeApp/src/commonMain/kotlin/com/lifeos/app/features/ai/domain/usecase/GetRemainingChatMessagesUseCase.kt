package com.lifeos.app.features.ai.domain.usecase

import com.lifeos.app.features.ai.domain.repository.ChatRepository

/** How many chat messages the user can still send today; asking uses none of them up. */
class GetRemainingChatMessagesUseCase(private val chatRepository: ChatRepository) {
    suspend operator fun invoke(): Result<Int> = chatRepository.getRemainingMessages()
}
