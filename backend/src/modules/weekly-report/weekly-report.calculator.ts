import { TaskCategory } from '@prisma/client';
import { dateInTimeZone, fromDbDate, toDbDate } from '../../common/utils/date-time.util';
import { CompletedTaskInfo, DueTaskInfo } from '../planner/planner.service';
import { WeeklyReportResponseDto } from './dto/weekly-report-response.dto';

export const REPORT_DAYS = 7;

/** Fewer different tasks than this say nothing worth an AI comment. */
export const MIN_TASKS_FOR_COMMENT = 3;

/** `date` ("YYYY-MM-DD") moved by `days`; calendar days, so DST changes don't matter. */
export function shiftDate(date: string, days: number): string {
  const shifted = toDbDate(date);
  shifted.setUTCDate(shifted.getUTCDate() + days);
  return fromDbDate(shifted);
}

/**
 * Counts the 7 days ending on `today` and compares them with the 7 before.
 * A finished task belongs to the day its `completedAt` falls on in
 * `timeZone`; tasks outside the two periods are ignored.
 */
export function calculateWeeklyReport(
  completed: CompletedTaskInfo[],
  due: DueTaskInfo[],
  today: string,
  timeZone: string,
): WeeklyReportResponseDto {
  const firstDay = shiftDate(today, 1 - REPORT_DAYS);
  const previousFirstDay = shiftDate(firstDay, -REPORT_DAYS);

  const dated = completed.map((task) => ({
    ...task,
    day: dateInTimeZone(task.completedAt, timeZone),
  }));
  const current = dated.filter(({ day }) => day >= firstDay && day <= today);
  const previousCount = dated.filter(({ day }) => day >= previousFirstDay && day < firstDay).length;

  return {
    days: Array.from({ length: REPORT_DAYS }, (_, index) => {
      const date = shiftDate(firstDay, index);
      return { date, completedCount: current.filter(({ day }) => day === date).length };
    }),
    completedCount: current.length,
    completedDifference: current.length - previousCount,
    dueCount: due.length,
    dueCompletedCount: due.filter((task) => task.isDone).length,
    dueOverdueCount: due.filter((task) => !task.isDone && task.dueDate < today).length,
    categories: Object.values(TaskCategory)
      .map((category) => ({
        category,
        completedCount: current.filter((task) => task.category === category).length,
      }))
      .filter(({ completedCount }) => completedCount > 0)
      .sort((a, b) => b.completedCount - a.completedCount),
    canComment: new Set([...current, ...due].map((task) => task.id)).size >= MIN_TASKS_FOR_COMMENT,
  };
}
