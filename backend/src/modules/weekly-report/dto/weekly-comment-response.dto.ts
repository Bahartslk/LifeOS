import { ApiProperty } from '@nestjs/swagger';

export class WeeklyCommentResponseDto {
  @ApiProperty({
    type: String,
    nullable: true,
    example: 'Bu hafta 9 görev tamamladın. En verimli günün salıydı.',
    description: 'At most 3 sentences; null when there is not enough data.',
  })
  comment!: string | null;

  @ApiProperty({
    type: String,
    nullable: true,
    example: 'Geciken görevini yarın ilk iş olarak bitirebilirsin.',
    description: 'One suggestion; null when there is not enough data.',
  })
  suggestion!: string | null;

  @ApiProperty({ example: 2, description: 'How many comments the user can still get today.' })
  remainingComments!: number;
}
