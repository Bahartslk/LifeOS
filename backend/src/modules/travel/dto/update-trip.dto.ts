import { ApiPropertyOptional, OmitType, PartialType } from '@nestjs/swagger';
import { TripStatus } from '@prisma/client';
import { IsBoolean, IsEnum, IsOptional } from 'class-validator';
import { CreateTripDto } from './create-trip.dto';

/** Every `CreateTripDto` field, optional (PATCH semantics) — via `PartialType`, per CLAUDE.md's "avoid duplicated code" rule, except the AI plan and its program, which are only saved together with a new trip. Adds `status`, which `CreateTripDto` deliberately omits (every trip is created `PLANNED`). */
export class UpdateTripDto extends PartialType(
  OmitType(CreateTripDto, ['aiPlan', 'itinerary'] as const),
) {
  @ApiPropertyOptional({ enum: TripStatus })
  @IsOptional()
  @IsEnum(TripStatus)
  status?: TripStatus;

  @ApiPropertyOptional({
    description:
      "When the dates change, the program moves with the start date. If its last days don't fit the new dates the request fails with 409 (`code: TRIP_ITINERARY_OUTSIDE_DATES`) unless this is `true`; then those items are deleted for good.",
  })
  @IsOptional()
  @IsBoolean()
  removeItineraryOutsideDates?: boolean;
}
