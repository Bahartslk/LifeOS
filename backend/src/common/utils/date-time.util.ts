/**
 * Conversions between "YYYY-MM-DD" / "HH:mm" strings and the JS `Date`
 * values Prisma requires for `@db.Date`/`@db.Time` columns. Originally
 * Planner-local (`modules/planner/utils/task-date.util.ts`, matching
 * mobile's `TaskDueDate`) — promoted here in Sprint 16.0 now that Travel's
 * `Trip.startDate`/`endDate` and `ItineraryItem.date`/`startTime`/`endTime`
 * need the exact same conversions, per this project's "promote only once a
 * second feature needs the identical shape" rule.
 *
 * `DATE_PATTERN`/`TIME_PATTERN` (the validation-layer counterpart of the
 * conversions above) were promoted here in Sprint 17.5's architecture audit
 * — both regexes were independently redeclared, byte-for-byte identical, in
 * Planner's and Travel's DTOs (`CreateTaskDto`/`TaskQueryDto`,
 * `CreateTripDto`/`CreateItineraryItemDto`); a single source of truth here
 * removes that duplication per CLAUDE.md's "avoid duplicated code" rule.
 */

/** "YYYY-MM-DD", validated by `@Matches` on every date-only DTO field across Planner and Travel. */
export const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

/** 24-hour "HH:mm", validated by `@Matches` on every time-only DTO field across Planner and Travel. */
export const TIME_PATTERN = /^([01]\d|2[0-3]):[0-5]\d$/;

/** Whether `value` is a real day: "2026-02-30" matches `DATE_PATTERN` but is not one. */
export function isCalendarDate(value: string): boolean {
  const date = new Date(`${value}T00:00:00.000Z`);
  return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value;
}

/** "YYYY-MM-DD" -> a `Date` at UTC midnight, the value Prisma expects for a `@db.Date` column. */
export function toDbDate(dateStr: string): Date {
  return new Date(`${dateStr}T00:00:00.000Z`);
}

/** "HH:mm" -> a `Date` on the Unix epoch date, the value Prisma expects for a `@db.Time` column. */
export function toDbTime(timeStr: string): Date {
  return new Date(`1970-01-01T${timeStr}:00.000Z`);
}

/** Inverse of `toDbDate` — extracts "YYYY-MM-DD" from a Prisma `@db.Date` value. */
export function fromDbDate(date: Date): string {
  return date.toISOString().slice(0, 10);
}

/** Inverse of `toDbTime` — extracts "HH:mm" from a Prisma `@db.Time` value, or `null`. */
export function fromDbTime(time: Date | null): string | null {
  return time ? time.toISOString().slice(11, 16) : null;
}

/**
 * The calendar date ("YYYY-MM-DD") `instant` falls on in the IANA
 * `timeZone` (e.g. "Europe/Istanbul") — the single place a server-side
 * "which day is it for this user" question is answered, shared by
 * Planner's dashboard and the AI prompt's "today's date" anchor. Assembled
 * from `formatToParts` rather than relying on a locale's output format.
 * Falls back to the UTC date if `timeZone` is not a valid IANA name
 * (defensive: `User.timezone` is DTO-validated at write time, but a date
 * lookup should never throw over it).
 */
export function dateInTimeZone(instant: Date, timeZone: string): string {
  try {
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).formatToParts(instant);
    const part = (type: Intl.DateTimeFormatPartTypes) => parts.find((p) => p.type === type)?.value;
    const year = part('year');
    const month = part('month');
    const day = part('day');
    if (year && month && day) {
      return `${year}-${month}-${day}`;
    }
  } catch {
    // Invalid IANA name — fall through to the UTC date.
  }
  return instant.toISOString().slice(0, 10);
}

/**
 * The 24-hour wall-clock time ("HH:mm") `instant` shows in the IANA
 * `timeZone`: 19:00Z is "22:00" in Europe/Istanbul. Used with
 * [dateInTimeZone] for the AI prompt's "now" anchor. Falls back to the UTC
 * time for an invalid zone name, like [dateInTimeZone].
 */
export function timeInTimeZone(instant: Date, timeZone: string): string {
  try {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone,
      hourCycle: 'h23',
      hour: '2-digit',
      minute: '2-digit',
    }).formatToParts(instant);
    const part = (type: Intl.DateTimeFormatPartTypes) => parts.find((p) => p.type === type)?.value;
    const hour = part('hour');
    const minute = part('minute');
    if (hour && minute) {
      return `${hour}:${minute}`;
    }
  } catch {
    // Invalid IANA name — fall through to the UTC time.
  }
  return instant.toISOString().slice(11, 16);
}

/**
 * Whether `value` is an IANA time zone name the runtime knows, e.g.
 * "Europe/Istanbul", "America/Argentina/Buenos_Aires", "Etc/GMT-3", "UTC",
 * "Etc/UTC" or "GMT". Checked through `Intl` itself, since every place that
 * uses `User.timezone` (see `dateInTimeZone`) goes through `Intl` too.
 * `Intl.supportedValuesOf('timeZone')` can't be used as the list: it leaves
 * out aliases such as "UTC", "Etc/UTC" and "GMT". UTC offsets like "+03:00"
 * are rejected: `Intl` accepts them, but they are not IANA names.
 */
export function isIanaTimeZone(value: unknown): value is string {
  if (typeof value !== 'string' || value.trim() !== value || !/^[A-Za-z]/.test(value)) {
    return false;
  }
  try {
    new Intl.DateTimeFormat('en-US', { timeZone: value });
    return true;
  } catch {
    return false;
  }
}

/** Today's calendar date ("YYYY-MM-DD") in `timeZone`; `now` is a parameter only so callers' tests can pin the clock. */
export function todayInTimeZone(timeZone: string, now: Date = new Date()): string {
  return dateInTimeZone(now, timeZone);
}

/** How far `instant` is ahead of UTC in `timeZone`, in milliseconds (e.g. +3 h for Europe/Istanbul). */
function timeZoneOffsetMs(instant: Date, timeZone: string): number {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone,
    hourCycle: 'h23',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).formatToParts(instant);
  const value = (type: Intl.DateTimeFormatPartTypes) =>
    Number(parts.find((p) => p.type === type)?.value);
  const asUtc = Date.UTC(
    value('year'),
    value('month') - 1,
    value('day'),
    value('hour'),
    value('minute'),
    value('second'),
  );
  return asUtc - Math.floor(instant.getTime() / 1000) * 1000;
}

/**
 * The instant a local wall-clock time happens in `timeZone`: "2026-11-02"
 * "10:00" in Europe/Istanbul is 07:00Z. Used to turn a task's
 * `dueDate`/`dueTime` (stored without a zone, meant in the user's
 * `timezone`) into the moment a reminder fires. A time skipped by a DST
 * change resolves to the instant just after the gap.
 */
export function zonedDateTimeToUtc(date: string, time: string, timeZone: string): Date {
  const [year, month, day] = date.split('-').map(Number);
  const [hour, minute] = time.split(':').map(Number);
  const wallClockAsUtc = Date.UTC(year, month - 1, day, hour, minute);
  // Two passes: the offset at the first guess can differ from the offset at
  // the real instant when a DST change lies between them.
  let instant = wallClockAsUtc - timeZoneOffsetMs(new Date(wallClockAsUtc), timeZone);
  instant = wallClockAsUtc - timeZoneOffsetMs(new Date(instant), timeZone);
  return new Date(instant);
}
