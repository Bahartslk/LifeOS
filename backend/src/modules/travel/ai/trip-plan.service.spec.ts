import { BadRequestException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { TripCategory } from '@prisma/client';
import { plainToInstance } from 'class-transformer';
import { validate } from 'class-validator';
import { AppConfig } from '../../../config/configuration';
import { AiCapabilityService } from '../../ai/capabilities/ai-capability.service';
import { ProviderRateLimitException } from '../../ai/exceptions/ai.exceptions';
import { UsersService } from '../../users/users.service';
import { TripAiPlanDto } from '../dto/trip-ai-plan.dto';
import { TripPlanUsageRepository } from '../repositories/trip-plan-usage.repository';
import { TripPlanAiResult } from './capabilities/trip-plan.capability';
import { TripPlanRequestDto } from './dto/trip-plan-request.dto';
import {
  TRIP_PLAN_DAILY_LIMIT_REACHED_CODE,
  TripPlanDailyLimitReachedException,
} from './exceptions/trip-plan-daily-limit-reached.exception';
import { TripPlanService } from './trip-plan.service';

const DAILY_LIMIT = 3;

const REQUEST: TripPlanRequestDto = {
  destination: 'Kyoto',
  country: 'Japonya',
  startDate: '2027-02-27',
  endDate: '2027-03-01',
  category: TripCategory.RELAX,
  budgetAmount: 60000,
  currency: 'TRY',
  companions: 'COUPLE',
  transportation: 'FLIGHT',
  accommodation: 'HOTEL',
  notes: 'Az yürümek istiyorum.',
};

const day = (number: number, date: string | null = null) => ({
  day: number,
  date,
  morning: `Sabah ${number}`,
  afternoon: `Öğleden sonra ${number}`,
  evening: `Akşam ${number}`,
});

const AI_PLAN: TripPlanAiResult = {
  summary: 'Tapınaklar ve sakin sokaklar seni bekliyor.',
  days: [day(1), day(2), day(3)],
  tips: ['Yanına nakit al.'],
  budget: {
    accommodation: 24000,
    transportation: 18000,
    food: 9000,
    activities: 6000,
    miscellaneous: 3000,
    note: null,
  },
  packing: [{ category: 'Belgeler', items: ['Pasaport'] }],
};

function makeService(
  options: { used?: number | null; timezone?: string | null; plan?: TripPlanAiResult } = {},
) {
  const run = jest.fn().mockResolvedValue({
    provider: 'gemini',
    model: 'gemini-3.5-flash',
    result: options.plan ?? AI_PLAN,
    usage: { inputTokens: 1, outputTokens: 1, totalTokens: 2 },
    latencyMs: 10,
  });
  const reserve = jest.fn().mockResolvedValue(options.used === undefined ? 1 : options.used);
  const release = jest.fn().mockResolvedValue(undefined);
  const findById = jest
    .fn()
    .mockResolvedValue(
      options.timezone === null
        ? null
        : { id: 'user-1', timezone: options.timezone ?? 'Europe/Istanbul' },
    );
  const service = new TripPlanService(
    { run } as unknown as AiCapabilityService,
    { findById } as unknown as UsersService,
    { reserve, release } as unknown as TripPlanUsageRepository,
    { get: () => DAILY_LIMIT } as unknown as ConfigService<AppConfig, true>,
  );
  return { service, run, reserve, release };
}

describe('TripPlanService', () => {
  afterEach(() => jest.useRealTimers());

  it('returns the whole plan from one AI call, with the plans left today', async () => {
    const { service, run, reserve } = makeService({ used: 2 });

    const response = await service.preview('user-1', REQUEST);

    expect(run).toHaveBeenCalledTimes(1);
    const [definition, userId, notes, input] = run.mock.calls[0];
    expect(definition.id).toBe('travel-trip-plan');
    expect(definition.basePrompt).toContain('It lasts 3 day(s)');
    expect(userId).toBe('user-1');
    expect(notes).toBeUndefined();
    expect(input).toContain('Destination: Kyoto, Japonya');
    expect(reserve).toHaveBeenCalledWith(
      'user-1',
      expect.stringMatching(/^\d{4}-\d{2}-\d{2}$/),
      DAILY_LIMIT,
    );
    expect(response.remainingPlans).toBe(1);
    expect(response.result.summary).toBe(AI_PLAN.summary);
    expect(response.result.tips).toEqual(AI_PLAN.tips);
    expect(response.result.packing).toEqual(AI_PLAN.packing);
    expect(response.result.budget).toEqual({ ...AI_PLAN.budget, currency: 'TRY', total: 60000 });
  });

  it("orders the days and dates them from the trip, ignoring the model's dates", async () => {
    const { service } = makeService({
      plan: { ...AI_PLAN, days: [day(3, '2020-01-01'), day(1), day(2)] },
    });

    const { result } = await service.preview('user-1', REQUEST);

    expect(result.days.map((d) => [d.day, d.date, d.morning])).toEqual([
      [1, '2027-02-27', 'Sabah 1'],
      [2, '2027-02-28', 'Sabah 2'],
      [3, '2027-03-01', 'Sabah 3'],
    ]);
  });

  it.each([
    [60000, { accommodation: 50, transportation: 20, food: 15, activities: 10, miscellaneous: 5 }],
    [
      1000,
      { accommodation: 333, transportation: 333, food: 333, activities: 333, miscellaneous: 0 },
    ],
    [1, { accommodation: 1, transportation: 1, food: 1, activities: 1, miscellaneous: 1 }],
  ])("makes the split add up to the user's budget of %d", async (budgetAmount, split) => {
    const { service } = makeService({
      plan: { ...AI_PLAN, budget: { ...split, note: ' Bütçen dar. ' } },
    });

    const { result } = await service.preview('user-1', { ...REQUEST, budgetAmount });

    const { accommodation, transportation, food, activities, miscellaneous } = result.budget;
    const parts = [accommodation, transportation, food, activities, miscellaneous];
    expect(parts.reduce((sum, part) => sum + part, 0)).toBe(budgetAmount);
    expect(parts.every((part) => Number.isInteger(part) && part >= 0)).toBe(true);
    expect(result.budget.note).toBe('Bütçen dar.');
  });

  it('trims an overlong answer to what the save endpoint accepts', async () => {
    const long = 'kelime '.repeat(400);
    const { service } = makeService({
      plan: {
        ...AI_PLAN,
        summary: long,
        days: [{ ...day(1), morning: long }, day(2), day(3)],
        tips: Array(20).fill(long),
        budget: { ...AI_PLAN.budget, note: long },
        packing: Array(20).fill({ category: long, items: Array(40).fill(long) }),
      },
    });

    const { result } = await service.preview('user-1', REQUEST);

    expect(result.days[0].morning.length).toBeLessThanOrEqual(300);
    expect(result.days[0].morning.endsWith('kelime…')).toBe(true);
    expect(await validate(plainToInstance(TripAiPlanDto, result))).toEqual([]);
  });

  it.each([
    ['an end before the start', { startDate: '2027-04-10', endDate: '2027-04-09' }],
    ['15 days', { startDate: '2027-04-01', endDate: '2027-04-15' }],
    ['a date that does not exist', { startDate: '2027-02-31', endDate: '2027-03-02' }],
  ])('rejects %s before counting anything or calling the AI', async (_label, dates) => {
    const { service, run, reserve } = makeService();

    await expect(service.preview('user-1', { ...REQUEST, ...dates })).rejects.toBeInstanceOf(
      BadRequestException,
    );
    expect(reserve).not.toHaveBeenCalled();
    expect(run).not.toHaveBeenCalled();
  });

  it('accepts one day and fourteen days', async () => {
    const { service, run } = makeService();

    await service.preview('user-1', { ...REQUEST, endDate: REQUEST.startDate });
    await service.preview('user-1', {
      ...REQUEST,
      startDate: '2027-04-01',
      endDate: '2027-04-14',
    });

    expect(run.mock.calls[0][0].basePrompt).toContain('It lasts 1 day(s)');
    expect(run.mock.calls[1][0].basePrompt).toContain('It lasts 14 day(s)');
  });

  it('rejects with TRIP_PLAN_DAILY_LIMIT_REACHED (429) and calls no AI once the limit is used up', async () => {
    const { service, run, release } = makeService({ used: null });

    const error = await service.preview('user-1', REQUEST).catch((e) => e);

    expect(error).toBeInstanceOf(TripPlanDailyLimitReachedException);
    expect(error.getStatus()).toBe(429);
    expect(error.getResponse()).toEqual(
      expect.objectContaining({ code: TRIP_PLAN_DAILY_LIMIT_REACHED_CODE }),
    );
    expect(run).not.toHaveBeenCalled();
    expect(release).not.toHaveBeenCalled();
  });

  it('gives the plan back when the AI call fails, and rethrows', async () => {
    const { service, run, reserve, release } = makeService();
    run.mockRejectedValue(new ProviderRateLimitException('gemini'));

    await expect(service.preview('user-1', REQUEST)).rejects.toBeInstanceOf(
      ProviderRateLimitException,
    );
    expect(release).toHaveBeenCalledWith('user-1', reserve.mock.calls[0][1]);
  });

  it.each([
    ['Europe/Istanbul', '2026-12-21'],
    ['America/New_York', '2026-12-20'],
    [null, '2026-12-21'],
  ])("counts the day in the user's own time zone (%s)", async (timezone, expectedDay) => {
    // 22:30 UTC on 20 December is already 21 December in Istanbul (UTC+3).
    jest.useFakeTimers({ now: new Date('2026-12-20T22:30:00Z'), doNotFake: ['nextTick'] });
    const { service, reserve } = makeService({ timezone });

    await service.preview('user-1', REQUEST);

    expect(reserve.mock.calls[0][1]).toBe(expectedDay);
  });
});
