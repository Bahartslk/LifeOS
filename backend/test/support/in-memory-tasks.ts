import { Task, TaskCategory, TaskPriority, TaskSource, TaskStatus, TaskType } from '@prisma/client';
import { PrismaService } from '../../src/prisma/prisma.service';

type Where = Record<string, unknown>;
type OrderBy = Record<string, 'asc' | 'desc'>[];
interface FindManyArgs {
  where: Where;
  orderBy?: OrderBy;
  cursor?: { id: string };
  skip?: number;
  take?: number;
}

/** The owner of every task `buildTask` makes unless told otherwise. */
export const TASK_OWNER_ID = 'user-1';

/**
 * A minimal in-memory stand-in for `prisma.task`, evaluating exactly the
 * `where`/`orderBy` shapes `TasksRepository` uses (equality, `lt`/`gt`/
 * `gte`/`lte`, `in`, `not`, `null`). Lets these tests run the real
 * `TasksRepository` queries — so the overdue filter itself (status,
 * soft-delete, owner, date) is under test, not a hand-written mock of it.
 */
export function inMemoryTaskPrisma(tasks: Task[]): PrismaService {
  const matches = (task: Task, where: Where) =>
    Object.entries(where).every(([field, condition]) => {
      const value = (task as unknown as Record<string, unknown>)[field];
      if (condition === null || condition instanceof Date || typeof condition !== 'object') {
        return compare(value, condition) === 0;
      }
      const ops = condition as Record<string, unknown>;
      return Object.entries(ops).every(([op, operand]) => {
        switch (op) {
          case 'lt':
            return compare(value, operand) < 0;
          case 'gt':
            return compare(value, operand) > 0;
          case 'gte':
            return compare(value, operand) >= 0;
          case 'lte':
            return compare(value, operand) <= 0;
          case 'not':
            return compare(value, operand) !== 0;
          case 'in':
            return (operand as unknown[]).includes(value);
          default:
            throw new Error(`Unsupported operator in test double: ${op}`);
        }
      });
    });

  const sort = (rows: Task[], orderBy: OrderBy = []) =>
    [...rows].sort((a, b) => {
      for (const clause of orderBy) {
        const [field, direction] = Object.entries(clause)[0];
        const av = (a as unknown as Record<string, unknown>)[field];
        const bv = (b as unknown as Record<string, unknown>)[field];
        // PostgreSQL puts NULLs last in ascending order.
        if (av === null && bv !== null) return 1;
        if (bv === null && av !== null) return -1;
        const result = compare(av, bv) * (direction === 'desc' ? -1 : 1);
        if (result !== 0) return result;
      }
      return 0;
    });

  return {
    task: {
      findMany: jest.fn(async ({ where, orderBy, cursor, skip = 0, take }: FindManyArgs) => {
        const rows = sort(
          tasks.filter((task) => matches(task, where)),
          orderBy,
        );
        const start = cursor ? rows.findIndex((task) => task.id === cursor.id) + skip : 0;
        return rows.slice(start, take === undefined ? undefined : start + take);
      }),
      count: jest.fn(
        async ({ where }: { where: Where }) => tasks.filter((task) => matches(task, where)).length,
      ),
      findFirst: jest.fn(
        async ({ where }: { where: Where }) => tasks.find((task) => matches(task, where)) ?? null,
      ),
      updateMany: jest.fn(async ({ where, data }: { where: Where; data: Partial<Task> }) => {
        const found = tasks.filter((task) => matches(task, where));
        found.forEach((task) => Object.assign(task, data));
        return { count: found.length };
      }),
    },
  } as unknown as PrismaService;
}

function compare(a: unknown, b: unknown): number {
  const norm = (v: unknown) => (v instanceof Date ? v.getTime() : v);
  const x = norm(a) as number | string | null;
  const y = norm(b) as number | string | null;
  if (x === y) return 0;
  if (x === null || x === undefined) return -1;
  if (y === null || y === undefined) return 1;
  return x < y ? -1 : 1;
}

export function buildTask(
  id: string,
  dueDate: string,
  overrides: Partial<Omit<Task, 'dueDate' | 'dueTime'>> & { dueTime?: string | null } = {},
): Task {
  const { dueTime, ...rest } = overrides;
  return {
    id,
    userId: TASK_OWNER_ID,
    taskListId: null,
    title: id,
    description: null,
    dueDate: new Date(`${dueDate}T00:00:00.000Z`),
    dueTime: dueTime ? new Date(`1970-01-01T${dueTime}:00.000Z`) : null,
    priority: TaskPriority.MEDIUM,
    category: TaskCategory.PERSONAL,
    status: TaskStatus.TODO,
    source: TaskSource.PLANNER,
    type: TaskType.TASK,
    durationMinutes: null,
    location: null,
    reminderMinutesBefore: null,
    completedAt: null,
    createdAt: new Date('2026-09-01T10:00:00.000Z'),
    updatedAt: new Date('2026-09-01T10:00:00.000Z'),
    deletedAt: null,
    ...rest,
  };
}
