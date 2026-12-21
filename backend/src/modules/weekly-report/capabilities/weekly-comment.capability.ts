import { TaskCategory } from '@prisma/client';
import { z } from 'zod';
import { toDbDate } from '../../../common/utils/date-time.util';
import { AiCapabilityDefinition } from '../../ai/capabilities/capability.types';
import { GEMINI_PROVIDER_ID } from '../../ai/constants/ai.constants';
import { WeeklyReportResponseDto } from '../dto/weekly-report-response.dto';

export const WEEKLY_COMMENT_MAX_SENTENCES = 3;

const WEEKLY_COMMENT_SCHEMA = z.object({
  comment: z.string().trim().min(1).max(1000),
  suggestion: z.string().trim().min(1).max(500),
});
export type WeeklyCommentResult = z.infer<typeof WEEKLY_COMMENT_SCHEMA>;

/**
 * A comment on the weekly report. It loads no Planner or Travel context: the
 * model sees only the counted numbers (`buildWeeklyCommentInput`), never a
 * task's title.
 */
export const WEEKLY_COMMENT: AiCapabilityDefinition<WeeklyCommentResult> = {
  id: 'weekly-comment',
  templateId: 'general',
  feature: 'planner',
  contextScope: { includePlanner: false, includeTravel: false },
  basePrompt:
    "Comment on the caller's last 7 days of tasks for their weekly report in the LifeOS app. Rules: " +
    `1) "comment": at most ${WEEKLY_COMMENT_MAX_SENTENCES} short sentences in Turkish about what stands out, warm and honest, without blame. ` +
    '2) "suggestion": exactly one short, concrete sentence in Turkish for the coming days that follows from the numbers. ' +
    '3) Use only the numbers in the Input, as they are written: do not calculate new ones (no percentages or averages) and do not guess ' +
    'reasons, habits, feelings or task names. ' +
    '4) Address the caller informally with "sen" (e.g. "tamamladın", "başlayabilirsin"), never with "siz". ' +
    '5) Say the period as "son 7 gün", since it is not a calendar week. Suggest only things done by the caller, not app features.',
  jsonShapeInstruction: '{"comment": string, "suggestion": string}',
  outputSchema: WEEKLY_COMMENT_SCHEMA,
  preferredProvider: GEMINI_PROVIDER_ID,
  fallbackAllowed: true,
  temperature: 0.5,
  maxTokens: 500,
  // As in the chat: a hanging model is skipped, so the answer fits the app's 60 s limit.
  maxRetries: 0,
  tryNextModelOnTimeout: true,
};

const CATEGORY_LABELS: Record<TaskCategory, string> = {
  WORK: 'İş',
  PERSONAL: 'Kişisel',
  HEALTH: 'Sağlık',
  TRAVEL: 'Seyahat',
  FINANCE: 'Finans',
};

function comparison(difference: number): string {
  if (difference === 0) return 'the same number as in the 7 days before';
  return `${Math.abs(difference)} ${difference > 0 ? 'more' : 'fewer'} than in the 7 days before`;
}

/** The report's numbers as plain lines, with weekday names so the model doesn't work them out. */
export function buildWeeklyCommentInput(report: WeeklyReportResponseDto): string {
  const weekday = new Intl.DateTimeFormat('tr-TR', { weekday: 'long', timeZone: 'UTC' });
  const lastIndex = report.days.length - 1;
  const unfinishedToday = report.dueCount - report.dueCompletedCount - report.dueOverdueCount;
  return [
    `Tasks finished in the last 7 days: ${report.completedCount} (${comparison(report.completedDifference)})`,
    'Finished per day:',
    ...report.days.map(
      ({ date, completedCount }, index) =>
        `- ${weekday.format(toDbDate(date))}${index === lastIndex ? ' (bugün, not over yet)' : ''}: ${completedCount}`,
    ),
    `Tasks due in these 7 days: ${report.dueCount} (finished: ${report.dueCompletedCount}, overdue: ${report.dueOverdueCount}, due today and still open: ${unfinishedToday})`,
    `Finished by category: ${
      report.categories
        .map(({ category, completedCount }) => `${CATEGORY_LABELS[category]} ${completedCount}`)
        .join(', ') || 'none'
    }`,
  ].join('\n');
}

/** Keeps at most `max` sentences, in case the model writes more. A dot after a digit ("3. gün") ends none. */
export function firstSentences(text: string, max: number): string {
  return text
    .trim()
    .split(/(?<=[^\d\s][.!?…])\s+/)
    .slice(0, max)
    .join(' ');
}
