import { Injectable } from '@nestjs/common';
import { PrismaService } from '../../../prisma/prisma.service';

/**
 * The per-user daily comment counter (`ai_weekly_comment_usage`), with the
 * same single-statement writes as `ChatUsageRepository`, so concurrent
 * requests can never push a user past the limit.
 */
@Injectable()
export class WeeklyCommentUsageRepository {
  constructor(private readonly prisma: PrismaService) {}

  /** Takes one comment from the allowance for `day` ("YYYY-MM-DD"). Returns the comments now used, or `null` when the limit was already reached. */
  async reserve(userId: string, day: string, dailyLimit: number): Promise<number | null> {
    const rows = await this.prisma.$queryRaw<{ comment_count: number }[]>`
      INSERT INTO ai_weekly_comment_usage (id, user_id, usage_date, comment_count, created_at, updated_at)
      VALUES (gen_random_uuid(), ${userId}::uuid, ${day}::date, 1, now(), now())
      ON CONFLICT (user_id, usage_date) DO UPDATE
        SET comment_count = ai_weekly_comment_usage.comment_count + 1, updated_at = now()
        WHERE ai_weekly_comment_usage.comment_count < ${dailyLimit}
      RETURNING comment_count`;
    return rows.length > 0 ? Number(rows[0].comment_count) : null;
  }

  /** How many comments the user got on `day`. Changes nothing. */
  async countUsed(userId: string, day: string): Promise<number> {
    const rows = await this.prisma.$queryRaw<{ comment_count: number }[]>`
      SELECT comment_count FROM ai_weekly_comment_usage
      WHERE user_id = ${userId}::uuid AND usage_date = ${day}::date`;
    return rows.length > 0 ? Number(rows[0].comment_count) : 0;
  }

  /** Gives a reserved comment back when the user got none. */
  async release(userId: string, day: string): Promise<void> {
    await this.prisma.$executeRaw`
      UPDATE ai_weekly_comment_usage
      SET comment_count = comment_count - 1, updated_at = now()
      WHERE user_id = ${userId}::uuid AND usage_date = ${day}::date AND comment_count > 0`;
  }
}
