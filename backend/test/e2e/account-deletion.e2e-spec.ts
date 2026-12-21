import { Prisma } from '@prisma/client';
import { createE2eApp, E2eApp, PASSWORD, TestAccount } from './support/e2e-app';

describe('Account deletion (e2e)', () => {
  let app: E2eApp;

  beforeAll(async () => {
    app = await createE2eApp();
  });
  afterAll(() => app?.close());

  /** At least one row in every table that belongs to a user, through the API where there is one. */
  const fillAccount = async ({ id: userId, email, token }: TestAccount) => {
    const { http, prisma } = app;
    const results = [
      await http.post('/api/v1/planner/tasks', {
        token,
        body: { title: 'Görev', dueDate: '2030-01-01', priority: 'LOW', category: 'WORK' },
      }),
      await http.post('/api/v1/travel/trips', {
        token,
        body: {
          title: 'Gezi',
          destination: 'İzmir',
          country: 'Türkiye',
          startDate: '2030-01-01',
          endDate: '2030-01-02',
          itinerary: [{ date: '2030-01-01', period: 'MORNING', text: 'Kordon' }],
        },
      }),
      await http.put('/api/v1/notifications/devices', {
        token,
        body: { token: `device-${userId}`, platform: 'ANDROID' },
      }),
      await http.post('/api/v1/ai/chat', { token, body: { message: 'Merhaba' } }),
      await http.post('/api/v1/auth/forgot-password', { body: { email } }),
    ];
    expect(results.filter((result) => result.status >= 300)).toEqual([]);

    // The code is stored and emailed after the response.
    for (let i = 0; i < 100 && !app.mail.sent.some((mail) => mail.to.email === email); i++) {
      await new Promise((resolve) => setTimeout(resolve, 50));
    }

    const usageDate = new Date('2030-01-01');
    await prisma.taskList.create({ data: { userId, name: 'Liste' } });
    await prisma.aiTripPlanUsage.create({ data: { userId, usageDate, planCount: 1 } });
    await prisma.aiWeeklyCommentUsage.create({ data: { userId, usageDate, commentCount: 1 } });
    await prisma.notificationDelivery.create({
      data: { userId, kind: 'DAILY_SUMMARY', dedupeKey: `e2e:${userId}`, scheduledFor: usageDate },
    });
  };

  /**
   * Rows per table that has a `user_id` column, read from the database itself:
   * a table added later is checked too, and fails the test until it is filled above.
   */
  const countRows = async (userId: string): Promise<Record<string, number>> => {
    const tables = await app.prisma.$queryRaw<{ name: string }[]>`
      SELECT table_name::text AS name FROM information_schema.columns
      WHERE table_schema = 'public' AND column_name = 'user_id' ORDER BY table_name`;
    const counts: Record<string, number> = {};
    for (const { name } of tables) {
      const [row] = await app.prisma.$queryRaw<{ count: number }[]>`
        SELECT count(*)::int AS count FROM ${Prisma.raw(`"${name}"`)}
        WHERE user_id = ${userId}::uuid`;
      counts[name] = row.count;
    }
    return counts;
  };

  const tripIdsOf = async (userId: string) =>
    (await app.prisma.trip.findMany({ where: { userId } })).map((trip) => trip.id);

  const itineraryOf = (tripIds: string[]) =>
    app.prisma.itineraryItem.count({ where: { tripId: { in: tripIds } } });

  it("removes every row of the user and nothing of anyone else's", async () => {
    const leaving = await app.createAccount('silinen');
    const staying = await app.createAccount('kalan');
    await fillAccount(leaving);
    await fillAccount(staying);
    const before = await countRows(leaving.id);
    const stayingBefore = await countRows(staying.id);
    const leavingTrips = await tripIdsOf(leaving.id);
    const stayingTrips = await tripIdsOf(staying.id);
    expect(Object.keys(before)).toEqual(expect.arrayContaining(['refresh_tokens', 'tasks']));
    expect(Object.entries(before).filter(([, count]) => count === 0)).toEqual([]);
    expect(await itineraryOf(leavingTrips)).toBe(1);

    const remove = (password: string) =>
      app.http.delete('/api/v1/users/me', { token: leaving.token, body: { password } });
    expect((await remove('not-the-password')).status).toBe(403);
    expect(await countRows(leaving.id)).toEqual(before);
    expect((await remove(PASSWORD)).status).toBe(200);

    const after = await countRows(leaving.id);
    expect(Object.entries(after).filter(([, count]) => count > 0)).toEqual([]);
    expect(await itineraryOf(leavingTrips)).toBe(0);
    expect(await app.prisma.user.findUnique({ where: { id: leaving.id } })).toBeNull();

    expect(await countRows(staying.id)).toEqual(stayingBefore);
    expect(await itineraryOf(stayingTrips)).toBe(1);
  });

  it('ends the sessions and frees the email for a new, empty account', async () => {
    const account = await app.createAccount('donen');
    await fillAccount(account);
    const removed = await app.http.delete('/api/v1/users/me', {
      token: account.token,
      body: { password: PASSWORD },
    });
    expect(removed.status).toBe(200);

    const credentials = { email: account.email, password: PASSWORD };
    const me = await app.http.get('/api/v1/users/me', { token: account.token });
    const refresh = await app.http.post('/api/v1/auth/refresh', {
      body: { refreshToken: account.refreshToken },
    });
    const login = await app.http.post('/api/v1/auth/login', { body: credentials });
    expect([me.status, refresh.status, login.status]).toEqual([404, 401, 401]);

    const again = await app.http.post('/api/v1/auth/register', {
      body: { ...credentials, displayName: 'Yeni' },
    });
    expect(again.status).toBe(201);
    const tasks = await app.http.get('/api/v1/planner/tasks', {
      token: again.body.data.accessToken,
    });
    expect(tasks.body.data).toEqual([]);
  });
});
