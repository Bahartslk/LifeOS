import { createHttpTestApp, HttpTestApp, testUser } from '../../../test/support/http-test-app';
import { buildTask } from '../../../test/support/in-memory-tasks';

/** The weekly report over real HTTP (real AppModule, guards and error filter; stubbed Prisma, no AI call). */
describe('/api/v1/reports/weekly (HTTP)', () => {
  const user = testUser({ email: 'report@example.com' });
  let ctx: HttpTestApp;
  let token: string;
  const findMany = jest.fn();
  const queryRaw = jest.fn();

  beforeAll(async () => {
    ctx = await createHttpTestApp([user]);
    Object.assign(ctx.prisma, { $queryRaw: queryRaw, $executeRaw: jest.fn() });
    Object.assign(ctx.prisma.task, { findMany });
    token = await ctx.signAccessToken({ sub: user.id, email: user.email });
  });

  afterAll(async () => {
    await ctx.close();
  });

  beforeEach(() => {
    findMany.mockReset().mockResolvedValue([]);
    queryRaw.mockReset().mockResolvedValue([]);
  });

  it('requires authentication on both routes', async () => {
    expect((await ctx.http.get('/api/v1/reports/weekly')).status).toBe(401);
    expect((await ctx.http.post('/api/v1/reports/weekly/comment')).status).toBe(401);
  });

  it("returns an all-zero report for a new user, from only the caller's undeleted tasks", async () => {
    const result = await ctx.http.get('/api/v1/reports/weekly', { token });

    expect(result.status).toBe(200);
    expect(result.body.data).toMatchObject({
      completedCount: 0,
      completedDifference: 0,
      dueCount: 0,
      dueCompletedCount: 0,
      dueOverdueCount: 0,
      categories: [],
      canComment: false,
    });
    expect(result.body.data.days).toHaveLength(7);
    expect(findMany).toHaveBeenCalledTimes(2);
    for (const [{ where }] of findMany.mock.calls) {
      expect(where).toMatchObject({ userId: user.id, deletedAt: null });
    }
  });

  it('answers a comment request without enough data with nulls', async () => {
    const result = await ctx.http.post('/api/v1/reports/weekly/comment', { token });

    expect(result.status).toBe(200);
    expect(result.body.data).toEqual({ comment: null, suggestion: null, remainingComments: 3 });
  });

  it('answers 429 with code WEEKLY_COMMENT_DAILY_LIMIT_REACHED once the limit is used up', async () => {
    const today = new Date().toISOString().slice(0, 10);
    findMany.mockResolvedValue(['a', 'b', 'c'].map((id) => buildTask(id, today)));

    const result = await ctx.http.post('/api/v1/reports/weekly/comment', { token });

    expect(result.status).toBe(429);
    expect(result.body.code).toBe('WEEKLY_COMMENT_DAILY_LIMIT_REACHED');
  });
});
