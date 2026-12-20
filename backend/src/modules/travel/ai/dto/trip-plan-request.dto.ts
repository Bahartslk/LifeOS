import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { TripCategory } from '@prisma/client';
import { Transform } from 'class-transformer';
import {
  IsEnum,
  IsIn,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsString,
  Matches,
  Max,
  MaxLength,
  Min,
} from 'class-validator';
import { DATE_PATTERN } from '../../../../common/utils/date-time.util';
import {
  TRIP_PLAN_CURRENCIES,
  TRIP_PLAN_MAX_BUDGET,
  TRIP_PLAN_MAX_DAYS,
  TripPlanCurrency,
} from '../../constants/trip-plan.constants';

/** The mobile form's "Kimlerle Gidiyorsun?" choices. */
export const TRIP_COMPANIONS = ['SOLO', 'COUPLE', 'FAMILY', 'FRIENDS'] as const;
/** The mobile form's transportation choices. */
export const TRIP_TRANSPORTATIONS = ['FLIGHT', 'TRAIN', 'CAR', 'ANY'] as const;
/** The mobile form's accommodation preference choices. */
export const TRIP_ACCOMMODATIONS = ['HOTEL', 'RESORT', 'BOUTIQUE', 'HOSTEL'] as const;

export const TRIP_PLAN_NOTES_MAX_LENGTH = 500;

const trim = ({ value }: { value: unknown }) => (typeof value === 'string' ? value.trim() : value);

/** `POST /travel/ai/trips/preview`'s body: the "AI Seyahat Planlayıcı" form. */
export class TripPlanRequestDto {
  @ApiProperty({ example: 'Kyoto', maxLength: 100 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  destination!: string;

  @ApiProperty({ example: 'Japonya', maxLength: 100 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  country!: string;

  @ApiProperty({ example: '2027-04-10', description: 'Date-only, "YYYY-MM-DD".' })
  @Matches(DATE_PATTERN, { message: 'startDate must be in "YYYY-MM-DD" format.' })
  startDate!: string;

  @ApiProperty({
    example: '2027-04-14',
    description: `Date-only, "YYYY-MM-DD". Not before startDate; at most ${TRIP_PLAN_MAX_DAYS} days in total.`,
  })
  @Matches(DATE_PATTERN, { message: 'endDate must be in "YYYY-MM-DD" format.' })
  endDate!: string;

  @ApiProperty({ enum: TripCategory })
  @IsEnum(TripCategory)
  category!: TripCategory;

  @ApiProperty({ example: 60000, minimum: 1, maximum: TRIP_PLAN_MAX_BUDGET })
  @IsInt()
  @Min(1)
  @Max(TRIP_PLAN_MAX_BUDGET)
  budgetAmount!: number;

  @ApiProperty({ enum: TRIP_PLAN_CURRENCIES })
  @IsIn(TRIP_PLAN_CURRENCIES)
  currency!: TripPlanCurrency;

  @ApiProperty({ enum: TRIP_COMPANIONS })
  @IsIn(TRIP_COMPANIONS)
  companions!: (typeof TRIP_COMPANIONS)[number];

  @ApiProperty({ enum: TRIP_TRANSPORTATIONS })
  @IsIn(TRIP_TRANSPORTATIONS)
  transportation!: (typeof TRIP_TRANSPORTATIONS)[number];

  @ApiProperty({ enum: TRIP_ACCOMMODATIONS })
  @IsIn(TRIP_ACCOMMODATIONS)
  accommodation!: (typeof TRIP_ACCOMMODATIONS)[number];

  @ApiPropertyOptional({ maxLength: TRIP_PLAN_NOTES_MAX_LENGTH })
  @Transform(trim)
  @IsOptional()
  @IsString()
  @MaxLength(TRIP_PLAN_NOTES_MAX_LENGTH)
  notes?: string;
}
