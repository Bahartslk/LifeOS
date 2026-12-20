import { z } from 'zod';
import { DATE_PATTERN, TIME_PATTERN } from '../../common/utils/date-time.util';

const MAX_TITLE_LENGTH = 200;
const MAX_REMINDER_MINUTES = 1440;

/** The model writes this when the caller explicitly wants no reminder; `null` only means "not mentioned". */
export const NO_REMINDER = 'NONE';

/** A task or meeting the app can offer to save. Same limits as Planner's `CreateTaskDto`. */
export interface TaskSuggestion {
  type: 'TASK' | 'MEETING';
  title: string;
  /** "YYYY-MM-DD" */
  date: string;
  /** "HH:mm"; always set for a meeting. */
  time: string | null;
  /** Minutes before `time` (0 = at the time); null = no reminder. Always null without a time. */
  reminderMinutesBefore: number | null;
}

/** "2026-02-30" matches the pattern but is no real day. */
function isCalendarDate(value: string): boolean {
  const date = new Date(`${value}T00:00:00.000Z`);
  return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value;
}

const TASK_SUGGESTION_SCHEMA = z
  .object({
    type: z.enum(['TASK', 'MEETING']),
    title: z
      .string()
      .transform((title) => title.replace(/\s+/g, ' ').trim())
      .pipe(z.string().min(1).max(MAX_TITLE_LENGTH)),
    date: z.string().regex(DATE_PATTERN).refine(isCalendarDate, 'not a real calendar date'),
    time: z.string().regex(TIME_PATTERN).nullish(),
    reminderMinutesBefore: z
      .union([z.literal(NO_REMINDER), z.number().int().min(0).max(MAX_REMINDER_MINUTES)])
      .nullish(),
  })
  .refine((suggestion) => suggestion.type !== 'MEETING' || suggestion.time, {
    path: ['time'],
    message: 'a meeting needs a time',
  })
  .transform(({ type, title, date, time, reminderMinutesBefore }): TaskSuggestion => {
    const reminder = reminderMinutesBefore === NO_REMINDER ? null : (reminderMinutesBefore ?? 0);
    return { type, title, date, time: time ?? null, reminderMinutesBefore: time ? reminder : null };
  });

export type TaskSuggestionCheck =
  | { suggestion: TaskSuggestion | null; problem?: undefined }
  | { suggestion: null; problem: string };

/**
 * Checks the model's raw suggestion. An unusable one becomes null with a
 * `problem` (field names and rules only, never the model's text), so the
 * caller can keep the reply and drop just the suggestion.
 */
export function checkTaskSuggestion(raw: unknown): TaskSuggestionCheck {
  if (raw === null || raw === undefined) return { suggestion: null };
  const parsed = TASK_SUGGESTION_SCHEMA.safeParse(raw);
  if (parsed.success) return { suggestion: parsed.data };
  return {
    suggestion: null,
    problem: parsed.error.issues
      .map((issue) => `${issue.path.join('.') || '(root)'}: ${issue.message}`)
      .join('; '),
  };
}
