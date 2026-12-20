import { BadRequestException, Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { fromDbDate, toDbDate, todayInTimeZone } from '../../../common/utils/date-time.util';
import { AppConfig } from '../../../config/configuration';
import { AiCapabilityService } from '../../ai/capabilities/ai-capability.service';
import { UsersService } from '../../users/users.service';
import {
  TRIP_PLAN_MAX_DAYS,
  TRIP_PLAN_MAX_PACKING_CATEGORIES,
  TRIP_PLAN_MAX_PACKING_ITEMS,
  TRIP_PLAN_MAX_TIPS,
  TRIP_PLAN_PACKING_TEXT_MAX_LENGTH,
  TRIP_PLAN_SUMMARY_MAX_LENGTH,
  TRIP_PLAN_TEXT_MAX_LENGTH,
} from '../constants/trip-plan.constants';
import { TripBudgetPlanDto } from '../dto/trip-ai-plan.dto';
import { TripPlanUsageRepository } from '../repositories/trip-plan-usage.repository';
import {
  buildTripPlanInput,
  tripPlanCapability,
  TripPlanAiResult,
} from './capabilities/trip-plan.capability';
import { TripPlanRequestDto } from './dto/trip-plan-request.dto';
import { TripPlanResponseDto, TripPlanResultDto } from './dto/trip-plan-response.dto';
import { TripPlanDailyLimitReachedException } from './exceptions/trip-plan-daily-limit-reached.exception';

/** Used when a user somehow has no time zone; matches the `users.timezone` default. */
const DEFAULT_TIME_ZONE = 'Europe/Istanbul';
const DAY_MS = 24 * 60 * 60 * 1000;

/**
 * Generates a trip plan preview without saving anything. Works like a chat
 * turn (`AssistantChatService`): one of today's plans is reserved before the
 * AI call and given back if the user gets no plan.
 */
@Injectable()
export class TripPlanService {
  constructor(
    private readonly capabilityService: AiCapabilityService,
    private readonly usersService: UsersService,
    private readonly planUsage: TripPlanUsageRepository,
    private readonly configService: ConfigService<AppConfig, true>,
  ) {}

  async preview(userId: string, request: TripPlanRequestDto): Promise<TripPlanResponseDto> {
    const dayCount = countTripDays(request.startDate, request.endDate);

    const dailyLimit = this.configService.get('ai.tripPlanDailyLimit', { infer: true });
    const user = await this.usersService.findById(userId);
    const today = todayInTimeZone(user?.timezone || DEFAULT_TIME_ZONE);

    const used = await this.planUsage.reserve(userId, today, dailyLimit);
    if (used === null) {
      throw new TripPlanDailyLimitReachedException(dailyLimit);
    }

    try {
      const response = await this.capabilityService.run(
        tripPlanCapability(dayCount),
        userId,
        undefined,
        buildTripPlanInput(request, dayCount),
      );
      return {
        ...response,
        result: toTripPlan(response.result, request),
        remainingPlans: Math.max(dailyLimit - used, 0),
      };
    } catch (error) {
      await this.planUsage.release(userId, today);
      throw error;
    }
  }
}

/** The trip's length in days, both ends included; 400 for a date that doesn't exist or a range the planner can't cover. */
function countTripDays(startDate: string, endDate: string): number {
  const start = parseCalendarDate(startDate, 'startDate');
  const end = parseCalendarDate(endDate, 'endDate');
  const dayCount = Math.round((end.getTime() - start.getTime()) / DAY_MS) + 1;
  if (dayCount < 1) {
    throw new BadRequestException('endDate must not be before startDate.');
  }
  if (dayCount > TRIP_PLAN_MAX_DAYS) {
    throw new BadRequestException(`A trip plan covers at most ${TRIP_PLAN_MAX_DAYS} days.`);
  }
  return dayCount;
}

function parseCalendarDate(value: string, field: string): Date {
  const date = toDbDate(value);
  // "2027-02-31" matches the pattern but rolls over to March (or is invalid).
  if (Number.isNaN(date.getTime()) || fromDbDate(date) !== value) {
    throw new BadRequestException(`${field} is not a real date.`);
  }
  return date;
}

/**
 * The AI's answer as the API's plan: dates come from the trip itself rather
 * than from the model, and lengths are trimmed to what the save endpoint
 * accepts.
 */
function toTripPlan(plan: TripPlanAiResult, request: TripPlanRequestDto): TripPlanResultDto {
  const start = toDbDate(request.startDate).getTime();
  const shortText = (value: string) => shorten(value, TRIP_PLAN_TEXT_MAX_LENGTH);
  return {
    summary: shorten(plan.summary, TRIP_PLAN_SUMMARY_MAX_LENGTH),
    days: [...plan.days]
      .sort((a, b) => a.day - b.day)
      .map(({ day, morning, afternoon, evening }) => ({
        day,
        date: fromDbDate(new Date(start + (day - 1) * DAY_MS)),
        morning: shortText(morning),
        afternoon: shortText(afternoon),
        evening: shortText(evening),
      })),
    tips: plan.tips.slice(0, TRIP_PLAN_MAX_TIPS).map(shortText),
    budget: splitBudget(plan.budget, request),
    packing: plan.packing.slice(0, TRIP_PLAN_MAX_PACKING_CATEGORIES).map(({ category, items }) => ({
      category: shorten(category, TRIP_PLAN_PACKING_TEXT_MAX_LENGTH),
      items: items
        .slice(0, TRIP_PLAN_MAX_PACKING_ITEMS)
        .map((item) => shorten(item, TRIP_PLAN_PACKING_TEXT_MAX_LENGTH)),
    })),
  };
}

/**
 * Makes the split add up to exactly the user's budget, whatever the model's
 * arithmetic: the parts are scaled proportionally and the rounding difference
 * goes to `miscellaneous`.
 */
function splitBudget(
  split: TripPlanAiResult['budget'],
  request: TripPlanRequestDto,
): TripBudgetPlanDto {
  const total = request.budgetAmount;
  const sum =
    split.accommodation +
    split.transportation +
    split.food +
    split.activities +
    split.miscellaneous;
  const scale = (amount: number) => Math.floor((amount * total) / sum);
  const accommodation = scale(split.accommodation);
  const transportation = scale(split.transportation);
  const food = scale(split.food);
  const activities = scale(split.activities);
  const note = split.note?.trim();
  return {
    currency: request.currency,
    total,
    accommodation,
    transportation,
    food,
    activities,
    miscellaneous: total - accommodation - transportation - food - activities,
    note: note ? shorten(note, TRIP_PLAN_TEXT_MAX_LENGTH) : null,
  };
}

/** Cuts an overlong text at a word boundary; the prompt asks for far shorter texts, so this is rare. */
function shorten(value: string, maxLength: number): string {
  const text = value.trim();
  if (text.length <= maxLength) return text;
  const cut = text.slice(0, maxLength - 1);
  const lastSpace = cut.lastIndexOf(' ');
  return `${(lastSpace > 0 ? cut.slice(0, lastSpace) : cut).trimEnd()}…`;
}
