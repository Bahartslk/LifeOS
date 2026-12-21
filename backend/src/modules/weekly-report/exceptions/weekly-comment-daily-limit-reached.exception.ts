import { HttpException, HttpStatus } from '@nestjs/common';

export const WEEKLY_COMMENT_DAILY_LIMIT_REACHED_CODE = 'WEEKLY_COMMENT_DAILY_LIMIT_REACHED';

/** The user has used all of today's weekly comments. Like the chat limit, `code` tells it apart from the AI provider's own `429`. */
export class WeeklyCommentDailyLimitReachedException extends HttpException {
  constructor(dailyLimit: number) {
    super(
      {
        code: WEEKLY_COMMENT_DAILY_LIMIT_REACHED_CODE,
        message: `Daily limit of ${dailyLimit} weekly report comments reached. Try again tomorrow.`,
      },
      HttpStatus.TOO_MANY_REQUESTS,
    );
  }
}
