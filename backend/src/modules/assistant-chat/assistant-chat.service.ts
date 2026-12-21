import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { AppConfig } from '../../config/configuration';
import { todayInTimeZone } from '../../common/utils/date-time.util';
import { AiCapabilityService } from '../ai/capabilities/ai-capability.service';
import { UsersService } from '../users/users.service';
import {
  ASSISTANT_CHAT,
  ASSISTANT_CHAT_WITH_SUGGESTION,
  buildCalendar,
  buildChatInput,
} from './capabilities/assistant-chat.capability';
import { ChatRequestDto } from './dto/chat-request.dto';
import { ChatResponseDto, ChatUsageResponseDto } from './dto/chat-response.dto';
import { ChatDailyLimitReachedException } from './exceptions/chat-daily-limit-reached.exception';
import { ChatUsageRepository } from './repositories/chat-usage.repository';
import { checkTaskSuggestion, TaskSuggestion } from './task-suggestion';

/** Used when a user somehow has no time zone; matches the `users.timezone` default. */
const DEFAULT_TIME_ZONE = 'Europe/Istanbul';

/**
 * One stateless chat turn: reserve one of today's messages, ask the AI, and
 * return the reply with how many messages are left. Nothing about the
 * conversation is stored; only the daily count is.
 *
 * The message is reserved before the AI call (so concurrent requests can't
 * exceed the limit) and given back if the call fails, so a user never loses
 * a message for an answer they didn't get.
 *
 * With `includeSuggestion` the same AI call may also prepare one task or
 * meeting. It is only checked and returned here, never saved: the app saves
 * it through Planner's own endpoint once the user approves. Apps that don't
 * ask for suggestions can't show them, so they get the plain chat.
 */
@Injectable()
export class AssistantChatService {
  private readonly logger = new Logger(AssistantChatService.name);

  constructor(
    private readonly capabilityService: AiCapabilityService,
    private readonly usersService: UsersService,
    private readonly chatUsage: ChatUsageRepository,
    private readonly configService: ConfigService<AppConfig, true>,
  ) {}

  /** How many messages are left today, without using one up or calling the AI. */
  async getUsage(userId: string): Promise<ChatUsageResponseDto> {
    const dailyLimit = this.configService.get('ai.chatDailyLimit', { infer: true });
    const day = todayInTimeZone(await this.timeZoneOf(userId));
    const used = await this.chatUsage.countUsed(userId, day);
    return { remainingMessages: Math.max(dailyLimit - used, 0), dailyLimit };
  }

  async sendMessage(
    userId: string,
    dto: ChatRequestDto,
    includeSuggestion = false,
  ): Promise<ChatResponseDto> {
    const dailyLimit = this.configService.get('ai.chatDailyLimit', { infer: true });
    const timeZone = await this.timeZoneOf(userId);
    const now = new Date();
    const day = todayInTimeZone(timeZone, now);

    const used = await this.chatUsage.reserve(userId, day, dailyLimit);
    if (used === null) {
      throw new ChatDailyLimitReachedException(dailyLimit);
    }

    try {
      const conversation = buildChatInput(dto.message, dto.history ?? []);
      const { result } = await this.capabilityService.run(
        includeSuggestion ? ASSISTANT_CHAT_WITH_SUGGESTION : ASSISTANT_CHAT,
        userId,
        undefined,
        includeSuggestion ? `${buildCalendar(now, timeZone)}\n\n${conversation}` : conversation,
      );
      return {
        reply: result.reply,
        remainingMessages: Math.max(dailyLimit - used, 0),
        suggestion: includeSuggestion ? this.usableSuggestion(result.suggestion) : null,
      };
    } catch (error) {
      await this.chatUsage.release(userId, day);
      throw error;
    }
  }

  /** The model's suggestion if it is valid; an invalid one is dropped and the reply is kept. */
  private usableSuggestion(raw: unknown): TaskSuggestion | null {
    const { suggestion, problem } = checkTaskSuggestion(raw);
    if (problem) this.logger.warn(`Dropped an invalid chat suggestion: ${problem}`);
    return suggestion;
  }

  /** The user's own time zone: the limit resets at their midnight, and "yarın" is their tomorrow. */
  private async timeZoneOf(userId: string): Promise<string> {
    const user = await this.usersService.findById(userId);
    return user?.timezone || DEFAULT_TIME_ZONE;
  }
}
