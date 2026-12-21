import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { toDbDate, todayInTimeZone } from '../../common/utils/date-time.util';
import { AppConfig } from '../../config/configuration';
import { AiCapabilityService } from '../ai/capabilities/ai-capability.service';
import { PlannerService } from '../planner/planner.service';
import { UsersService } from '../users/users.service';
import {
  buildWeeklyCommentInput,
  firstSentences,
  WEEKLY_COMMENT,
  WEEKLY_COMMENT_MAX_SENTENCES,
} from './capabilities/weekly-comment.capability';
import { WeeklyCommentResponseDto } from './dto/weekly-comment-response.dto';
import { WeeklyReportResponseDto } from './dto/weekly-report-response.dto';
import { WeeklyCommentDailyLimitReachedException } from './exceptions/weekly-comment-daily-limit-reached.exception';
import { WeeklyCommentUsageRepository } from './repositories/weekly-comment-usage.repository';
import { calculateWeeklyReport, REPORT_DAYS, shiftDate } from './weekly-report.calculator';

/** Used when a user somehow has no time zone; matches the `users.timezone` default. */
const DEFAULT_TIME_ZONE = 'Europe/Istanbul';

/**
 * The weekly report. Every number is counted here in code; the AI only gets
 * the finished numbers and writes a comment on them, reserving one of today's
 * comments first and giving it back if the call fails (like `AssistantChatService`).
 */
@Injectable()
export class WeeklyReportService {
  constructor(
    private readonly plannerService: PlannerService,
    private readonly usersService: UsersService,
    private readonly capabilityService: AiCapabilityService,
    private readonly commentUsage: WeeklyCommentUsageRepository,
    private readonly configService: ConfigService<AppConfig, true>,
  ) {}

  async getReport(userId: string): Promise<WeeklyReportResponseDto> {
    const timeZone = await this.timeZoneOf(userId);
    return this.calculate(userId, timeZone, todayInTimeZone(timeZone));
  }

  async getComment(userId: string): Promise<WeeklyCommentResponseDto> {
    const dailyLimit = this.configService.get('ai.weeklyCommentDailyLimit', { infer: true });
    const timeZone = await this.timeZoneOf(userId);
    const today = todayInTimeZone(timeZone);

    const report = await this.calculate(userId, timeZone, today);
    if (!report.canComment) {
      const used = await this.commentUsage.countUsed(userId, today);
      return {
        comment: null,
        suggestion: null,
        remainingComments: Math.max(dailyLimit - used, 0),
      };
    }

    const used = await this.commentUsage.reserve(userId, today, dailyLimit);
    if (used === null) {
      throw new WeeklyCommentDailyLimitReachedException(dailyLimit);
    }

    try {
      const { result } = await this.capabilityService.run(
        WEEKLY_COMMENT,
        userId,
        undefined,
        buildWeeklyCommentInput(report),
      );
      return {
        comment: firstSentences(result.comment, WEEKLY_COMMENT_MAX_SENTENCES),
        suggestion: firstSentences(result.suggestion, 1),
        remainingComments: Math.max(dailyLimit - used, 0),
      };
    } catch (error) {
      await this.commentUsage.release(userId, today);
      throw error;
    }
  }

  private async calculate(
    userId: string,
    timeZone: string,
    today: string,
  ): Promise<WeeklyReportResponseDto> {
    const firstDay = shiftDate(today, 1 - REPORT_DAYS);
    // One day earlier than the previous period starts: its first local midnight can fall on
    // the UTC day before. The calculator drops what is outside the period.
    const since = toDbDate(shiftDate(firstDay, -REPORT_DAYS - 1));
    const [completed, due] = await Promise.all([
      this.plannerService.findCompletedSince(userId, since),
      this.plannerService.findDueBetween(userId, firstDay, today),
    ]);
    return calculateWeeklyReport(completed, due, today, timeZone);
  }

  private async timeZoneOf(userId: string): Promise<string> {
    const user = await this.usersService.findById(userId);
    return user?.timezone || DEFAULT_TIME_ZONE;
  }
}
