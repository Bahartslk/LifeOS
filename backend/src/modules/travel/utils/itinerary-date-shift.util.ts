import { ItineraryItem } from '@prisma/client';
import { fromDbDate, toDbDate } from '../../../common/utils/date-time.util';

export interface MovedItineraryItem {
  id: string;
  taskId: string | null;
  /** "YYYY-MM-DD" */
  date: string;
}

export interface ItineraryDateShift {
  /** Items that get a new date. */
  moved: MovedItineraryItem[];
  /** Items that don't fit the new dates even after moving. */
  outsideIds: string[];
}

/**
 * Where a trip's program lands when its dates change: every item moves by as
 * many days as the start date did, so the program's first day stays the
 * trip's first day. All dates are "YYYY-MM-DD".
 */
export function shiftItinerary(
  items: Pick<ItineraryItem, 'id' | 'taskId' | 'date'>[],
  previousStartDate: string,
  startDate: string,
  endDate: string,
): ItineraryDateShift {
  const shiftMs = toDbDate(startDate).getTime() - toDbDate(previousStartDate).getTime();
  const shift: ItineraryDateShift = { moved: [], outsideIds: [] };
  for (const item of items) {
    const date = fromDbDate(new Date(item.date.getTime() + shiftMs));
    if (date < startDate || date > endDate) {
      shift.outsideIds.push(item.id);
    } else if (shiftMs !== 0) {
      shift.moved.push({ id: item.id, taskId: item.taskId, date });
    }
  }
  return shift;
}
