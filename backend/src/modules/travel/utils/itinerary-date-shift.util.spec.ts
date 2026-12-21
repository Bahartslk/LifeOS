import { toDbDate } from '../../../common/utils/date-time.util';
import { shiftItinerary } from './itinerary-date-shift.util';

const item = (id: string, date: string, taskId: string | null = null) => ({
  id,
  taskId,
  date: toDbDate(date),
});

describe('shiftItinerary', () => {
  // A three-day trip, 2027-02-27 to 2027-03-01.
  const program = [
    item('day-1', '2027-02-27'),
    item('day-2', '2027-02-28', 'task-1'),
    item('day-3', '2027-03-01'),
  ];

  it('moves every day with the start date, across a month end', () => {
    expect(shiftItinerary(program, '2027-02-27', '2027-02-28', '2027-03-02')).toEqual({
      moved: [
        { id: 'day-1', taskId: null, date: '2027-02-28' },
        { id: 'day-2', taskId: 'task-1', date: '2027-03-01' },
        { id: 'day-3', taskId: null, date: '2027-03-02' },
      ],
      outsideIds: [],
    });
  });

  it('moves backwards too', () => {
    const { moved } = shiftItinerary(program, '2027-02-27', '2027-02-20', '2027-02-22');

    expect(moved.map(({ date }) => date)).toEqual(['2027-02-20', '2027-02-21', '2027-02-22']);
  });

  it('changes nothing when only the end moves later', () => {
    expect(shiftItinerary(program, '2027-02-27', '2027-02-27', '2027-03-05')).toEqual({
      moved: [],
      outsideIds: [],
    });
  });

  it('reports the last days that no longer fit', () => {
    expect(shiftItinerary(program, '2027-02-27', '2027-02-27', '2027-02-28')).toEqual({
      moved: [],
      outsideIds: ['day-3'],
    });
    expect(shiftItinerary(program, '2027-02-27', '2027-03-01', '2027-03-01')).toEqual({
      moved: [{ id: 'day-1', taskId: null, date: '2027-03-01' }],
      outsideIds: ['day-2', 'day-3'],
    });
  });
});
