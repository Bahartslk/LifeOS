import { Injectable } from '@nestjs/common';
import { PrismaService } from '../../../prisma/prisma.service';

/**
 * The per-user daily trip plan counter (`ai_trip_plan_usage`), with the same
 * single-statement writes as `ChatUsageRepository`, so concurrent requests
 * can never push a user past the limit.
 */
@Injectable()
export class TripPlanUsageRepository {
  constructor(private readonly prisma: PrismaService) {}

  /** Takes one plan from the allowance for `day` ("YYYY-MM-DD"). Returns the plans now used, or `null` when the limit was already reached. */
  async reserve(userId: string, day: string, dailyLimit: number): Promise<number | null> {
    const rows = await this.prisma.$queryRaw<{ plan_count: number }[]>`
      INSERT INTO ai_trip_plan_usage (id, user_id, usage_date, plan_count, created_at, updated_at)
      VALUES (gen_random_uuid(), ${userId}::uuid, ${day}::date, 1, now(), now())
      ON CONFLICT (user_id, usage_date) DO UPDATE
        SET plan_count = ai_trip_plan_usage.plan_count + 1, updated_at = now()
        WHERE ai_trip_plan_usage.plan_count < ${dailyLimit}
      RETURNING plan_count`;
    return rows.length > 0 ? Number(rows[0].plan_count) : null;
  }

  /** Gives a reserved plan back when the user got none. */
  async release(userId: string, day: string): Promise<void> {
    await this.prisma.$executeRaw`
      UPDATE ai_trip_plan_usage
      SET plan_count = plan_count - 1, updated_at = now()
      WHERE user_id = ${userId}::uuid AND usage_date = ${day}::date AND plan_count > 0`;
  }
}
