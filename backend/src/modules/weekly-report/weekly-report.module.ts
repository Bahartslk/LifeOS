import { Module } from '@nestjs/common';
import { AiModule } from '../ai/ai.module';
import { PlannerModule } from '../planner/planner.module';
import { UsersModule } from '../users/users.module';
import { WeeklyCommentUsageRepository } from './repositories/weekly-comment-usage.repository';
import { WeeklyReportController } from './weekly-report.controller';
import { WeeklyReportService } from './weekly-report.service';

/**
 * The weekly report (`/reports/weekly`): reads tasks through `PlannerService`
 * and asks `AiModule` only for the optional comment. Owns the
 * `ai_weekly_comment_usage` daily counter.
 */
@Module({
  imports: [AiModule, PlannerModule, UsersModule],
  controllers: [WeeklyReportController],
  providers: [WeeklyReportService, WeeklyCommentUsageRepository],
})
export class WeeklyReportModule {}
