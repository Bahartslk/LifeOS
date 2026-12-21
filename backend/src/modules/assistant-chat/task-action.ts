import { z } from 'zod';
import { DATE_PATTERN, isCalendarDate, TIME_PATTERN } from '../../common/utils/date-time.util';
import { TaskResponseDto } from '../planner/dto/task-response.dto';

/** The most open tasks one message shows the model. Keeps the prompt small for a user with a long backlog. */
export const MAX_NUMBERED_TASKS = 40;

/** A change to an existing task that the app can offer for approval. Nothing is changed here. */
export interface TaskAction {
  type: 'RESCHEDULE' | 'COMPLETE';
  taskId: string;
  title: string;
  /** What the task has now: "YYYY-MM-DD", "HH:mm" and minutes before the time. */
  currentDate: string;
  currentTime: string | null;
  reminderMinutesBefore: number | null;
  /** Only what changes; null = stays as it is. Always null for `COMPLETE`. */
  newDate: string | null;
  newTime: string | null;
}

/** What the model asks for: a number from the list it was shown, never a task id. */
export type RequestedAction =
  | { type: 'RESCHEDULE'; taskNumber: number; date: string | null; time: string | null }
  | { type: 'COMPLETE'; taskNumber: number };

const taskNumber = z.number().int().min(1);

const REQUESTED_ACTION_SCHEMA = z.discriminatedUnion('type', [
  z.object({
    type: z.literal('RESCHEDULE'),
    taskNumber,
    date: z
      .string()
      .regex(DATE_PATTERN)
      .refine(isCalendarDate, 'not a real calendar date')
      .nullish()
      .transform((date) => date ?? null),
    time: z
      .string()
      .regex(TIME_PATTERN)
      .nullish()
      .transform((time) => time ?? null),
  }),
  z.object({ type: z.literal('COMPLETE'), taskNumber }),
]);

export type RequestedActionCheck =
  { requested: RequestedAction | null; problem?: undefined } | { requested: null; problem: string };

/** Checks the shape of the model's raw action. `problem` holds field names and rules only, never the model's text. */
export function checkRequestedAction(raw: unknown): RequestedActionCheck {
  if (raw === null || raw === undefined) return { requested: null };
  const parsed = REQUESTED_ACTION_SCHEMA.safeParse(raw);
  if (parsed.success) return { requested: parsed.data };
  return {
    requested: null,
    problem: parsed.error.issues
      .map((issue) => `${issue.path.join('.') || '(root)'}: ${issue.message}`)
      .join('; '),
  };
}

/**
 * The open tasks the model may pick from, in the order they are numbered (the first
 * is 1): by date and time. Of a long backlog the ones closest to
 * `today` are kept.
 */
export function numberedTasks(tasks: TaskResponseDto[], today: string): TaskResponseDto[] {
  const distance = (task: TaskResponseDto) =>
    Math.abs(Date.parse(task.dueDate) - Date.parse(today));
  return [...tasks]
    .sort((a, b) => distance(a) - distance(b))
    .slice(0, MAX_NUMBERED_TASKS)
    .sort((a, b) =>
      `${a.dueDate} ${a.dueTime ?? '99'}`.localeCompare(`${b.dueDate} ${b.dueTime ?? '99'}`),
    );
}

/** `requested` applied to the task as it is now, or null when that would change nothing. */
export function toTaskAction(requested: RequestedAction, task: TaskResponseDto): TaskAction | null {
  const current = {
    taskId: task.id,
    title: task.title,
    currentDate: task.dueDate,
    currentTime: task.dueTime,
    reminderMinutesBefore: task.reminderMinutesBefore,
  };
  if (requested.type === 'COMPLETE') {
    return { type: 'COMPLETE', ...current, newDate: null, newTime: null };
  }
  const newDate = requested.date === task.dueDate ? null : requested.date;
  const newTime = requested.time === task.dueTime ? null : requested.time;
  if (!newDate && !newTime) return null;
  return { type: 'RESCHEDULE', ...current, newDate, newTime };
}
