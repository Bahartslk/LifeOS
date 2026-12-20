import { ApiProperty } from '@nestjs/swagger';
import { TaskSuggestion } from '../task-suggestion';

/** A task or meeting the assistant prepared; the app saves it with `POST /planner/tasks` after the user approves. */
export class ChatTaskSuggestionDto implements TaskSuggestion {
  @ApiProperty({ enum: ['TASK', 'MEETING'] })
  type!: 'TASK' | 'MEETING';

  @ApiProperty({ maxLength: 200, example: 'Diş randevusu' })
  title!: string;

  @ApiProperty({ example: '2026-12-21', description: "In the user's own time zone." })
  date!: string;

  @ApiProperty({
    type: String,
    nullable: true,
    example: '15:00',
    description: '24-hour "HH:mm"; always set for a meeting.',
  })
  time!: string | null;

  @ApiProperty({
    type: Number,
    nullable: true,
    minimum: 0,
    maximum: 1440,
    description:
      'Minutes before `time`: 0 = at the time (the default when there is a time), null = no reminder.',
  })
  reminderMinutesBefore!: number | null;
}

/** `GET /ai/chat/usage`'s response. */
export class ChatUsageResponseDto {
  @ApiProperty({
    minimum: 0,
    example: 5,
    description: "Chat messages the user can still send today (in the user's own time zone).",
  })
  remainingMessages!: number;

  @ApiProperty({ minimum: 0, example: 5, description: 'Messages allowed per day.' })
  dailyLimit!: number;
}

/** `POST /ai/chat`'s response. */
export class ChatResponseDto {
  @ApiProperty({
    description:
      "The assistant's reply, in Turkish. A suggestion only; nothing was created or changed.",
  })
  reply!: string;

  @ApiProperty({
    minimum: 0,
    description: "Chat messages the user can still send today (in the user's own time zone).",
  })
  remainingMessages!: number;

  @ApiProperty({
    type: ChatTaskSuggestionDto,
    nullable: true,
    description:
      'A task or meeting to offer for approval; null unless the user asked to add one and the request had `suggestions=true`.',
  })
  suggestion!: ChatTaskSuggestionDto | null;
}
