import { applyDecorators } from '@nestjs/common';
import { ApiProperty } from '@nestjs/swagger';
import { Type } from 'class-transformer';
import {
  ArrayMaxSize,
  IsArray,
  IsDefined,
  IsIn,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsString,
  Max,
  MaxLength,
  Min,
  ValidateNested,
} from 'class-validator';
import {
  TRIP_PLAN_CURRENCIES,
  TRIP_PLAN_MAX_BUDGET,
  TRIP_PLAN_MAX_PACKING_CATEGORIES,
  TRIP_PLAN_MAX_PACKING_ITEMS,
  TRIP_PLAN_MAX_TIPS,
  TRIP_PLAN_PACKING_TEXT_MAX_LENGTH,
  TRIP_PLAN_SUMMARY_MAX_LENGTH,
  TRIP_PLAN_TEXT_MAX_LENGTH,
  TripPlanCurrency,
} from '../constants/trip-plan.constants';

/** A whole, non-negative amount of money. */
const IsAmount = () => applyDecorators(IsInt(), Min(0), Max(TRIP_PLAN_MAX_BUDGET));

/** How the user's own budget could be split: a suggestion, not prices. The five parts add up to `total`. */
export class TripBudgetPlanDto {
  @ApiProperty({ enum: TRIP_PLAN_CURRENCIES })
  @IsIn(TRIP_PLAN_CURRENCIES)
  currency!: TripPlanCurrency;

  @ApiProperty({ description: 'The budget the user entered.' })
  @IsAmount()
  total!: number;

  @ApiProperty()
  @IsAmount()
  accommodation!: number;

  @ApiProperty()
  @IsAmount()
  transportation!: number;

  @ApiProperty()
  @IsAmount()
  food!: number;

  @ApiProperty()
  @IsAmount()
  activities!: number;

  @ApiProperty()
  @IsAmount()
  miscellaneous!: number;

  @ApiProperty({
    nullable: true,
    type: String,
    maxLength: TRIP_PLAN_TEXT_MAX_LENGTH,
    description: 'E.g. a warning that the budget looks tight for this trip.',
  })
  @IsOptional()
  @IsString()
  @MaxLength(TRIP_PLAN_TEXT_MAX_LENGTH)
  note!: string | null;
}

export class TripPackingCategoryDto {
  @ApiProperty({ example: 'Belgeler', maxLength: TRIP_PLAN_PACKING_TEXT_MAX_LENGTH })
  @IsString()
  @IsNotEmpty()
  @MaxLength(TRIP_PLAN_PACKING_TEXT_MAX_LENGTH)
  category!: string;

  @ApiProperty({ type: [String], maxItems: TRIP_PLAN_MAX_PACKING_ITEMS })
  @IsArray()
  @ArrayMaxSize(TRIP_PLAN_MAX_PACKING_ITEMS)
  @IsString({ each: true })
  @IsNotEmpty({ each: true })
  @MaxLength(TRIP_PLAN_PACKING_TEXT_MAX_LENGTH, { each: true })
  items!: string[];
}

/** An AI plan without its day-by-day program, which is saved as itinerary items. */
export class TripAiPlanDto {
  @ApiProperty({ maxLength: TRIP_PLAN_SUMMARY_MAX_LENGTH })
  @IsString()
  @IsNotEmpty()
  @MaxLength(TRIP_PLAN_SUMMARY_MAX_LENGTH)
  summary!: string;

  @ApiProperty({ type: [String], maxItems: TRIP_PLAN_MAX_TIPS })
  @IsArray()
  @ArrayMaxSize(TRIP_PLAN_MAX_TIPS)
  @IsString({ each: true })
  @IsNotEmpty({ each: true })
  @MaxLength(TRIP_PLAN_TEXT_MAX_LENGTH, { each: true })
  tips!: string[];

  @ApiProperty({ type: TripBudgetPlanDto })
  @IsDefined()
  @ValidateNested()
  @Type(() => TripBudgetPlanDto)
  budget!: TripBudgetPlanDto;

  @ApiProperty({ type: [TripPackingCategoryDto], maxItems: TRIP_PLAN_MAX_PACKING_CATEGORIES })
  @IsArray()
  @ArrayMaxSize(TRIP_PLAN_MAX_PACKING_CATEGORIES)
  @ValidateNested({ each: true })
  @Type(() => TripPackingCategoryDto)
  packing!: TripPackingCategoryDto[];
}
