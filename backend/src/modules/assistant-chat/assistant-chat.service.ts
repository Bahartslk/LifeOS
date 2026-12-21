import { Injectable, Logger, NotFoundException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { TaskStatus } from '@prisma/client';
import { AppConfig } from '../../config/configuration';
import { todayInTimeZone } from '../../common/utils/date-time.util';
import { AiCapabilityService } from '../ai/capabilities/ai-capability.service';
import { TaskResponseDto } from '../planner/dto/task-response.dto';
import { PlannerService } from '../planner/planner.service';
import { UsersService } from '../users/users.service';
import {
  ASSISTANT_CHAT,
  ASSISTANT_CHAT_WITH_SUGGESTION,
  ASSISTANT_CHAT_WITH_TASK_ACTIONS,
  buildCalendar,
  buildChatInput,
  buildTaskList,
} from './capabilities/assistant-chat.capability';
import { ChatRequestDto } from './dto/chat-request.dto';
import { ChatResponseDto, ChatUsageResponseDto } from './dto/chat-response.dto';
import { ChatDailyLimitReachedException } from './exceptions/chat-daily-limit-reached.exception';
import { ChatUsageRepository } from './repositories/chat-usage.repository';
import { checkRequestedAction, numberedTasks, TaskAction, toTaskAction } from './task-action';
import { checkTaskSuggestion, TaskSuggestion } from './task-suggestion';

/** Used when a user somehow has no time zone; matches the `users.timezone` default. */
const DEFAULT_TIME_ZONE = 'Europe/Istanbul';

/** Replaces the model's reply when its change is unusable: that reply would point to a card that isn't there. */
export const ACTION_NOT_PREPARED_REPLY =
  'Bu değişikliği hazırlayamadım. Hangi görevi ne zamana almak ya da tamamlamak istediğini biraz daha açık yazar mısın?';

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
 *
 * With `includeTaskActions` the model may instead move or complete one of the
 * open tasks, which it only knows by number. The number is turned into the
 * caller's own task here, and the task is read again after the AI call. This
 * too is only returned: the app applies it with Planner's update endpoints
 * after the user approves.
 */
@Injectable()
export class AssistantChatService {
  private readonly logger = new Logger(AssistantChatService.name);

  constructor(
    private readonly capabilityService: AiCapabilityService,
    private readonly usersService: UsersService,
    private readonly plannerService: PlannerService,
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
    includeTaskActions = false,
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
      const tasks = includeTaskActions ? await this.openTasks(userId, day) : null;
      const definition = tasks
        ? ASSISTANT_CHAT_WITH_TASK_ACTIONS
        : includeSuggestion
          ? ASSISTANT_CHAT_WITH_SUGGESTION
          : ASSISTANT_CHAT;
      const input = [
        includeSuggestion || tasks ? buildCalendar(now, timeZone) : null,
        tasks ? buildTaskList(tasks.numbered, tasks.unlistedCount) : null,
        buildChatInput(dto.message, dto.history ?? []),
      ];
      const { result } = await this.capabilityService.run(
        definition,
        userId,
        undefined,
        input.filter((part) => part !== null).join('\n\n'),
      );
      const response: ChatResponseDto = {
        reply: result.reply,
        remainingMessages: Math.max(dailyLimit - used, 0),
        suggestion: includeSuggestion ? this.usableSuggestion(result.suggestion) : null,
      };
      if (!tasks) return response;

      const { action, problem } = await this.usableAction(
        userId,
        result.taskAction,
        tasks.numbered,
      );
      if (action) return { ...response, suggestion: null, taskAction: action };
      if (problem) this.logger.warn(`Dropped an invalid chat task action: ${problem}`);
      const cardIsMissing = problem !== undefined && response.suggestion === null;
      return {
        ...response,
        reply: cardIsMissing ? ACTION_NOT_PREPARED_REPLY : response.reply,
        taskAction: null,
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

  /** The user's unfinished tasks, in the order the model sees them numbered. */
  private async openTasks(
    userId: string,
    today: string,
  ): Promise<{ numbered: TaskResponseDto[]; unlistedCount: number }> {
    const dashboard = await this.plannerService.getDashboard(userId, today);
    const open = [
      ...dashboard.overdueTasks,
      ...dashboard.todayTasks,
      ...dashboard.upcomingTasks,
    ].filter((task) => task.status !== TaskStatus.DONE);
    const numbered = numberedTasks(open, today);
    return { numbered, unlistedCount: open.length - numbered.length };
  }

  /** The model's change as one on a real task of this user, or why there is none (`problem` never holds the model's text). */
  private async usableAction(
    userId: string,
    raw: unknown,
    numbered: TaskResponseDto[],
  ): Promise<{ action: TaskAction | null; problem?: string }> {
    const { requested, problem } = checkRequestedAction(raw);
    if (!requested) return { action: null, problem };
    const listed = numbered[requested.taskNumber - 1];
    if (!listed) return { action: null, problem: 'taskNumber: not in the list' };

    // The answer took a few seconds: the task may be finished or deleted by now.
    const task = await this.findTask(userId, listed.id);
    if (!task || task.status === TaskStatus.DONE) {
      return { action: null, problem: 'taskNumber: no longer an open task' };
    }
    const action = toTaskAction(requested, task);
    return action ? { action } : { action: null, problem: 'date, time: nothing would change' };
  }

  private async findTask(userId: string, taskId: string): Promise<TaskResponseDto | null> {
    try {
      return await this.plannerService.getTask(userId, taskId);
    } catch (error) {
      if (error instanceof NotFoundException) return null;
      throw error;
    }
  }

  /** The user's own time zone: the limit resets at their midnight, and "yarın" is their tomorrow. */
  private async timeZoneOf(userId: string): Promise<string> {
    const user = await this.usersService.findById(userId);
    return user?.timezone || DEFAULT_TIME_ZONE;
  }
}
