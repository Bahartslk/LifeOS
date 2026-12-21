import { Module } from '@nestjs/common';
import { AiModule } from '../ai/ai.module';
import { PlannerModule } from '../planner/planner.module';
import { UsersModule } from '../users/users.module';
import { AssistantChatController } from './assistant-chat.controller';
import { AssistantChatService } from './assistant-chat.service';
import { ChatUsageRepository } from './repositories/chat-usage.repository';

/**
 * AI chat (`POST /ai/chat`): a one-directional consumer of `AiModule`, like
 * `DailyBriefModule`, plus `UsersModule` for the user's time zone and `PlannerModule` to
 * read the open tasks a message may refer to (never to write them). Owns the
 * `ai_chat_usage` daily counter; stores no conversation content.
 */
@Module({
  imports: [AiModule, PlannerModule, UsersModule],
  controllers: [AssistantChatController],
  providers: [AssistantChatService, ChatUsageRepository],
})
export class AssistantChatModule {}
