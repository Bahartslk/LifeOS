import {
  Body,
  Controller,
  Get,
  HttpCode,
  HttpStatus,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import {
  ApiBadRequestResponse,
  ApiBearerAuth,
  ApiOkResponse,
  ApiOperation,
  ApiQuery,
  ApiResponse,
  ApiTags,
} from '@nestjs/swagger';
import { CurrentUser } from '../../common/decorators/current-user.decorator';
import { JwtAuthGuard } from '../../common/guards/jwt-auth.guard';
import { JwtPayload } from '../../common/strategies/jwt.strategy';
import { ApiAiProviderErrorResponses } from '../ai/swagger/ai-provider-error-responses.decorator';
import { AssistantChatService } from './assistant-chat.service';
import { ChatRequestDto } from './dto/chat-request.dto';
import { ChatResponseDto, ChatUsageResponseDto } from './dto/chat-response.dto';
import { CHAT_DAILY_LIMIT_REACHED_CODE } from './exceptions/chat-daily-limit-reached.exception';

/** Short, stateless chat with the LifeOS assistant (docs/09-ai-features.md#ai-chat). */
@ApiTags('ai')
@ApiBearerAuth()
@UseGuards(JwtAuthGuard)
@Controller('ai/chat')
export class AssistantChatController {
  constructor(private readonly assistantChatService: AssistantChatService) {}

  @Get('usage')
  @ApiOperation({
    summary: 'How many chat messages the caller has left today. Uses none of them; no AI call.',
  })
  @ApiOkResponse({ type: ChatUsageResponseDto })
  getUsage(@CurrentUser() user: JwtPayload): Promise<ChatUsageResponseDto> {
    return this.assistantChatService.getUsage(user.sub);
  }

  @Post()
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary:
      "Send one chat message; the assistant answers in Turkish using the caller's Planner and Travel data. Suggestions only, nothing is stored or changed: a prepared task or meeting (`suggestion`) or change to a task (`taskAction`) is applied by the app after the user approves.",
  })
  @ApiQuery({
    name: 'suggestions',
    required: false,
    enum: ['true'],
    description:
      '`true` when the app can show a suggested task or meeting. Without it (older app versions) `suggestion` is always null and the assistant never mentions one.',
  })
  @ApiQuery({
    name: 'taskActions',
    required: false,
    enum: ['true'],
    description:
      '`true` when the app can also show a change to an existing task (`taskAction`: moving or completing one). Sent together with `suggestions=true`.',
  })
  @ApiOkResponse({ type: ChatResponseDto })
  @ApiBadRequestResponse({
    description: 'Empty message, message over 500 characters, or more than 8 history turns.',
  })
  @ApiResponse({
    status: 429,
    description: `The user's daily chat limit (AI_CHAT_DAILY_LIMIT, default 5) is used up: the error body has \`code: "${CHAT_DAILY_LIMIT_REACHED_CODE}"\`. A 429 without that code means the AI provider's own quota is used up.`,
  })
  @ApiAiProviderErrorResponses()
  sendMessage(
    @CurrentUser() user: JwtPayload,
    @Body() dto: ChatRequestDto,
    @Query('suggestions') suggestions?: string,
    @Query('taskActions') taskActions?: string,
  ): Promise<ChatResponseDto> {
    return this.assistantChatService.sendMessage(
      user.sub,
      dto,
      suggestions === 'true',
      taskActions === 'true',
    );
  }
}
