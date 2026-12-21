import { BadRequestException, Injectable, NotFoundException } from '@nestjs/common';
import { Task, TaskCategory, TaskPriority, TaskSource, TaskStatus, TaskType } from '@prisma/client';
import { TaskListsRepository } from './repositories/task-lists.repository';
import { TasksRepository } from './repositories/tasks.repository';
import { CreateTaskDto } from './dto/create-task.dto';
import { UpdateTaskDto } from './dto/update-task.dto';
import { TaskQueryDto } from './dto/task-query.dto';
import { TaskResponseDto } from './dto/task-response.dto';
import { PaginatedTasksResponseDto } from './dto/paginated-tasks-response.dto';
import { PlannerDashboardResponseDto } from './dto/dashboard-response.dto';
import {
  fromDbDate,
  fromDbTime,
  toDbDate,
  toDbTime,
  todayInTimeZone,
} from '../../common/utils/date-time.util';
import { UsersService } from '../users/users.service';

type SortField = 'dueDate' | 'createdAt' | 'priority';

/** A new meeting's reminder when the request doesn't choose one (product decision: 10 minutes before). */
export const DEFAULT_MEETING_REMINDER_MINUTES = 10;

/**
 * A meeting happens at a time, and a reminder fires relative to one, so
 * both need a `dueTime`. Checked against the task as it will be saved.
 */
function assertTimedFields(task: {
  type: TaskType;
  dueTime: string | null;
  reminderMinutesBefore: number | null;
}): void {
  if (task.dueTime) return;
  if (task.type === TaskType.MEETING) {
    throw new BadRequestException('A meeting needs a dueTime.');
  }
  if (task.reminderMinutesBefore !== null) {
    throw new BadRequestException('A reminder needs a dueTime.');
  }
}

/** What the push scheduler needs to know about a task: when it is, what it is, and whose. */
export interface ScheduledTaskInfo {
  id: string;
  userId: string;
  title: string;
  dueDate: string;
  dueTime: string | null;
  type: TaskType;
  durationMinutes: number | null;
  location: string | null;
  reminderMinutesBefore: number | null;
}

/** What the weekly report counts: a finished task and when it was finished. */
export interface CompletedTaskInfo {
  id: string;
  category: TaskCategory;
  completedAt: Date;
}

export interface DueTaskInfo {
  id: string;
  dueDate: string;
  isDone: boolean;
}

export interface CreateIntegrationTaskData {
  title: string;
  description?: string | null;
  dueDate: string;
  dueTime?: string | null;
  priority: TaskPriority;
  source: TaskSource;
}

/**
 * All Planner business logic — controllers stay thin, per CLAUDE.md's
 * "business logic stays out of controllers" rule (same split Sprint 14.0's
 * `AuthService` established). Every method that takes a task `id` enforces
 * ownership by requiring `userId` and treating "exists but not the
 * caller's" identically to "doesn't exist" — a 404, never a 403, per
 * docs/15-api-design.md#authorization ("avoids confirming to a caller that
 * a given resource ID exists at all when it isn't theirs").
 */
@Injectable()
export class PlannerService {
  constructor(
    private readonly tasksRepository: TasksRepository,
    private readonly taskListsRepository: TaskListsRepository,
    private readonly usersService: UsersService,
  ) {}

  async createTask(userId: string, dto: CreateTaskDto): Promise<TaskResponseDto> {
    await this.assertTaskListOwnership(userId, dto.taskListId);

    const type = dto.type ?? TaskType.TASK;
    const reminderMinutesBefore =
      dto.reminderMinutesBefore !== undefined
        ? dto.reminderMinutesBefore
        : type === TaskType.MEETING
          ? DEFAULT_MEETING_REMINDER_MINUTES
          : null;
    assertTimedFields({ type, dueTime: dto.dueTime ?? null, reminderMinutesBefore });

    const task = await this.tasksRepository.create({
      userId,
      title: dto.title,
      description: dto.description ?? null,
      dueDate: toDbDate(dto.dueDate),
      dueTime: dto.dueTime ? toDbTime(dto.dueTime) : null,
      priority: dto.priority,
      category: dto.category,
      taskListId: dto.taskListId ?? null,
      source: TaskSource.PLANNER,
      type,
      durationMinutes: dto.durationMinutes ?? null,
      location: dto.location ?? null,
      reminderMinutesBefore,
    });

    return this.toResponse(task);
  }

  /**
   * Sprint 16.0's Planner integration point — NOT exposed via
   * `PlannerController` (no HTTP route calls this); other feature modules
   * inject `PlannerService` directly (`PlannerModule` exports it) and call
   * this to create a task with a source other than `PLANNER`, which
   * `createTask`/`CreateTaskDto` deliberately never allow an HTTP caller to
   * set. Currently used by `ItineraryService` (`source: TaskSource.TRAVEL`)
   * per "When an itinerary item requires a task: create/update Planner
   * task, source = TRAVEL. Travel never duplicates Planner task data." No
   * `taskListId` support — not requested by any current caller, kept out
   * per "avoid premature abstraction". Updating/deleting an
   * integration-created task reuses the existing public `updateTask`/
   * `deleteTask` (both already source-agnostic), so no
   * `updateIntegrationTask` counterpart is needed.
   */
  async createIntegrationTask(
    userId: string,
    data: CreateIntegrationTaskData,
  ): Promise<TaskResponseDto> {
    const task = await this.tasksRepository.create({
      userId,
      title: data.title,
      description: data.description ?? null,
      dueDate: toDbDate(data.dueDate),
      dueTime: data.dueTime ? toDbTime(data.dueTime) : null,
      priority: data.priority,
      // Not part of `CreateIntegrationTaskData`: no calling feature module
      // (Travel's `ItineraryService`) has a category concept of its own to
      // pass through yet, so an integration-created task gets the same
      // neutral default a caller who picked nothing would.
      category: TaskCategory.PERSONAL,
      taskListId: null,
      source: data.source,
      type: TaskType.TASK,
      durationMinutes: null,
      location: null,
      reminderMinutesBefore: null,
    });

    return this.toResponse(task);
  }

  async updateTask(userId: string, id: string, dto: UpdateTaskDto): Promise<TaskResponseDto> {
    await this.assertTaskListOwnership(userId, dto.taskListId);
    if (dto.type !== undefined || dto.reminderMinutesBefore !== undefined) {
      // The rules depend on fields the request may not repeat, so check the result of the update.
      const current = await this.tasksRepository.findById(id, userId);
      if (!current) {
        throw new NotFoundException('Task not found.');
      }
      assertTimedFields({
        type: dto.type ?? current.type,
        dueTime: dto.dueTime ?? fromDbTime(current.dueTime),
        reminderMinutesBefore:
          dto.reminderMinutesBefore !== undefined
            ? dto.reminderMinutesBefore
            : current.reminderMinutesBefore,
      });
    }

    const task = await this.tasksRepository.update(id, userId, {
      ...(dto.title !== undefined && { title: dto.title }),
      ...(dto.description !== undefined && { description: dto.description }),
      ...(dto.dueDate !== undefined && { dueDate: toDbDate(dto.dueDate) }),
      ...(dto.dueTime !== undefined && { dueTime: toDbTime(dto.dueTime) }),
      ...(dto.priority !== undefined && { priority: dto.priority }),
      ...(dto.category !== undefined && { category: dto.category }),
      ...(dto.status !== undefined && { status: dto.status }),
      ...(dto.taskListId !== undefined && { taskListId: dto.taskListId }),
      ...(dto.type !== undefined && { type: dto.type }),
      ...(dto.durationMinutes !== undefined && { durationMinutes: dto.durationMinutes }),
      ...(dto.location !== undefined && { location: dto.location }),
      ...(dto.reminderMinutesBefore !== undefined && {
        reminderMinutesBefore: dto.reminderMinutesBefore,
      }),
    });

    if (!task) {
      throw new NotFoundException('Task not found.');
    }
    return this.toResponse(task);
  }

  async deleteTask(userId: string, id: string): Promise<void> {
    const deleted = await this.tasksRepository.softDelete(id, userId);
    if (!deleted) {
      throw new NotFoundException('Task not found.');
    }
  }

  async getTask(userId: string, id: string): Promise<TaskResponseDto> {
    const task = await this.tasksRepository.findById(id, userId);
    if (!task) {
      throw new NotFoundException('Task not found.');
    }
    return this.toResponse(task);
  }

  async getTasks(userId: string, query: TaskQueryDto): Promise<PaginatedTasksResponseDto> {
    const { field, direction } = this.parseSort(query.sort);

    const { items, hasMore } = await this.tasksRepository.findMany(userId, {
      status: query.status,
      completed: query.completed,
      priority: query.priority,
      category: query.category,
      search: query.search,
      taskListId: query.taskListId,
      dueAfter: query.dueAfter ? toDbDate(query.dueAfter) : undefined,
      dueBefore: query.dueBefore ? toDbDate(query.dueBefore) : undefined,
      sortField: field,
      sortDirection: direction,
      cursor: query.cursor,
      limit: query.limit,
    });

    return {
      data: items.map((task) => this.toResponse(task)),
      meta: {
        nextCursor: hasMore ? items[items.length - 1].id : null,
        limit: query.limit,
        hasMore,
      },
    };
  }

  async markComplete(userId: string, id: string): Promise<TaskResponseDto> {
    return this.setStatus(userId, id, TaskStatus.DONE);
  }

  async markIncomplete(userId: string, id: string): Promise<TaskResponseDto> {
    return this.setStatus(userId, id, TaskStatus.TODO);
  }

  /**
   * `GET /planner/dashboard` — a new, backend-computed synthesis of
   * mobile's `PlannerDashboard` and AI Assistant's `AiTaskContext` (see
   * `PlannerDashboardResponseDto`'s doc comment). Field-by-field derivation
   * matches `BuildAiTaskContextUseCase`'s classification exactly:
   *
   * "Today" is the caller's own local date: `date` ("YYYY-MM-DD", sent
   * by the mobile client from its device clock) when given, otherwise
   * today in the caller's `User.timezone` — never the server's UTC date,
   * which is still "yesterday" in Turkey between 00:00 and 03:00.
   *
   * - `overdueTasks`: unfinished (TODO/IN_PROGRESS) tasks due before
   *   today. Date-based only — a task due today is never overdue.
   * - `todayTasks`/`upcomingTasks`: real DB queries (dueDate = today /
   *   dueDate > today), any status. The three lists never overlap.
   * - `completedCount`/`pendingCount`/`progressPercentage`: over the
   *   caller's ENTIRE active task set, not just today/upcoming — matching
   *   how mobile's `PlannerOverview` fake data deliberately counts more
   *   tasks than `todayTasks`/`upcomingTasks` show (a real backlog total,
   *   not a sum of the two visible lists).
   * - `highPriorityTasks`: incomplete (status != DONE), priority HIGH,
   *   drawn from `overdueTasks + todayTasks + upcomingTasks`, in that order.
   * - `travelTasks`: source = TRAVEL, drawn from `todayTasks +
   *   upcomingTasks`, any status.
   */
  async getDashboard(userId: string, date?: string): Promise<PlannerDashboardResponseDto> {
    const today = toDbDate(date ?? (await this.todayForUser(userId)));

    const [overdueTasks, todayTasks, upcomingTasks, counts] = await Promise.all([
      this.tasksRepository.findOverdue(userId, today),
      this.tasksRepository.findDueOn(userId, today),
      this.tasksRepository.findDueAfter(userId, today),
      this.tasksRepository.countTotalAndCompleted(userId),
    ]);

    const combined = [...todayTasks, ...upcomingTasks];
    const incomplete = [...overdueTasks, ...combined].filter(
      (task) => task.status !== TaskStatus.DONE,
    );

    return {
      overdueTasks: overdueTasks.map((task) => this.toResponse(task)),
      todayTasks: todayTasks.map((task) => this.toResponse(task)),
      upcomingTasks: upcomingTasks.map((task) => this.toResponse(task)),
      completedCount: counts.completed,
      pendingCount: counts.total - counts.completed,
      progressPercentage:
        counts.total === 0 ? 0 : Math.round((counts.completed / counts.total) * 100),
      highPriorityTasks: incomplete
        .filter((task) => task.priority === TaskPriority.HIGH)
        .map((task) => this.toResponse(task)),
      travelTasks: combined
        .filter((task) => task.source === TaskSource.TRAVEL)
        .map((task) => this.toResponse(task)),
    };
  }

  /** The scheduler's reminder candidates (see `TasksRepository.findReminderCandidates`). Dates are "YYYY-MM-DD". */
  async findReminderCandidates(
    userIds: string[],
    dueFrom: string,
    dueTo: string,
  ): Promise<ScheduledTaskInfo[]> {
    if (userIds.length === 0) return [];
    const tasks = await this.tasksRepository.findReminderCandidates(
      userIds,
      toDbDate(dueFrom),
      toDbDate(dueTo),
    );
    return tasks.map((task) => this.toScheduledInfo(task));
  }

  /** The user's unfinished tasks on `date` ("YYYY-MM-DD"), earliest first: the morning summary's content. */
  async findUnfinishedDueOn(userId: string, date: string): Promise<ScheduledTaskInfo[]> {
    const tasks = await this.tasksRepository.findUnfinishedDueOn(userId, toDbDate(date));
    return tasks.map((task) => this.toScheduledInfo(task));
  }

  /** The user's tasks finished at or after `since`, for the weekly report. */
  async findCompletedSince(userId: string, since: Date): Promise<CompletedTaskInfo[]> {
    const tasks = await this.tasksRepository.findCompletedSince(userId, since);
    return tasks.flatMap(({ id, category, completedAt }) =>
      completedAt ? [{ id, category, completedAt }] : [],
    );
  }

  /** The user's tasks due from `from` to `to` ("YYYY-MM-DD", inclusive), for the weekly report. */
  async findDueBetween(userId: string, from: string, to: string): Promise<DueTaskInfo[]> {
    const tasks = await this.tasksRepository.findDueBetween(userId, toDbDate(from), toDbDate(to));
    return tasks.map((task) => ({
      id: task.id,
      dueDate: fromDbDate(task.dueDate),
      isDone: task.status === TaskStatus.DONE,
    }));
  }

  private toScheduledInfo(task: Task): ScheduledTaskInfo {
    return {
      id: task.id,
      userId: task.userId,
      title: task.title,
      dueDate: fromDbDate(task.dueDate),
      dueTime: fromDbTime(task.dueTime),
      type: task.type,
      durationMinutes: task.durationMinutes,
      location: task.location,
      reminderMinutesBefore: task.reminderMinutesBefore,
    };
  }

  private async setStatus(
    userId: string,
    id: string,
    status: TaskStatus,
  ): Promise<TaskResponseDto> {
    const task = await this.tasksRepository.update(id, userId, { status });
    if (!task) {
      throw new NotFoundException('Task not found.');
    }
    return this.toResponse(task);
  }

  /**
   * `undefined` (field omitted from the request body) is a no-op — nothing
   * to check. `null` is also skipped here despite `class-validator`'s
   * `@IsOptional()` allowing a client to send it explicitly (it treats both
   * `undefined` and `null` as "empty" and skips `@IsUUID()`) — `null` means
   * "detach from any list", which needs no ownership check either, only a
   * real UUID does.
   */
  private async assertTaskListOwnership(
    userId: string,
    taskListId: string | null | undefined,
  ): Promise<void> {
    if (!taskListId) return;
    const taskList = await this.taskListsRepository.findById(taskListId, userId);
    if (!taskList) {
      throw new NotFoundException('Task list not found.');
    }
  }

  private parseSort(sort: string | undefined): { field: SortField; direction: 'asc' | 'desc' } {
    if (!sort) return { field: 'dueDate', direction: 'asc' };
    const direction = sort.startsWith('-') ? 'desc' : 'asc';
    const field = (sort.startsWith('-') ? sort.slice(1) : sort) as SortField;
    return { field, direction };
  }

  /** Today ("YYYY-MM-DD") in the caller's profile timezone — `getDashboard`'s fallback when the client sends no `date`. */
  private async todayForUser(userId: string): Promise<string> {
    const { timezone } = await this.usersService.getProfile(userId);
    return todayInTimeZone(timezone);
  }

  private toResponse(task: Task): TaskResponseDto {
    return {
      id: task.id,
      title: task.title,
      description: task.description,
      dueDate: fromDbDate(task.dueDate),
      dueTime: fromDbTime(task.dueTime),
      priority: task.priority,
      category: task.category,
      status: task.status,
      source: task.source,
      type: task.type,
      durationMinutes: task.durationMinutes,
      location: task.location,
      reminderMinutesBefore: task.reminderMinutesBefore,
      taskListId: task.taskListId,
      createdAt: task.createdAt,
      updatedAt: task.updatedAt,
    };
  }
}
