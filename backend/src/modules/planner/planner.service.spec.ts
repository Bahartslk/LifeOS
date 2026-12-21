import { Task, TaskPriority, TaskSource, TaskStatus } from '@prisma/client';
import {
  buildTask as task,
  inMemoryTaskPrisma,
  TASK_OWNER_ID as USER_ID,
} from '../../../test/support/in-memory-tasks';
import { UsersService } from '../users/users.service';
import { PlannerService } from './planner.service';
import { TaskListsRepository } from './repositories/task-lists.repository';
import { TasksRepository } from './repositories/tasks.repository';

const OTHER_USER_ID = 'user-2';

describe('PlannerService.getDashboard', () => {
  let getProfile: jest.Mock;

  function serviceWith(tasks: Task[], timezone = 'Europe/Istanbul'): PlannerService {
    getProfile = jest.fn().mockResolvedValue({ timezone });
    const usersService = { getProfile } as unknown as UsersService;
    return new PlannerService(
      new TasksRepository(inMemoryTaskPrisma(tasks)),
      {} as TaskListsRepository,
      usersService,
    );
  }

  const ids = (list: { id: string }[]) => list.map((t) => t.id);

  afterEach(() => jest.useRealTimers());

  it('uses an explicit date as "today" without reading the profile timezone', async () => {
    const service = serviceWith([
      task('yesterday', '2026-10-01'),
      task('today', '2026-10-02'),
      task('tomorrow', '2026-10-03'),
    ]);

    const dashboard = await service.getDashboard(USER_ID, '2026-10-02');

    expect(ids(dashboard.overdueTasks)).toEqual(['yesterday']);
    expect(ids(dashboard.todayTasks)).toEqual(['today']);
    expect(ids(dashboard.upcomingTasks)).toEqual(['tomorrow']);
    expect(getProfile).not.toHaveBeenCalled();
  });

  it.each([
    ['2026-10-01T22:30:00Z', '01:30 Istanbul, while UTC is still Oct 1'],
    ['2026-10-02T00:30:00Z', '03:30 Istanbul'],
  ])('without a date, resolves today in Europe/Istanbul at %s (%s)', async (now) => {
    jest.useFakeTimers({ now: new Date(now) });
    const service = serviceWith([task('oct-1', '2026-10-01'), task('oct-2', '2026-10-02')]);

    const dashboard = await service.getDashboard(USER_ID);

    expect(getProfile).toHaveBeenCalledWith(USER_ID);
    expect(ids(dashboard.todayTasks)).toEqual(['oct-2']);
    expect(ids(dashboard.overdueTasks)).toEqual(['oct-1']);
  });

  it("without a date, follows the user's own profile timezone", async () => {
    // 03:00 UTC on Oct 2 is still Oct 1 (23:00) in New York.
    jest.useFakeTimers({ now: new Date('2026-10-02T03:00:00Z') });
    const service = serviceWith(
      [task('oct-1', '2026-10-01'), task('oct-2', '2026-10-02')],
      'America/New_York',
    );

    const dashboard = await service.getDashboard(USER_ID);

    expect(ids(dashboard.todayTasks)).toEqual(['oct-1']);
    expect(ids(dashboard.upcomingTasks)).toEqual(['oct-2']);
    expect(dashboard.overdueTasks).toEqual([]);
  });

  it('classifies overdue strictly by date and unfinished status', async () => {
    const service = serviceWith([
      task('past-todo', '2026-09-30', { status: TaskStatus.TODO }),
      task('past-in-progress', '2026-09-29', { status: TaskStatus.IN_PROGRESS }),
      task('past-done', '2026-09-28', { status: TaskStatus.DONE }),
      task('today-todo', '2026-10-02', { status: TaskStatus.TODO, dueTime: '00:15' }),
      task('future-todo', '2026-10-09', { status: TaskStatus.TODO }),
    ]);

    const dashboard = await service.getDashboard(USER_ID, '2026-10-02');

    expect(ids(dashboard.overdueTasks).sort()).toEqual(['past-in-progress', 'past-todo']);
    // A finished past task is in no list at all.
    const allListed = [
      ...dashboard.overdueTasks,
      ...dashboard.todayTasks,
      ...dashboard.upcomingTasks,
    ];
    expect(ids(allListed)).not.toContain('past-done');
    // Today's task is never overdue, even with its due time long gone.
    expect(ids(dashboard.todayTasks)).toEqual(['today-todo']);
    expect(ids(dashboard.upcomingTasks)).toEqual(['future-todo']);
  });

  it('keeps overdue, today and upcoming disjoint', async () => {
    const service = serviceWith([
      task('a', '2026-09-15'),
      task('b', '2026-10-01', { status: TaskStatus.IN_PROGRESS }),
      task('c', '2026-10-02'),
      task('d', '2026-10-02', { status: TaskStatus.DONE }),
      task('e', '2026-10-03'),
      task('f', '2026-11-20'),
    ]);

    const dashboard = await service.getDashboard(USER_ID, '2026-10-02');

    const overdue = ids(dashboard.overdueTasks);
    const today = ids(dashboard.todayTasks);
    const upcoming = ids(dashboard.upcomingTasks);
    expect(overdue).toEqual(['a', 'b']);
    expect(today.sort()).toEqual(['c', 'd']);
    expect(upcoming).toEqual(['e', 'f']);
    const all = [...overdue, ...today, ...upcoming];
    expect(new Set(all).size).toBe(all.length);
  });

  it('orders overdue tasks by due date, then due time (untimed last), then creation', async () => {
    const service = serviceWith([
      task('sep-30-untimed', '2026-09-30'),
      task('sep-30-late', '2026-09-30', { dueTime: '18:00' }),
      task('sep-30-early-second', '2026-09-30', {
        dueTime: '09:00',
        createdAt: new Date('2026-09-02T00:00:00Z'),
      }),
      task('sep-30-early-first', '2026-09-30', {
        dueTime: '09:00',
        createdAt: new Date('2026-09-01T00:00:00Z'),
      }),
      task('sep-01', '2026-09-01'),
    ]);

    const dashboard = await service.getDashboard(USER_ID, '2026-10-02');

    expect(ids(dashboard.overdueTasks)).toEqual([
      'sep-01',
      'sep-30-early-first',
      'sep-30-early-second',
      'sep-30-late',
      'sep-30-untimed',
    ]);
  });

  it('includes overdue high-priority tasks in highPriorityTasks exactly once, unfinished only', async () => {
    const service = serviceWith([
      task('overdue-high', '2026-09-30', { priority: TaskPriority.HIGH }),
      task('overdue-high-done', '2026-09-30', {
        priority: TaskPriority.HIGH,
        status: TaskStatus.DONE,
      }),
      task('overdue-medium', '2026-09-30'),
      task('today-high', '2026-10-02', { priority: TaskPriority.HIGH }),
      task('today-high-done', '2026-10-02', {
        priority: TaskPriority.HIGH,
        status: TaskStatus.DONE,
      }),
      task('upcoming-high', '2026-10-05', { priority: TaskPriority.HIGH }),
    ]);

    const dashboard = await service.getDashboard(USER_ID, '2026-10-02');

    expect(ids(dashboard.highPriorityTasks)).toEqual([
      'overdue-high',
      'today-high',
      'upcoming-high',
    ]);
  });

  it('returns an empty overdue list when nothing is overdue', async () => {
    const service = serviceWith([
      task('past-done', '2026-09-30', { status: TaskStatus.DONE }),
      task('today', '2026-10-02'),
    ]);

    const dashboard = await service.getDashboard(USER_ID, '2026-10-02');

    expect(dashboard.overdueTasks).toEqual([]);
  });

  it("never lists another user's or soft-deleted tasks as overdue", async () => {
    const service = serviceWith([
      task('mine', '2026-09-30'),
      task('theirs', '2026-09-30', { userId: OTHER_USER_ID }),
      task('deleted', '2026-09-30', { deletedAt: new Date('2026-09-30T12:00:00Z') }),
    ]);

    const dashboard = await service.getDashboard(USER_ID, '2026-10-02');

    expect(ids(dashboard.overdueTasks)).toEqual(['mine']);
  });

  it('leaves counts and travelTasks semantics unchanged', async () => {
    const service = serviceWith([
      task('overdue-travel', '2026-09-30', { source: TaskSource.TRAVEL }),
      task('today-travel', '2026-10-02', { source: TaskSource.TRAVEL }),
      task('done', '2026-09-20', { status: TaskStatus.DONE }),
      task('upcoming', '2026-10-10'),
    ]);

    const dashboard = await service.getDashboard(USER_ID, '2026-10-02');

    // Counts stay all-time over the active task set (overdue included).
    expect(dashboard.completedCount).toBe(1);
    expect(dashboard.pendingCount).toBe(3);
    expect(dashboard.progressPercentage).toBe(25);
    // travelTasks is still drawn from today + upcoming only.
    expect(ids(dashboard.travelTasks)).toEqual(['today-travel']);
  });

  it('maps overdue tasks to the same response shape as the other lists', async () => {
    const service = serviceWith([task('late', '2026-09-30', { dueTime: '14:30' })]);

    const [overdue] = (await service.getDashboard(USER_ID, '2026-10-02')).overdueTasks;

    expect(overdue).toMatchObject({
      id: 'late',
      dueDate: '2026-09-30',
      dueTime: '14:30',
      status: TaskStatus.TODO,
    });
  });
});

describe('PlannerService completedAt', () => {
  const NOW = new Date('2026-12-21T09:00:00Z');
  const EARLIER = new Date('2026-12-18T15:00:00Z');

  beforeEach(() => jest.useFakeTimers({ now: NOW }));
  afterEach(() => jest.useRealTimers());

  function serviceWith(row: Task): PlannerService {
    return new PlannerService(
      new TasksRepository(inMemoryTaskPrisma([row])),
      {} as TaskListsRepository,
      {} as UsersService,
    );
  }

  it.each([TaskStatus.TODO, TaskStatus.IN_PROGRESS])(
    'is set when a %s task is completed, on both routes',
    async (status) => {
      const viaComplete = task('t', '2026-12-21', { status });
      await serviceWith(viaComplete).markComplete(USER_ID, 't');
      expect(viaComplete).toMatchObject({ status: TaskStatus.DONE, completedAt: NOW });

      const viaUpdate = task('t', '2026-12-21', { status });
      await serviceWith(viaUpdate).updateTask(USER_ID, 't', {
        status: TaskStatus.DONE,
        title: 'Yeni ad',
      });
      expect(viaUpdate).toMatchObject({
        status: TaskStatus.DONE,
        completedAt: NOW,
        title: 'Yeni ad',
      });
    },
  );

  it.each([[EARLIER], [null]])('completing a finished task again keeps %s', async (completedAt) => {
    const row = task('t', '2026-12-18', { status: TaskStatus.DONE, completedAt });
    const service = serviceWith(row);

    await service.markComplete(USER_ID, 't');
    await service.updateTask(USER_ID, 't', { status: TaskStatus.DONE, title: 'Yeni ad' });

    expect(row).toMatchObject({ status: TaskStatus.DONE, completedAt, title: 'Yeni ad' });
  });

  it('is cleared when the task is reopened, on both routes', async () => {
    const done = { status: TaskStatus.DONE, completedAt: EARLIER };
    const viaIncomplete = task('t', '2026-12-18', done);
    await serviceWith(viaIncomplete).markIncomplete(USER_ID, 't');
    expect(viaIncomplete).toMatchObject({ status: TaskStatus.TODO, completedAt: null });

    const viaUpdate = task('t', '2026-12-18', done);
    await serviceWith(viaUpdate).updateTask(USER_ID, 't', { status: TaskStatus.IN_PROGRESS });
    expect(viaUpdate).toMatchObject({ status: TaskStatus.IN_PROGRESS, completedAt: null });
  });

  it('is untouched by an edit that does not change the status', async () => {
    const row = task('t', '2026-12-18', { status: TaskStatus.DONE, completedAt: EARLIER });

    await serviceWith(row).updateTask(USER_ID, 't', { title: 'Yeni ad' });

    expect(row.completedAt).toEqual(EARLIER);
  });

  it("never completes another user's task", async () => {
    const row = task('t', '2026-12-21', { userId: OTHER_USER_ID });

    await expect(serviceWith(row).markComplete(USER_ID, 't')).rejects.toThrow('Task not found.');

    expect(row).toMatchObject({ status: TaskStatus.TODO, completedAt: null });
  });
});
