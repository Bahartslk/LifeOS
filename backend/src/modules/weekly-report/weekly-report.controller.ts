import { Controller, Get, HttpCode, HttpStatus, Post, UseGuards } from '@nestjs/common';
import {
  ApiBearerAuth,
  ApiOkResponse,
  ApiOperation,
  ApiResponse,
  ApiTags,
  ApiUnauthorizedResponse,
} from '@nestjs/swagger';
import { CurrentUser } from '../../common/decorators/current-user.decorator';
import { JwtAuthGuard } from '../../common/guards/jwt-auth.guard';
import { JwtPayload } from '../../common/strategies/jwt.strategy';
import { ApiAiProviderErrorResponses } from '../ai/swagger/ai-provider-error-responses.decorator';
import { WeeklyCommentResponseDto } from './dto/weekly-comment-response.dto';
import { WeeklyReportResponseDto } from './dto/weekly-report-response.dto';
import { WEEKLY_COMMENT_DAILY_LIMIT_REACHED_CODE } from './exceptions/weekly-comment-daily-limit-reached.exception';
import { WeeklyReportService } from './weekly-report.service';

/** Neither route takes any input: the user comes from the token and the days from their time zone. */
@ApiTags('reports')
@ApiBearerAuth()
@ApiUnauthorizedResponse({ description: 'Missing or invalid access token.' })
@UseGuards(JwtAuthGuard)
@Controller('reports/weekly')
export class WeeklyReportController {
  constructor(private readonly weeklyReportService: WeeklyReportService) {}

  @Get()
  @ApiOperation({
    summary:
      "The caller's last 7 days (today included, in their own time zone), counted from their tasks. No AI call.",
  })
  @ApiOkResponse({ type: WeeklyReportResponseDto })
  getReport(@CurrentUser() user: JwtPayload): Promise<WeeklyReportResponseDto> {
    return this.weeklyReportService.getReport(user.sub);
  }

  @Post('comment')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary:
      'A short AI comment and one suggestion, based only on the numbers of the weekly report. Without enough data both are null, no AI is called and nothing is used up.',
  })
  @ApiOkResponse({ type: WeeklyCommentResponseDto })
  @ApiResponse({
    status: 429,
    description: `The user's daily comment limit (AI_WEEKLY_COMMENT_DAILY_LIMIT, default 3) is used up: the error body has \`code: "${WEEKLY_COMMENT_DAILY_LIMIT_REACHED_CODE}"\`. A 429 without that code means the AI provider's own quota is used up.`,
  })
  @ApiAiProviderErrorResponses()
  getComment(@CurrentUser() user: JwtPayload): Promise<WeeklyCommentResponseDto> {
    return this.weeklyReportService.getComment(user.sub);
  }
}
