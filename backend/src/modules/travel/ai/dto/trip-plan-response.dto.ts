import { ApiProperty } from '@nestjs/swagger';
import { AiCapabilityEnvelopeDto } from '../../../ai/dto/ai-capability-envelope.dto';
import { TripAiPlanDto } from '../../dto/trip-ai-plan.dto';

export class TripPlanDayDto {
  @ApiProperty({ minimum: 1 })
  day!: number;

  @ApiProperty({ example: '2027-04-10' })
  date!: string;

  @ApiProperty()
  morning!: string;

  @ApiProperty()
  afternoon!: string;

  @ApiProperty()
  evening!: string;
}

export class TripPlanResultDto extends TripAiPlanDto {
  @ApiProperty({ type: [TripPlanDayDto], description: 'Every day of the trip, in order.' })
  days!: TripPlanDayDto[];
}

/** `POST /travel/ai/trips/preview`'s response: a suggestion in Turkish, never persisted by this endpoint. */
export class TripPlanResponseDto extends AiCapabilityEnvelopeDto {
  @ApiProperty({ type: TripPlanResultDto })
  result!: TripPlanResultDto;

  @ApiProperty({
    minimum: 0,
    description: "Plans the user can still generate today (in the user's own time zone).",
  })
  remainingPlans!: number;
}
