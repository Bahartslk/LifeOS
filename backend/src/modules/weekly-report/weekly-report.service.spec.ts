import { ConfigService } from '@nestjs/config';
import { Task, TaskCategory, TaskStatus } from '@prisma/client';
import {
  buildTask,
  inMemoryTaskPrisma,
  TASK_OWNER_ID,
} from '../../../test/support/in-memory-tasks';
import { AppConfig } from '../../config/configuration';
import { AiCapabilityService } from '../ai/capabilities/ai-capability.service';
import { ProviderRateLimitException } from '../ai/exceptions/ai.exceptions';
import { PlannerService } from '../planner/planner.service';
import { TaskListsRepository } from '../planner/repositories/task-lists.repository';
import { TasksRepository } from '../planner/repositories/tasks.repository';
import { UsersService } from '../users/users.service';
import { WEEKLY_COMMENT } from './capabilities/weekly-comment.capability';
import { WEEKLY_COMMENT_DAILY_LIMIT_REACHED_CODE } from './exceptions/weekly-comment-daily-limit-reached.exception';
import { WeeklyCommentUsageRepository } from './repositories/weekly-comment-usage.repository';
import { WeeklyReportService } from './weekly-report.service';

const DAILY_LIMIT = 3;

/** A task finished at `completedAt` that was due long ago, so only its completion counts. */
function finished(
  id: string,
  completedAt: string | null,
  overrides: Partial<Omit<Task, 'dueDate' | 'dueTime'>> = {},
): Task {
  return buildTask(id, '2026-11-01', {
    status: TaskStatus.DONE,
    completedAt: completedAt ? new Date(completedAt) : null,
    ...overrides,
  });
}

/** The real Planner queries over in-memory tasks; only the AI and the usage counter are mocks. */
function makeService(
  tasks: Task[],
  options: { timezone?: string; used?: number | null; answer?: object } = {},
) {
  const usersService = {
    findById: jest.fn(async () => ({ timezone: options.timezone ?? 'Europe/Istanbul' })),
  } as unknown as UsersService;
  const planner = new PlannerService(
    new TasksRepository(inMemoryTaskPrisma(tasks)),
    {} as TaskListsRepository,
    usersService,
  );
  const run = jest.fn().mockResolvedValue({
    result: options.answer ?? { comment: 'Güzel gidiyorsun.', suggestion: 'Böyle devam et.' },
  });
  const usage = {
    reserve: jest.fn().mockResolvedValue(options.used === undefined ? 1 : options.used),
    countUsed: jest.fn().mockResolvedValue(options.used ?? 0),
    release: jest.fn().mockResolvedValue(undefined),
  };
  const service = new WeeklyReportService(
    planner,
    usersService,
    { run } as unknown as AiCapabilityService,
    usage as unknown as WeeklyCommentUsageRepository,
    { get: () => DAILY_LIMIT } as unknown as ConfigService<AppConfig, true>,
  );
  return { service, run, usage };
}

describe('WeeklyReportService', () => {
  // Monday 12:00 in Istanbul: the period is Dec 15-21, the previous one Dec 8-14.
  beforeEach(() => jest.useFakeTimers({ now: new Date('2026-12-21T09:00:00Z') }));
  afterEach(() => jest.useRealTimers());

  const counts = (days: { completedCount: number }[]) => days.map((day) => day.completedCount);

  describe('getReport', () => {
    it('counts each of the 7 days, today last, with zeros for empty days', async () => {
      const { service } = makeService([
        finished('a', '2026-12-15T10:00:00Z'),
        finished('b', '2026-12-18T10:00:00Z'),
        finished('c', '2026-12-18T11:00:00Z'),
        finished('d', '2026-12-21T08:00:00Z'),
      ]);

      const report = await service.getReport(TASK_OWNER_ID);

      expect(report.days.map((day) => day.date)).toEqual([
        '2026-12-15',
        '2026-12-16',
        '2026-12-17',
        '2026-12-18',
        '2026-12-19',
        '2026-12-20',
        '2026-12-21',
      ]);
      expect(counts(report.days)).toEqual([1, 0, 0, 2, 0, 0, 1]);
      expect(report.completedCount).toBe(4);
    });

    it("splits days and periods at the user's own midnight", async () => {
      const { service } = makeService([
        finished('dec-14-last-minute', '2026-12-14T20:59:00Z'), // 23:59 in Istanbul
        finished('dec-15-first-minute', '2026-12-14T21:00:00Z'), // 00:00 on Dec 15
        finished('dec-20-last-minute', '2026-12-20T20:59:00Z'),
        finished('dec-21-first-minute', '2026-12-20T21:00:00Z'),
        finished('dec-8-first-minute', '2026-12-07T21:00:00Z'),
        finished('dec-7-last-minute', '2026-12-07T20:59:00Z'), // before both periods
      ]);

      const report = await service.getReport(TASK_OWNER_ID);

      expect(counts(report.days)).toEqual([1, 0, 0, 0, 0, 1, 1]);
      expect(report.completedCount).toBe(3);
      expect(report.completedDifference).toBe(1); // 3 now, 2 before
    });

    it.each([
      ['America/New_York', '2026-12-20', [0, 0, 0, 0, 0, 0, 1]],
      ['Europe/Istanbul', '2026-12-21', [0, 0, 0, 0, 0, 0, 1]],
      ['Pacific/Kiritimati', '2026-12-21', [0, 0, 0, 0, 0, 0, 1]],
    ])('follows the time zone %s', async (timezone, today, expected) => {
      jest.setSystemTime(new Date('2026-12-21T03:00:00Z')); // still Dec 20 in New York
      const { service } = makeService([finished('now', '2026-12-21T02:59:00Z')], { timezone });

      const report = await service.getReport(TASK_OWNER_ID);

      expect(report.days[6].date).toBe(today);
      expect(counts(report.days)).toEqual(expected);
    });

    it('counts due tasks: finished, overdue, and today still open', async () => {
      const { service } = makeService([
        buildTask('done', '2026-12-16', { status: TaskStatus.DONE }),
        buildTask('late', '2026-12-20'),
        buildTask('late-started', '2026-12-15', { status: TaskStatus.IN_PROGRESS }),
        buildTask('today', '2026-12-21', { dueTime: '08:00' }),
        buildTask('before-the-period', '2026-12-14'),
        buildTask('tomorrow', '2026-12-22'),
      ]);

      expect(await service.getReport(TASK_OWNER_ID)).toMatchObject({
        dueCount: 4,
        dueCompletedCount: 1,
        dueOverdueCount: 2,
      });
    });

    it('groups finished tasks by category, most first', async () => {
      const at = '2026-12-19T10:00:00Z';
      const { service } = makeService([
        finished('a', at, { category: TaskCategory.PERSONAL }),
        finished('b', at, { category: TaskCategory.HEALTH }),
        finished('c', at, { category: TaskCategory.HEALTH }),
        finished('old', '2026-12-10T10:00:00Z', { category: TaskCategory.FINANCE }),
      ]);

      expect((await service.getReport(TASK_OWNER_ID)).categories).toEqual([
        { category: TaskCategory.HEALTH, completedCount: 2 },
        { category: TaskCategory.PERSONAL, completedCount: 1 },
      ]);
    });

    it("leaves out deleted tasks, other users' tasks and unknown completion times", async () => {
      const deletedAt = new Date('2026-12-20T10:00:00Z');
      const at = '2026-12-19T10:00:00Z';
      const { service } = makeService([
        finished('mine', at),
        finished('deleted', at, { deletedAt }),
        finished('theirs', at, { userId: 'user-2' }),
        finished('unknown-time', null),
        buildTask('due-deleted', '2026-12-19', { deletedAt }),
        buildTask('due-theirs', '2026-12-19', { userId: 'user-2' }),
      ]);

      expect(await service.getReport(TASK_OWNER_ID)).toMatchObject({
        completedCount: 1,
        completedDifference: 1,
        dueCount: 0,
        dueOverdueCount: 0,
        categories: [{ category: TaskCategory.PERSONAL, completedCount: 1 }],
      });
    });
  });

  describe('getComment', () => {
    const enough = () => [
      finished('a', '2026-12-18T10:00:00Z', { title: 'Gizli başlık' }),
      finished('b', '2026-12-18T10:00:00Z'),
      buildTask('late', '2026-12-20'),
    ];

    it('sends only the counted numbers and returns the comment', async () => {
      const { service, run, usage } = makeService(enough(), { used: 2 });

      expect(await service.getComment(TASK_OWNER_ID)).toEqual({
        comment: 'Güzel gidiyorsun.',
        suggestion: 'Böyle devam et.',
        remainingComments: 1,
      });
      expect(usage.reserve).toHaveBeenCalledWith(TASK_OWNER_ID, '2026-12-21', DAILY_LIMIT);
      const [definition, userId, , input] = run.mock.calls[0];
      expect(definition).toBe(WEEKLY_COMMENT);
      expect(userId).toBe(TASK_OWNER_ID);
      expect(input).toContain('last 7 days: 2 (2 more than in the 7 days before)');
      expect(input).toContain('- Cuma: 2');
      expect(input).toContain('- Pazartesi (bugün, not over yet): 0');
      expect(input).toContain('finished: 0, overdue: 1, due today and still open: 0');
      expect(input).not.toContain('Gizli başlık');
    });

    it('calls no AI and uses nothing up without enough data', async () => {
      const { service, run, usage } = makeService(enough().slice(0, 2), { used: 1 });

      expect((await service.getReport(TASK_OWNER_ID)).canComment).toBe(false);
      expect(await service.getComment(TASK_OWNER_ID)).toEqual({
        comment: null,
        suggestion: null,
        remainingComments: 2,
      });
      expect(run).not.toHaveBeenCalled();
      expect(usage.reserve).not.toHaveBeenCalled();
    });

    it('counts a task that is both due and finished once towards enough data', async () => {
      const row = (id: string) =>
        buildTask(id, '2026-12-18', {
          status: TaskStatus.DONE,
          completedAt: new Date('2026-12-18T10:00:00Z'),
        });
      const { service } = makeService([row('a'), row('b')]);

      expect((await service.getReport(TASK_OWNER_ID)).canComment).toBe(false);
    });

    it('rejects with its own 429 code and calls no AI once the limit is used up', async () => {
      const { service, run } = makeService(enough(), { used: null });

      const error = await service.getComment(TASK_OWNER_ID).catch((e) => e);

      expect(error.getStatus()).toBe(429);
      expect(error.getResponse()).toMatchObject({ code: WEEKLY_COMMENT_DAILY_LIMIT_REACHED_CODE });
      expect(run).not.toHaveBeenCalled();
    });

    it('gives the comment back when the AI fails', async () => {
      const { service, run, usage } = makeService(enough());
      run.mockRejectedValue(new ProviderRateLimitException('gemini'));

      await expect(service.getComment(TASK_OWNER_ID)).rejects.toThrow(ProviderRateLimitException);

      expect(usage.release).toHaveBeenCalledWith(TASK_OWNER_ID, '2026-12-21');
    });

    it('cuts an answer that is longer than asked', async () => {
      const { service } = makeService(enough(), {
        answer: {
          comment: 'Bir. İki! 3. gün iyiydi. Dört.',
          suggestion: 'Erken başla. Bir de bunu yap.',
        },
      });

      expect(await service.getComment(TASK_OWNER_ID)).toMatchObject({
        comment: 'Bir. İki! 3. gün iyiydi.',
        suggestion: 'Erken başla.',
      });
    });
  });
});
