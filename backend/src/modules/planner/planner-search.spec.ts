import { Task, TaskCategory, TaskPriority, TaskStatus } from '@prisma/client';
import { plainToInstance } from 'class-transformer';
import { validate } from 'class-validator';
import {
  buildTask as task,
  inMemoryTaskPrisma,
  TASK_OWNER_ID as USER_ID,
} from '../../../test/support/in-memory-tasks';
import { UsersService } from '../users/users.service';
import { TaskQueryDto } from './dto/task-query.dto';
import { PlannerService } from './planner.service';
import { TaskListsRepository } from './repositories/task-lists.repository';
import { TasksRepository } from './repositories/tasks.repository';

function parse(query: Record<string, unknown>): TaskQueryDto {
  return plainToInstance(TaskQueryDto, query);
}

/** `GET /planner/tasks` from its query string on: parsing, then the real service and repository. */
async function search(tasks: Task[], query: Record<string, unknown>) {
  const service = new PlannerService(
    new TasksRepository(inMemoryTaskPrisma(tasks)),
    {} as TaskListsRepository,
    {} as UsersService,
  );
  const page = await service.getTasks(USER_ID, parse(query));
  return { ids: page.data.map(({ id }) => id), meta: page.meta };
}

describe('Searching and filtering tasks', () => {
  it('finds text in the title and the description by Turkish case rules', async () => {
    const tasks = [
      task('title', '2026-12-01', { title: 'İSTANBUL bileti' }),
      task('description', '2026-12-02', { title: 'Bilet', description: 'Uçak, İstanbul' }),
      task('light', '2026-12-03', { title: 'IŞIK faturası' }),
      task('other', '2026-12-04', { title: 'Market' }),
    ];

    expect((await search(tasks, { search: 'istanbul' })).ids).toEqual(['title', 'description']);
    expect((await search(tasks, { search: '  ışık ' })).ids).toEqual(['light']);
    expect((await search(tasks, { search: 'yok böyle' })).ids).toEqual([]);
  });

  it('treats LIKE wildcards as plain text and a blank search as none', async () => {
    const tasks = [
      task('percent', '2026-12-01', { title: '%50 indirim' }),
      task('plain', '2026-12-02', { title: 'İndirim' }),
    ];

    expect((await search(tasks, { search: '%' })).ids).toEqual(['percent']);
    expect((await search(tasks, { search: '   ' })).ids).toEqual(['percent', 'plain']);
  });

  it("never returns another user's or a deleted task", async () => {
    const tasks = [
      task('mine', '2026-12-01', { title: 'Rapor' }),
      task('theirs', '2026-12-01', { title: 'Rapor', userId: 'user-2' }),
      task('deleted', '2026-12-01', { title: 'Rapor', deletedAt: new Date() }),
    ];

    expect((await search(tasks, { search: 'rapor' })).ids).toEqual(['mine']);
    expect((await search(tasks, { completed: 'false' })).ids).toEqual(['mine']);
  });

  it('filters by completed, alone and with the overdue date bound', async () => {
    const tasks = [
      task('late', '2026-12-20'),
      task('late-started', '2026-12-20', { status: TaskStatus.IN_PROGRESS }),
      task('late-done', '2026-12-20', { status: TaskStatus.DONE }),
      task('today', '2026-12-21'),
    ];

    expect((await search(tasks, { completed: 'false' })).ids).toEqual([
      'late',
      'late-started',
      'today',
    ]);
    expect((await search(tasks, { completed: 'true' })).ids).toEqual(['late-done']);
    expect((await search(tasks, { completed: 'false', dueBefore: '2026-12-20' })).ids).toEqual([
      'late',
      'late-started',
    ]);
    expect((await search(tasks, { status: 'IN_PROGRESS' })).ids).toEqual(['late-started']);
    expect((await search(tasks, { status: 'DONE', completed: 'false' })).ids).toEqual([]);
  });

  it('combines the search with every filter', async () => {
    const match = {
      title: 'Rapor',
      category: TaskCategory.WORK,
      priority: TaskPriority.HIGH,
    };
    const tasks = [
      task('match', '2026-12-20', match),
      task('wrong-text', '2026-12-20', { ...match, title: 'Sunum' }),
      task('wrong-category', '2026-12-20', { ...match, category: TaskCategory.HEALTH }),
      task('wrong-priority', '2026-12-20', { ...match, priority: TaskPriority.LOW }),
      task('done', '2026-12-20', { ...match, status: TaskStatus.DONE }),
      task('not-late', '2026-12-21', match),
    ];

    const { ids } = await search(tasks, {
      search: 'RAPOR',
      category: 'WORK',
      priority: 'HIGH',
      completed: 'false',
      dueBefore: '2026-12-20',
    });

    expect(ids).toEqual(['match']);
  });

  it('pages through every match', async () => {
    const tasks = ['a', 'b', 'c', 'd', 'e'].map((id, index) =>
      task(id, `2026-12-0${index + 1}`, { title: index === 1 ? 'Başka' : 'Rapor' }),
    );

    const first = await search(tasks, { search: 'rapor', limit: '2' });
    expect(first).toEqual({ ids: ['a', 'c'], meta: { nextCursor: 'c', limit: 2, hasMore: true } });

    const second = await search(tasks, { search: 'rapor', limit: '2', cursor: 'c' });
    expect(second).toEqual({
      ids: ['d', 'e'],
      meta: { nextCursor: null, limit: 2, hasMore: false },
    });
  });

  it.each([
    [{ completed: 'yes' }],
    [{ completed: '' }],
    [{ category: 'SPORT' }],
    [{ search: 'a'.repeat(101) }],
    [{ search: ['a', 'b'] }],
  ])('rejects %j', async (query) => {
    expect(await validate(parse(query))).not.toHaveLength(0);
  });
});
