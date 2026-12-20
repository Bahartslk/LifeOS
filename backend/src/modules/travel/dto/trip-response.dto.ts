import { ApiProperty } from '@nestjs/swagger';
import { TripCategory, TripStatus } from '@prisma/client';
import { TripAiPlanDto } from './trip-ai-plan.dto';

/** The only shape a `Trip` is ever sent over the API — `userId`/`deletedAt` never leave the repository layer. */
export class TripResponseDto {
  @ApiProperty({ format: 'uuid' })
  id!: string;

  @ApiProperty()
  title!: string;

  @ApiProperty({ nullable: true, type: String })
  description!: string | null;

  @ApiProperty()
  destination!: string;

  @ApiProperty()
  country!: string;

  @ApiProperty({ example: '2026-09-10' })
  startDate!: string;

  @ApiProperty({ example: '2026-09-14' })
  endDate!: string;

  @ApiProperty({ enum: TripStatus })
  status!: TripStatus;

  @ApiProperty({ enum: TripCategory })
  category!: TripCategory;

  @ApiProperty({ nullable: true, type: Number, deprecated: true })
  weatherTemperatureCelsius!: number | null;

  @ApiProperty({ nullable: true, type: Number, deprecated: true })
  windSpeedKmh!: number | null;

  @ApiProperty({ nullable: true, type: String })
  coverImageUrl!: string | null;

  @ApiProperty({
    type: TripAiPlanDto,
    nullable: true,
    description: 'The accepted AI plan beyond the itinerary; null for a trip without one.',
  })
  aiPlan!: TripAiPlanDto | null;

  @ApiProperty()
  createdAt!: Date;

  @ApiProperty()
  updatedAt!: Date;
}
