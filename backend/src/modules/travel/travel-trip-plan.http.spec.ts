import { TripStatus } from '@prisma/client';
import { createHttpTestApp, HttpTestApp, testUser } from '../../../test/support/http-test-app';
import { AiService } from '../ai/service/ai.service';

/**
 * The AI trip planner over real HTTP (real AppModule, validation, guards and
 * error filter; in-memory Prisma): `POST /travel/ai/trips/preview`, then
 * saving the plan with `POST /travel/trips`. Only Gemini itself is replaced.
 */
describe('AI trip planner (HTTP)', () => {
  const user = testUser({ email: 'planner@example.com' });
  let ctx: HttpTestApp;
  let token: string;
  const queryRaw = jest.fn();
  const executeRaw = jest.fn();
  const createTrip = jest.fn();
  let generate: jest.SpyInstance;

  const form = {
    destination: ' Kyoto ',
    country: 'Japonya',
    startDate: '2027-04-10',
    endDate: '2027-04-11',
    category: 'RELAX',
    budgetAmount: 60000,
    currency: 'TRY',
    companions: 'COUPLE',
    transportation: 'FLIGHT',
    accommodation: 'HOTEL',
    notes: 'Vejetaryenim.',
  };
  const day = (number: number) => ({
    day: number,
    date: null,
    morning: 'Tapınakları gez.',
    afternoon: 'Çay iç.',
    evening: 'Gion sokaklarında yürü.',
  });
  const aiAnswer = {
    summary: 'İki günlük sakin bir Kyoto planı.',
    days: [day(1), day(2)],
    tips: ['Yanına nakit al.'],
    budget: {
      accommodation: 40,
      transportation: 30,
      food: 15,
      activities: 10,
      miscellaneous: 5,
      note: null,
    },
    packing: [{ category: 'Belgeler', items: ['Pasaport'] }],
  };

  beforeAll(async () => {
    ctx = await createHttpTestApp([user]);
    Object.assign(ctx.prisma, { $queryRaw: queryRaw, $executeRaw: executeRaw });
    Object.assign(ctx.prisma.trip, { create: createTrip });
    generate = jest.spyOn(ctx.app.get(AiService, { strict: false }), 'generate');
    token = await ctx.signAccessToken({ sub: user.id, email: user.email });
  });

  afterAll(async () => {
    await ctx.close();
  });

  beforeEach(() => {
    queryRaw.mockReset().mockResolvedValue([{ plan_count: 1 }]);
    executeRaw.mockReset().mockResolvedValue(1);
    createTrip.mockReset().mockImplementation(async ({ data }) => ({
      id: 'trip-1',
      status: TripStatus.PLANNED,
      createdAt: new Date(),
      updatedAt: new Date(),
      ...data,
      aiPlan: data.aiPlan ?? null,
    }));
    generate.mockReset().mockImplementation(async () => ({
      text: JSON.stringify(aiAnswer),
      providerId: 'gemini',
      model: 'gemini-3.5-flash',
      usage: { estimatedInputTokens: 1, estimatedOutputTokens: 1 },
      latencyMs: 5,
    }));
  });

  const preview = (body: unknown) =>
    ctx.http.post('/api/v1/travel/ai/trips/preview', { token, body });
  const save = (body: unknown) => ctx.http.post('/api/v1/travel/trips', { token, body });

  it('requires authentication', async () => {
    const result = await ctx.http.post('/api/v1/travel/ai/trips/preview', { body: form });

    expect(result.status).toBe(401);
    expect(generate).not.toHaveBeenCalled();
  });

  it('answers with a full plan and saves nothing', async () => {
    const result = await preview(form);

    expect(result.status).toBe(200);
    expect(result.body.data.remainingPlans).toBe(2);
    expect(result.body.data.result.days.map((d: { date: string }) => d.date)).toEqual([
      '2027-04-10',
      '2027-04-11',
    ]);
    expect(result.body.data.result.budget).toEqual({
      currency: 'TRY',
      total: 60000,
      accommodation: 24000,
      transportation: 18000,
      food: 9000,
      activities: 6000,
      miscellaneous: 3000,
      note: null,
    });
    expect(createTrip).not.toHaveBeenCalled();
    expect(generate).toHaveBeenCalledTimes(1);
    expect(generate.mock.calls[0][0]).toEqual(
      expect.objectContaining({
        maxRetries: 0,
        generateOptions: expect.objectContaining({ maxTokens: 3400, timeoutMs: 40000 }),
      }),
    );
  });

  it.each([
    ['a missing destination', { ...form, destination: '  ' }],
    ['a zero budget', { ...form, budgetAmount: 0 }],
    ['a fractional budget', { ...form, budgetAmount: 10.5 }],
    ['an unknown currency', { ...form, currency: '$' }],
    ['an unknown style', { ...form, category: 'SPACE' }],
    ['unknown companions', { ...form, companions: 'CATS' }],
    ['notes over 500 characters', { ...form, notes: 'a'.repeat(501) }],
    ['a trip over 14 days', { ...form, endDate: '2027-04-24' }],
    ['an unexpected field', { ...form, model: 'gpt' }],
  ])('rejects %s with 400 before counting anything', async (_label, body) => {
    const result = await preview(body);

    expect(result.status).toBe(400);
    expect(queryRaw).not.toHaveBeenCalled();
    expect(generate).not.toHaveBeenCalled();
  });

  it('answers 429 with code TRIP_PLAN_DAILY_LIMIT_REACHED once the daily limit is used up', async () => {
    queryRaw.mockResolvedValue([]); // the upsert's WHERE matched nothing: limit reached

    const result = await preview(form);

    expect(result.status).toBe(429);
    expect(result.body.code).toBe('TRIP_PLAN_DAILY_LIMIT_REACHED');
    expect(generate).not.toHaveBeenCalled();
  });

  it('answers with an error, not a partial plan, and gives the plan back when the AI answer is cut off', async () => {
    generate.mockResolvedValue({
      text: JSON.stringify(aiAnswer).slice(0, 200),
      providerId: 'gemini',
      model: 'gemini-3.5-flash',
      usage: { estimatedInputTokens: 1, estimatedOutputTokens: 1 },
      latencyMs: 5,
    });

    const result = await preview(form);

    expect(result.status).toBeGreaterThanOrEqual(500);
    expect(executeRaw).toHaveBeenCalledTimes(1);
  });

  describe('saving the plan with the trip', () => {
    const trip = {
      title: 'Kyoto Seyahati',
      destination: 'Kyoto',
      country: 'Japonya',
      startDate: '2027-04-10',
      endDate: '2027-04-11',
      category: 'RELAX',
    };
    const aiPlan = {
      summary: aiAnswer.summary,
      tips: aiAnswer.tips,
      packing: aiAnswer.packing,
      budget: {
        currency: 'TRY',
        total: 100,
        accommodation: 40,
        transportation: 30,
        food: 15,
        activities: 10,
        miscellaneous: 5,
        note: null,
      },
    };
    const itinerary = [
      { date: '2027-04-10', period: 'MORNING', text: 'Tapınakları gez.' },
      { date: '2027-04-11', period: 'EVENING', text: 'Gion sokaklarında yürü.' },
    ];

    it('stores the plan and the program in the same write as the trip', async () => {
      const result = await save({ ...trip, aiPlan, itinerary });

      expect(result.status).toBe(201);
      expect(result.body.data.aiPlan).toEqual(aiPlan);
      expect(createTrip).toHaveBeenCalledTimes(1);
      expect(createTrip.mock.calls[0][0].data.itineraryItems.create).toEqual([
        {
          title: 'Tapınakları gez.',
          date: new Date('2027-04-10T00:00:00.000Z'),
          dayPeriod: 'MORNING',
          orderIndex: 0,
          type: 'ACTIVITY',
        },
        {
          title: 'Gion sokaklarında yürü.',
          date: new Date('2027-04-11T00:00:00.000Z'),
          dayPeriod: 'EVENING',
          orderIndex: 1,
          type: 'ACTIVITY',
        },
      ]);
    });

    it('still accepts a trip without a plan, as older app versions send it', async () => {
      const result = await save({ ...trip, weatherTemperatureCelsius: 22, windSpeedKmh: 10 });

      expect(result.status).toBe(201);
      expect(result.body.data.aiPlan).toBeNull();
      expect(createTrip.mock.calls[0][0].data.itineraryItems.create).toEqual([]);
    });

    it.each([
      ['a program date outside the trip', { itinerary: [{ ...itinerary[0], date: '2027-04-12' }] }],
      ['an unknown part of the day', { itinerary: [{ ...itinerary[0], period: 'NIGHT' }] }],
      ['a plan without a budget', { aiPlan: { ...aiPlan, budget: undefined } }],
      ['an unexpected plan field', { aiPlan: { ...aiPlan, hotel: 'Uydurma Otel' } }],
      ['too many tips', { aiPlan: { ...aiPlan, tips: Array(9).fill('x') } }],
    ])('rejects %s with 400', async (_label, extra) => {
      const result = await save({ ...trip, ...extra });

      expect(result.status).toBe(400);
      expect(createTrip).not.toHaveBeenCalled();
    });

    it('does not accept a plan when updating a trip', async () => {
      const result = await ctx.http.patch(
        '/api/v1/travel/trips/6b0a3f3e-2f0b-4a53-8f3f-0c5f7f6f0c11',
        { token, body: { aiPlan } },
      );

      expect(result.status).toBe(400);
    });
  });
});
