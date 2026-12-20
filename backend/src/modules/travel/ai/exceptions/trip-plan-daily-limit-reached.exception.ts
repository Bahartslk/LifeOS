import { HttpException, HttpStatus } from '@nestjs/common';

export const TRIP_PLAN_DAILY_LIMIT_REACHED_CODE = 'TRIP_PLAN_DAILY_LIMIT_REACHED';

/** The user has used all of today's trip plans. Like the chat limit, `code` tells it apart from the AI provider's own `429`. */
export class TripPlanDailyLimitReachedException extends HttpException {
  constructor(dailyLimit: number) {
    super(
      {
        code: TRIP_PLAN_DAILY_LIMIT_REACHED_CODE,
        message: `Daily limit of ${dailyLimit} trip plans reached. Try again tomorrow.`,
      },
      HttpStatus.TOO_MANY_REQUESTS,
    );
  }
}
