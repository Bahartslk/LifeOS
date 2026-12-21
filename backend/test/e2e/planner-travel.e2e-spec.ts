import { fromDbDate, toDbDate, todayInTimeZone } from '../../src/common/utils/date-time.util';
import { createE2eApp, E2eApp, TestAccount } from './support/e2e-app';

/** The time zone a new account starts with. */
const TIME_ZONE = 'Europe/Istanbul';

function daysFromToday(days: number): string {
  const date = toDbDate(todayInTimeZone(TIME_ZONE));
  date.setUTCDate(date.getUTCDate() + days);
  return fromDbDate(date);
}

describe('Tasks and trips (e2e)', () => {
  let app: E2eApp;

  beforeAll(async () => {
    app = await createE2eApp();
  });
  afterAll(() => app?.close());

  const createTask = async (account: TestAccount, body: Record<string, unknown>) => {
    const result = await app.http.post('/api/v1/planner/tasks', {
      token: account.token,
      body: { dueDate: daysFromToday(0), priority: 'MEDIUM', category: 'PERSONAL', ...body },
    });
    expect(result.status).toBe(201);
    return result.body.data;
  };

  const createTrip = async (account: TestAccount, body: Record<string, unknown> = {}) => {
    const result = await app.http.post('/api/v1/travel/trips', {
      token: account.token,
      body: {
        title: 'Kapadokya gezisi',
        destination: 'Kapadokya',
        country: 'Türkiye',
        startDate: daysFromToday(10),
        endDate: daysFromToday(12),
        ...body,
      },
    });
    expect(result.status).toBe(201);
    return result.body.data;
  };

  const taskTitles = async (account: TestAccount, query = ''): Promise<string[]> => {
    const result = await app.http.get(`/api/v1/planner/tasks?${query}`, { token: account.token });
    expect(result.status).toBe(200);
    return result.body.data.map((task: { title: string }) => task.title).sort();
  };

  const weeklyReport = async (account: TestAccount) => {
    const result = await app.http.get('/api/v1/reports/weekly', { token: account.token });
    expect(result.status).toBe(200);
    return result.body.data;
  };

  it('counts a completed task in the weekly report, and takes it back when it is undone', async () => {
    const account = await app.createAccount('rapor');
    const task = await createTask(account, { title: 'Sunumu bitir', category: 'WORK' });
    await createTask(account, { title: 'Geciken iş', dueDate: daysFromToday(-1) });
    expect((await weeklyReport(account)).completedCount).toBe(0);

    const completed = await app.http.patch(`/api/v1/planner/tasks/${task.id}/complete`, {
      token: account.token,
    });
    expect(completed.body.data.status).toBe('DONE');

    const report = await weeklyReport(account);
    expect(report).toEqual(
      expect.objectContaining({
        completedCount: 1,
        completedDifference: 1,
        dueCount: 2,
        dueCompletedCount: 1,
        dueOverdueCount: 1,
        categories: [{ category: 'WORK', completedCount: 1 }],
      }),
    );
    expect(report.days).toHaveLength(7);
    expect(report.days[6]).toEqual({ date: daysFromToday(0), completedCount: 1 });

    await app.http.patch(`/api/v1/planner/tasks/${task.id}/incomplete`, { token: account.token });
    expect((await weeklyReport(account)).completedCount).toBe(0);
  });

  it('finds tasks whatever the Turkish letter case, together with filters', async () => {
    const account = await app.createAccount('arama');
    await createTask(account, { title: 'İSTANBUL bileti al', category: 'TRAVEL' });
    await createTask(account, { title: 'Otel ara', description: 'Istanbul merkezde' });
    await createTask(account, { title: 'IŞIK faturası' });
    const deleted = await createTask(account, { title: 'istanbul silinen' });
    const removed = await app.http.delete(`/api/v1/planner/tasks/${deleted.id}`, {
      token: account.token,
    });
    expect(removed.status).toBe(204);

    expect(await taskTitles(account, 'search=istanbul')).toEqual([
      'Otel ara',
      'İSTANBUL bileti al',
    ]);
    expect(await taskTitles(account, `search=${encodeURIComponent('ışık')}`)).toEqual([
      'IŞIK faturası',
    ]);
    expect(await taskTitles(account, 'search=istanbul&category=TRAVEL')).toEqual([
      'İSTANBUL bileti al',
    ]);
    expect(await taskTitles(account, 'search=istanbul&completed=true')).toEqual([]);
  });

  it('saves a trip with its program and lists it', async () => {
    const account = await app.createAccount('seyahat');
    const trip = await createTrip(account, {
      itinerary: [
        { date: daysFromToday(10), period: 'MORNING', text: 'Balon turu' },
        { date: daysFromToday(11), period: 'EVENING', text: 'Göreme' },
      ],
    });

    const list = await app.http.get('/api/v1/travel/trips', { token: account.token });
    expect(list.body.data).toEqual([
      expect.objectContaining({
        id: trip.id,
        title: 'Kapadokya gezisi',
        startDate: daysFromToday(10),
        endDate: daysFromToday(12),
        status: 'PLANNED',
      }),
    ]);

    const itinerary = await app.http.get(`/api/v1/travel/trips/${trip.id}/itinerary`, {
      token: account.token,
    });
    expect(itinerary.body.data).toHaveLength(2);
    expect(JSON.stringify(itinerary.body.data[0])).toContain('Balon turu');
  });

  describe('editing and deleting a trip', () => {
    /** A three-day trip with one item a day; the second day's item has a Planner task. */
    const createTripWithTask = async (account: TestAccount) => {
      const trip = await createTrip(account, {
        itinerary: [
          { date: daysFromToday(10), period: 'MORNING', text: 'Birinci gün' },
          { date: daysFromToday(12), period: 'EVENING', text: 'Üçüncü gün' },
        ],
      });
      const item = await app.http.post(`/api/v1/travel/trips/${trip.id}/itinerary`, {
        token: account.token,
        body: {
          title: 'Balon bileti',
          date: daysFromToday(11),
          type: 'ACTIVITY',
          createTask: true,
        },
      });
      expect(item.status).toBe(201);
      return { path: `/api/v1/travel/trips/${trip.id}`, taskId: item.body.data.taskId as string };
    };
    const program = async (account: TestAccount, path: string): Promise<[string, string][]> => {
      const result = await app.http.get(`${path}/itinerary`, { token: account.token });
      return result.body.data.map((item: { title: string; date: string }) => [
        item.title,
        item.date,
      ]);
    };
    const taskDate = async (account: TestAccount, taskId: string): Promise<string> =>
      (await app.http.get(`/api/v1/planner/tasks/${taskId}`, { token: account.token })).body.data
        .dueDate;

    it('moves the program and its linked task with the start date', async () => {
      const account = await app.createAccount('tarih');
      const { path, taskId } = await createTripWithTask(account);

      const updated = await app.http.patch(path, {
        token: account.token,
        body: {
          title: 'Yeni ad',
          destination: 'Ürgüp',
          startDate: daysFromToday(20),
          endDate: daysFromToday(22),
        },
      });

      expect(updated.status).toBe(200);
      expect(updated.body.data).toEqual(
        expect.objectContaining({
          title: 'Yeni ad',
          destination: 'Ürgüp',
          country: 'Türkiye',
          startDate: daysFromToday(20),
          endDate: daysFromToday(22),
        }),
      );
      expect(await program(account, path)).toEqual([
        ['Birinci gün', daysFromToday(20)],
        ['Balon bileti', daysFromToday(21)],
        ['Üçüncü gün', daysFromToday(22)],
      ]);
      expect(await taskDate(account, taskId)).toBe(daysFromToday(21));
    });

    it('still moves the program when the linked task was deleted', async () => {
      const account = await app.createAccount('silinen-gorev');
      const { path, taskId } = await createTripWithTask(account);
      await app.http.delete(`/api/v1/planner/tasks/${taskId}`, { token: account.token });

      const updated = await app.http.patch(path, {
        token: account.token,
        body: { startDate: daysFromToday(9), endDate: daysFromToday(11) },
      });

      expect(updated.status).toBe(200);
      expect((await program(account, path)).map(([, date]) => date)).toEqual([
        daysFromToday(9),
        daysFromToday(10),
        daysFromToday(11),
      ]);
    });

    it('refuses to cut the program unless asked, then deletes only the days that no longer fit', async () => {
      const account = await app.createAccount('kisalan');
      const { path, taskId } = await createTripWithTask(account);
      const before = await program(account, path);
      const shorter = { title: 'Kısa gezi', endDate: daysFromToday(10) };

      const refused = await app.http.patch(path, { token: account.token, body: shorter });
      expect(refused.status).toBe(409);
      expect(refused.body.code).toBe('TRIP_ITINERARY_OUTSIDE_DATES');
      expect(await program(account, path)).toEqual(before);
      const unchanged = await app.http.get(path, { token: account.token });
      expect(unchanged.body.data).toEqual(
        expect.objectContaining({ title: 'Kapadokya gezisi', endDate: daysFromToday(12) }),
      );

      const accepted = await app.http.patch(path, {
        token: account.token,
        body: { ...shorter, removeItineraryOutsideDates: true },
      });
      expect(accepted.status).toBe(200);
      expect(await program(account, path)).toEqual([['Birinci gün', daysFromToday(10)]]);
      // The task made from a removed item stays in the Planner.
      expect(await taskDate(account, taskId)).toBe(daysFromToday(11));
    });

    it('deletes the trip but keeps its linked task', async () => {
      const account = await app.createAccount('silinen-gezi');
      const { path } = await createTripWithTask(account);

      expect((await app.http.delete(path, { token: account.token })).status).toBe(204);

      expect((await app.http.get(path, { token: account.token })).status).toBe(404);
      const list = await app.http.get('/api/v1/travel/trips', { token: account.token });
      expect(list.body.data).toEqual([]);
      expect(await taskTitles(account)).toEqual(['Balon bileti']);
    });
  });

  it("hides one user's tasks and trips from another, and refuses to change or delete them", async () => {
    const owner = await app.createAccount('sahip');
    const { token, ...stranger } = await app.createAccount('yabanci');
    const task = await createTask(owner, { title: 'Özel görev' });
    const trip = await createTrip(owner, {
      itinerary: [{ date: daysFromToday(10), period: 'MORNING', text: 'Özel plan' }],
    });
    const taskPath = `/api/v1/planner/tasks/${task.id}`;
    const tripPath = `/api/v1/travel/trips/${trip.id}`;
    const [item] = (await app.http.get(`${tripPath}/itinerary`, { token: owner.token })).body.data;
    const itemPath = `/api/v1/travel/itinerary/${item.id}`;
    const newItem = { title: 'Ekleme', date: daysFromToday(10), type: 'ACTIVITY' };
    const newTitle = { title: 'Değişti' };

    const attempts = [
      await app.http.get(taskPath, { token }),
      await app.http.patch(taskPath, { token, body: newTitle }),
      await app.http.patch(`${taskPath}/complete`, { token }),
      await app.http.patch(`${taskPath}/incomplete`, { token }),
      await app.http.delete(taskPath, { token }),
      await app.http.get(tripPath, { token }),
      await app.http.patch(tripPath, { token, body: newTitle }),
      await app.http.delete(tripPath, { token }),
      await app.http.get(`${tripPath}/itinerary`, { token }),
      await app.http.post(`${tripPath}/itinerary`, { token, body: newItem }),
      await app.http.patch(`${tripPath}/reorder`, { token, body: { itemIds: [item.id] } }),
      await app.http.patch(itemPath, { token, body: newTitle }),
      await app.http.delete(itemPath, { token }),
    ];
    expect(attempts.map((attempt) => attempt.status)).toEqual(attempts.map(() => 404));

    expect(await taskTitles({ token, ...stranger })).toEqual([]);
    expect((await app.http.get('/api/v1/travel/trips', { token })).body.data).toEqual([]);

    const task2 = await app.http.get(taskPath, { token: owner.token });
    const trip2 = await app.http.get(tripPath, { token: owner.token });
    const program = await app.http.get(`${tripPath}/itinerary`, { token: owner.token });
    expect(task2.body.data).toEqual(task);
    expect(trip2.body.data).toEqual(trip);
    expect(program.body.data).toEqual([item]);
  });

  it('returns the task the chat prepared without saving it', async () => {
    const account = await app.createAccount('sohbet');
    app.ai.answer = {
      reply: 'Hazırladım, aşağıdan onaylayabilirsin.',
      suggestion: { type: 'TASK', title: 'Diş randevusu', date: daysFromToday(1), time: '15:00' },
    };

    const chat = await app.http.post('/api/v1/ai/chat?suggestions=true', {
      token: account.token,
      body: { message: 'Yarın 15.00 diş randevusu ekle' },
    });

    expect(chat.status).toBeLessThan(300);
    expect(chat.body.data).toEqual(
      expect.objectContaining({
        remainingMessages: 4,
        suggestion: expect.objectContaining({ title: 'Diş randevusu', time: '15:00' }),
      }),
    );
    expect(app.ai.requests).toHaveLength(1);
    expect(await taskTitles(account)).toEqual([]);
  });

  describe('changing a task from the chat', () => {
    const askChat = async (account: TestAccount, taskAction: unknown) => {
      app.ai.answer = { reply: 'Hazırladım.', suggestion: null, taskAction };
      const chat = await app.http.post('/api/v1/ai/chat?suggestions=true&taskActions=true', {
        token: account.token,
        body: { message: 'Dişçi randevumu yarına ertele' },
      });
      expect(chat.status).toBe(200);
      return chat.body.data;
    };
    const getTask = async (account: TestAccount, id: string) =>
      (await app.http.get(`/api/v1/planner/tasks/${id}`, { token: account.token })).body.data;
    const moveTo = (date: string, taskNumber = 1) => ({
      type: 'RESCHEDULE',
      taskNumber,
      date,
      time: null,
    });

    it('changes nothing until the app applies it, then moves only the date', async () => {
      const account = await app.createAccount('erteleme');
      const task = await createTask(account, {
        title: 'Dişçi randevusu',
        description: 'Kartı götür',
        dueTime: '15:00',
        reminderMinutesBefore: 30,
      });

      const { taskAction, remainingMessages } = await askChat(account, moveTo(daysFromToday(1)));

      expect(remainingMessages).toBe(4);
      expect(taskAction).toEqual(
        expect.objectContaining({
          taskId: task.id,
          currentDate: daysFromToday(0),
          currentTime: '15:00',
          newDate: daysFromToday(1),
          newTime: null,
        }),
      );
      const { systemPrompt, userPrompt } = app.ai.requests[app.ai.requests.length - 1];
      expect(systemPrompt + userPrompt).not.toContain(task.id);
      expect(await getTask(account, task.id)).toEqual(task);

      const applied = await app.http.patch(`/api/v1/planner/tasks/${task.id}`, {
        token: account.token,
        body: { dueDate: taskAction.newDate },
      });
      expect(applied.body.data).toEqual({
        ...task,
        dueDate: daysFromToday(1),
        updatedAt: applied.body.data.updatedAt,
      });
    });

    it('completes only after the app applies it, once, and the weekly report counts it', async () => {
      const account = await app.createAccount('tamamlama');
      const task = await createTask(account, { title: 'Kitap okuma' });

      const { taskAction } = await askChat(account, { type: 'COMPLETE', taskNumber: 1 });
      expect(taskAction).toEqual(expect.objectContaining({ type: 'COMPLETE', taskId: task.id }));
      expect((await getTask(account, task.id)).status).toBe('TODO');

      const path = `/api/v1/planner/tasks/${task.id}/complete`;
      const taps = await Promise.all([
        app.http.patch(path, { token: account.token }),
        app.http.patch(path, { token: account.token }),
      ]);
      expect(taps.map(({ body }) => body.data.status)).toEqual(['DONE', 'DONE']);
      expect((await weeklyReport(account)).completedCount).toBe(1);
    });

    it("never offers another user's, a finished or a deleted task, whatever number comes back", async () => {
      const other = await app.createAccount('baskasi');
      await createTask(other, { title: 'Gizli görev' });
      const account = await app.createAccount('numara');
      const done = await createTask(account, { title: 'Biten' });
      await app.http.patch(`/api/v1/planner/tasks/${done.id}/complete`, { token: account.token });
      const deleted = await createTask(account, { title: 'Silinen' });
      await app.http.delete(`/api/v1/planner/tasks/${deleted.id}`, { token: account.token });

      for (const taskNumber of [1, 2, 99]) {
        const { taskAction } = await askChat(account, moveTo(daysFromToday(1), taskNumber));
        expect(taskAction).toBeNull();
      }
      const { systemPrompt, userPrompt } = app.ai.requests[app.ai.requests.length - 1];
      expect(systemPrompt + userPrompt).not.toContain('Gizli görev');
      expect(userPrompt).toContain('(no open tasks)');
    });

    it('answers an older app exactly as before', async () => {
      const account = await app.createAccount('eski-surum');
      await createTask(account, { title: 'Dişçi randevusu' });
      app.ai.answer = { reply: 'Merhaba!', suggestion: null, taskAction: moveTo(daysFromToday(1)) };

      const chat = await app.http.post('/api/v1/ai/chat?suggestions=true', {
        token: account.token,
        body: { message: 'Dişçi randevumu yarına ertele' },
      });

      expect(chat.body.data).toEqual({
        reply: 'Merhaba!',
        remainingMessages: 4,
        suggestion: null,
      });
    });
  });
});
