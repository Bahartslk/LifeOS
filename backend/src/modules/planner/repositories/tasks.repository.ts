import { Injectable } from '@nestjs/common';
import {
  Prisma,
  Task,
  TaskCategory,
  TaskPriority,
  TaskSource,
  TaskStatus,
  TaskType,
} from '@prisma/client';
import { PrismaService } from '../../../prisma/prisma.service';
import { containsTurkish } from '../../../common/utils/turkish-search.util';

export interface CreateTaskData {
  userId: string;
  title: string;
  description: string | null;
  dueDate: Date;
  dueTime: Date | null;
  priority: TaskPriority;
  category: TaskCategory;
  taskListId: string | null;
  /** Explicit, not defaulted here — `PlannerService.createTask` always passes `PLANNER`; `createIntegrationTask` passes whatever the calling feature module needs (e.g. `TRAVEL`). */
  source: TaskSource;
  type: TaskType;
  durationMinutes: number | null;
  location: string | null;
  reminderMinutesBefore: number | null;
}

export type UpdateTaskData = Partial<
  Pick<
    CreateTaskData,
    | 'title'
    | 'description'
    | 'dueDate'
    | 'dueTime'
    | 'priority'
    | 'category'
    | 'taskListId'
    | 'type'
    | 'durationMinutes'
    | 'location'
    | 'reminderMinutesBefore'
  >
> & { status?: TaskStatus };

export interface FindManyQuery {
  status?: TaskStatus;
  /** `true`: only `DONE`; `false`: everything but `DONE`. */
  completed?: boolean;
  priority?: TaskPriority;
  category?: TaskCategory;
  /** Found in the title or the description, see `containsTurkish`. */
  search?: string;
  taskListId?: string;
  dueAfter?: Date;
  dueBefore?: Date;
  sortField: 'dueDate' | 'createdAt' | 'priority';
  sortDirection: 'asc' | 'desc';
  cursor?: string;
  limit: number;
}

export interface FindManyResult {
  items: Task[];
  hasMore: boolean;
}

/**
 * Sole data-access point for `tasks` — every method scopes by `userId` in
 * its `WHERE` clause (repository-layer ownership filtering, defense in
 * depth alongside `PlannerService`'s own ownership check, per
 * docs/15-api-design.md#authorization's two-layer model). No `create`/
 * `update`/`delete` call bypasses this.
 */
@Injectable()
export class TasksRepository {
  constructor(private readonly prisma: PrismaService) {}

  create(data: CreateTaskData): Promise<Task> {
    return this.prisma.task.create({
      data: {
        userId: data.userId,
        title: data.title,
        description: data.description,
        dueDate: data.dueDate,
        dueTime: data.dueTime,
        priority: data.priority,
        category: data.category,
        taskListId: data.taskListId,
        status: TaskStatus.TODO,
        source: data.source,
        type: data.type,
        durationMinutes: data.durationMinutes,
        location: data.location,
        reminderMinutesBefore: data.reminderMinutesBefore,
      },
    });
  }

  findById(id: string, userId: string): Promise<Task | null> {
    return this.prisma.task.findFirst({ where: { id, userId, deletedAt: null } });
  }

  /**
   * Every status change goes through here, so `completedAt` is kept here too:
   * set when the task becomes `DONE`, cleared when it is anything else. A task
   * that already is `DONE` keeps the time it has (or its null, for one finished
   * before the column existed).
   */
  async update(id: string, userId: string, data: UpdateTaskData): Promise<Task | null> {
    const where = { id, userId, deletedAt: null };
    if (data.status === TaskStatus.DONE) {
      const completed = await this.prisma.task.updateMany({
        where: { ...where, status: { not: TaskStatus.DONE } },
        data: { ...data, completedAt: new Date() },
      });
      if (completed.count > 0) return this.findById(id, userId);
    }
    const reopens = data.status !== undefined && data.status !== TaskStatus.DONE;
    const result = await this.prisma.task.updateMany({
      where,
      data: reopens ? { ...data, completedAt: null } : data,
    });
    if (result.count === 0) return null;
    return this.findById(id, userId);
  }

  async softDelete(id: string, userId: string): Promise<boolean> {
    const result = await this.prisma.task.updateMany({
      where: { id, userId, deletedAt: null },
      data: { deletedAt: new Date() },
    });
    return result.count > 0;
  }

  /** Backs `GET /planner/tasks` — filters/sort per docs/15-api-design.md#filtering-and-sorting, cursor pagination per docs/15-api-design.md#pagination. */
  async findMany(userId: string, query: FindManyQuery): Promise<FindManyResult> {
    const where: Prisma.TaskWhereInput = {
      userId,
      deletedAt: null,
      ...((query.status || query.completed !== undefined) && {
        status: {
          in: Object.values(TaskStatus).filter(
            (status) =>
              (!query.status || status === query.status) &&
              (query.completed === undefined || (status === TaskStatus.DONE) === query.completed),
          ),
        },
      }),
      ...(query.priority && { priority: query.priority }),
      ...(query.category && { category: query.category }),
      ...(query.taskListId && { taskListId: query.taskListId }),
      ...((query.dueAfter || query.dueBefore) && {
        dueDate: {
          ...(query.dueAfter && { gte: query.dueAfter }),
          ...(query.dueBefore && { lte: query.dueBefore }),
        },
      }),
    };

    if (query.search) {
      where.id = { in: await this.findIdsContaining(query.search, where) };
    }

    // Fetch one extra row to detect hasMore without a separate count query.
    // `id` is always appended as a tiebreaker so paging stays stable when
    // the sort field has duplicate values across rows.
    const rows = await this.prisma.task.findMany({
      where,
      orderBy: [{ [query.sortField]: query.sortDirection }, { id: 'asc' }],
      ...(query.cursor && { cursor: { id: query.cursor }, skip: 1 }),
      take: query.limit + 1,
    });

    const hasMore = rows.length > query.limit;
    return { items: hasMore ? rows.slice(0, query.limit) : rows, hasMore };
  }

  /**
   * The tasks matching `where` (which holds the owner filter) with `search` in
   * their text. Reads only the text of one user's tasks, then compares in code:
   * PostgreSQL's case rules depend on the database's locale.
   */
  private async findIdsContaining(search: string, where: Prisma.TaskWhereInput): Promise<string[]> {
    const texts = await this.prisma.task.findMany({
      where: { ...where },
      select: { id: true, title: true, description: true },
    });
    return texts
      .filter(({ title, description }) =>
        [title, description ?? ''].some((text) => containsTurkish(text, search)),
      )
      .map(({ id }) => id);
  }

  /**
   * Unfinished tasks of `userIds` with a time and a reminder, due between
   * `dueFrom` and `dueTo` (inclusive dates): the push reminder scheduler's
   * candidates. The scheduler decides which ones fire now in each user's
   * time zone.
   */
  findReminderCandidates(userIds: string[], dueFrom: Date, dueTo: Date): Promise<Task[]> {
    return this.prisma.task.findMany({
      where: {
        userId: { in: userIds },
        deletedAt: null,
        status: { in: [TaskStatus.TODO, TaskStatus.IN_PROGRESS] },
        reminderMinutesBefore: { not: null },
        dueTime: { not: null },
        dueDate: { gte: dueFrom, lte: dueTo },
      },
    });
  }

  /** Unfinished tasks due on `date`, earliest time first (all-day ones last): the morning summary's content. */
  findUnfinishedDueOn(userId: string, date: Date): Promise<Task[]> {
    return this.prisma.task.findMany({
      where: {
        userId,
        deletedAt: null,
        dueDate: date,
        status: { in: [TaskStatus.TODO, TaskStatus.IN_PROGRESS] },
      },
      orderBy: [{ dueTime: { sort: 'asc', nulls: 'last' } }, { createdAt: 'asc' }],
    });
  }

  /** Every active task due exactly on `today`, any status — Planner Dashboard's "today" bucket, ordered for a same-day checklist view. */
  findDueOn(userId: string, date: Date): Promise<Task[]> {
    return this.prisma.task.findMany({
      where: { userId, deletedAt: null, dueDate: date },
      orderBy: [{ dueTime: 'asc' }, { createdAt: 'asc' }],
    });
  }

  /**
   * Every active, unfinished (TODO/IN_PROGRESS) task due strictly before
   * `today` — Planner Dashboard's "overdue" bucket. Date-based only: a task
   * due today is never overdue here, even once its `dueTime` has passed.
   * Served by the partial `(user_id, due_date) WHERE deleted_at IS NULL`
   * index (see the `add_planner` migration). `createdAt` is the final
   * tie-breaker so the order is stable.
   */
  findOverdue(userId: string, today: Date): Promise<Task[]> {
    return this.prisma.task.findMany({
      where: {
        userId,
        deletedAt: null,
        dueDate: { lt: today },
        status: { in: [TaskStatus.TODO, TaskStatus.IN_PROGRESS] },
      },
      orderBy: [{ dueDate: 'asc' }, { dueTime: 'asc' }, { createdAt: 'asc' }],
    });
  }

  /** Finished tasks completed at or after `since`. Ones without a `completedAt` never match. */
  findCompletedSince(userId: string, since: Date): Promise<Task[]> {
    return this.prisma.task.findMany({
      where: { userId, deletedAt: null, status: TaskStatus.DONE, completedAt: { gte: since } },
    });
  }

  /** Every active task due from `from` to `to` (inclusive dates), any status. */
  findDueBetween(userId: string, from: Date, to: Date): Promise<Task[]> {
    return this.prisma.task.findMany({
      where: { userId, deletedAt: null, dueDate: { gte: from, lte: to } },
    });
  }

  /** Every active task due strictly after `today`, any status — Planner Dashboard's "upcoming" bucket. No cutoff window: all future tasks, per this sprint's scope decision (see `PlannerService`). */
  findDueAfter(userId: string, date: Date): Promise<Task[]> {
    return this.prisma.task.findMany({
      where: { userId, deletedAt: null, dueDate: { gt: date } },
      orderBy: [{ dueDate: 'asc' }, { dueTime: 'asc' }],
    });
  }

  /** Backs the Dashboard's `completedCount`/`pendingCount`/`progressPercentage` — the caller's ENTIRE active task set, not just today/upcoming (matching mobile's `PlannerOverview` semantics; see `PlannerService.getDashboard`). */
  async countTotalAndCompleted(userId: string): Promise<{ total: number; completed: number }> {
    const [total, completed] = await Promise.all([
      this.prisma.task.count({ where: { userId, deletedAt: null } }),
      this.prisma.task.count({ where: { userId, deletedAt: null, status: TaskStatus.DONE } }),
    ]);
    return { total, completed };
  }
}
