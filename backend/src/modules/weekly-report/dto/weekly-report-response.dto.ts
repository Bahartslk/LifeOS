import { ApiProperty } from '@nestjs/swagger';
import { TaskCategory } from '@prisma/client';

export class WeeklyReportDayDto {
  @ApiProperty({ example: '2026-12-21', description: "A day in the user's own time zone." })
  date!: string;

  @ApiProperty({ example: 3 })
  completedCount!: number;
}

export class WeeklyReportCategoryDto {
  @ApiProperty({ enum: TaskCategory })
  category!: TaskCategory;

  @ApiProperty({ example: 2 })
  completedCount!: number;
}

export class WeeklyReportResponseDto {
  @ApiProperty({
    type: [WeeklyReportDayDto],
    description: 'Exactly 7 days, oldest first, today last; days without a finished task are 0.',
  })
  days!: WeeklyReportDayDto[];

  @ApiProperty({ example: 9, description: 'Tasks finished in these 7 days.' })
  completedCount!: number;

  @ApiProperty({
    example: 2,
    description: '`completedCount` minus the tasks finished in the 7 days before; can be negative.',
  })
  completedDifference!: number;

  @ApiProperty({ example: 8, description: 'Tasks whose due date is in these 7 days.' })
  dueCount!: number;

  @ApiProperty({ example: 6, description: 'Of `dueCount`, the finished ones.' })
  dueCompletedCount!: number;

  @ApiProperty({
    example: 1,
    description:
      'Of `dueCount`, the unfinished ones due before today. A task due today is never overdue.',
  })
  dueOverdueCount!: number;

  @ApiProperty({
    type: [WeeklyReportCategoryDto],
    description: 'The finished tasks by category, most first; categories without one are left out.',
  })
  categories!: WeeklyReportCategoryDto[];

  @ApiProperty({
    description: 'Whether there is enough data for `POST /reports/weekly/comment` to ask the AI.',
  })
  canComment!: boolean;
}
