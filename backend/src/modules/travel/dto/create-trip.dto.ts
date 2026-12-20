import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { DayPeriod, TripCategory } from '@prisma/client';
import { Type } from 'class-transformer';
import {
  ArrayMaxSize,
  IsArray,
  IsEnum,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUrl,
  Matches,
  MaxLength,
  ValidateNested,
} from 'class-validator';
import { DATE_PATTERN } from '../../../common/utils/date-time.util';
import {
  DAY_PERIODS_PER_DAY,
  TRIP_PLAN_MAX_DAYS,
  TRIP_PLAN_TEXT_MAX_LENGTH,
} from '../constants/trip-plan.constants';
import { TripAiPlanDto } from './trip-ai-plan.dto';

/** One morning/afternoon/evening suggestion of the program saved with a new trip. */
export class TripItineraryEntryDto {
  @ApiProperty({ example: '2026-09-10', description: 'Date-only, within the trip.' })
  @Matches(DATE_PATTERN, { message: 'date must be in "YYYY-MM-DD" format.' })
  date!: string;

  @ApiProperty({ enum: DayPeriod })
  @IsEnum(DayPeriod)
  period!: DayPeriod;

  @ApiProperty({ maxLength: TRIP_PLAN_TEXT_MAX_LENGTH })
  @IsString()
  @IsNotEmpty()
  @MaxLength(TRIP_PLAN_TEXT_MAX_LENGTH)
  text!: string;
}

export class CreateTripDto {
  @ApiProperty({ example: 'Kapadokya Seyahati', maxLength: 200 })
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title!: string;

  @ApiPropertyOptional({ maxLength: 2000 })
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  description?: string;

  @ApiProperty({ example: 'Cappadocia', maxLength: 100 })
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  destination!: string;

  @ApiProperty({ example: 'Turkey', maxLength: 100 })
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  country!: string;

  @ApiProperty({ example: '2026-09-10', description: 'Date-only, "YYYY-MM-DD".' })
  @Matches(DATE_PATTERN, { message: 'startDate must be in "YYYY-MM-DD" format.' })
  startDate!: string;

  @ApiProperty({
    example: '2026-09-14',
    description: 'Date-only, "YYYY-MM-DD". Must not be before startDate.',
  })
  @Matches(DATE_PATTERN, { message: 'endDate must be in "YYYY-MM-DD" format.' })
  endDate!: string;

  // No `status`: every trip is created `PLANNED` — see `TravelService.createTrip`.

  @ApiPropertyOptional({ enum: TripCategory, description: 'Defaults to RELAX when omitted.' })
  @IsOptional()
  @IsEnum(TripCategory)
  category?: TripCategory;

  @ApiPropertyOptional({
    deprecated: true,
    description: 'Only sent by older app versions (an invented forecast); do not use.',
  })
  @IsOptional()
  @IsInt()
  weatherTemperatureCelsius?: number;

  @ApiPropertyOptional({
    deprecated: true,
    description: 'Only sent by older app versions (an invented forecast); do not use.',
  })
  @IsOptional()
  @IsInt()
  windSpeedKmh?: number;

  @ApiPropertyOptional({ description: 'External image URL — no upload/storage exists yet.' })
  @IsOptional()
  @IsUrl()
  coverImageUrl?: string;

  @ApiPropertyOptional({
    type: TripAiPlanDto,
    description: 'The rest of an accepted AI plan (POST /travel/ai/trips/preview).',
  })
  @IsOptional()
  @ValidateNested()
  @Type(() => TripAiPlanDto)
  aiPlan?: TripAiPlanDto;

  @ApiPropertyOptional({
    type: [TripItineraryEntryDto],
    description:
      'The program, in order. Saved atomically with the trip as ACTIVITY itinerary items.',
  })
  @IsOptional()
  @IsArray()
  @ArrayMaxSize(TRIP_PLAN_MAX_DAYS * DAY_PERIODS_PER_DAY)
  @ValidateNested({ each: true })
  @Type(() => TripItineraryEntryDto)
  itinerary?: TripItineraryEntryDto[];
}
