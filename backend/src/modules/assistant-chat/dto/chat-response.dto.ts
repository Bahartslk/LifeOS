import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { TaskAction } from '../task-action';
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

/**
 * A change to one of the user's open tasks, prepared by the assistant. After
 * the user approves, the app applies it with `PATCH /planner/tasks/:id`
 * (only the new date and time) or `PATCH /planner/tasks/:id/complete`.
 */
export class ChatTaskActionDto implements TaskAction {
  @ApiProperty({ enum: ['RESCHEDULE', 'COMPLETE'] })
  type!: 'RESCHEDULE' | 'COMPLETE';

  @ApiProperty({ format: 'uuid' })
  taskId!: string;

  @ApiProperty({ example: 'Diş randevusu' })
  title!: string;

  @ApiProperty({ example: '2026-12-21' })
  currentDate!: string;

  @ApiProperty({ type: String, nullable: true, example: '15:00' })
  currentTime!: string | null;

  @ApiProperty({
    type: Number,
    nullable: true,
    description: "The task's reminder, which a new date or time keeps; null = none.",
  })
  reminderMinutesBefore!: number | null;

  @ApiProperty({
    type: String,
    nullable: true,
    example: '2026-12-22',
    description: 'null = the date stays. For `RESCHEDULE` at least one of the two is set.',
  })
  newDate!: string | null;

  @ApiProperty({
    type: String,
    nullable: true,
    example: null,
    description: 'null = the time stays.',
  })
  newTime!: string | null;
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

  @ApiPropertyOptional({
    type: ChatTaskActionDto,
    nullable: true,
    description:
      'A change to an open task to offer for approval, never together with `suggestion`. Only present when the request had `taskActions=true`.',
  })
  taskAction?: ChatTaskActionDto | null;
}
