import { TaskResponseDto } from '../planner/dto/task-response.dto';
import {
  checkRequestedAction,
  MAX_NUMBERED_TASKS,
  numberedTasks,
  RequestedAction,
  toTaskAction,
} from './task-action';

const task = (overrides: Partial<TaskResponseDto> = {}) =>
  ({
    id: 'task-1',
    title: 'Dişçi randevusu',
    dueDate: '2026-12-21',
    dueTime: '15:00',
    reminderMinutesBefore: 30,
    ...overrides,
  }) as TaskResponseDto;

describe('checkRequestedAction', () => {
  it.each([null, undefined])('treats %s as "nothing to change", not as a problem', (raw) => {
    expect(checkRequestedAction(raw)).toEqual({ requested: null });
  });

  it('reads a move, with null for what the model left out', () => {
    expect(checkRequestedAction({ type: 'RESCHEDULE', taskNumber: 2, time: '16:00' })).toEqual({
      requested: { type: 'RESCHEDULE', taskNumber: 2, date: null, time: '16:00' },
    });
  });

  it('reads a completion and ignores anything else in it', () => {
    expect(checkRequestedAction({ type: 'COMPLETE', taskNumber: 1, date: '2026-12-22' })).toEqual({
      requested: { type: 'COMPLETE', taskNumber: 1 },
    });
  });

  it.each([
    ['deleting', { type: 'DELETE', taskNumber: 1 }, 'type'],
    ['two actions at once', [{ type: 'COMPLETE', taskNumber: 1 }], '(root)'],
    ['a missing number', { type: 'COMPLETE' }, 'taskNumber'],
    ['a task id instead of a number', { type: 'COMPLETE', taskNumber: 'task-1' }, 'taskNumber'],
    ['number 0', { type: 'COMPLETE', taskNumber: 0 }, 'taskNumber'],
    [
      'a date that does not exist',
      { type: 'RESCHEDULE', taskNumber: 1, date: '2026-02-30' },
      'date',
    ],
    ['an impossible time', { type: 'RESCHEDULE', taskNumber: 1, time: '25:00' }, 'time'],
  ])('refuses %s and names the field', (_label, raw, field) => {
    const { requested, problem } = checkRequestedAction(raw);
    expect(requested).toBeNull();
    expect(problem).toContain(field);
  });
});

describe('numberedTasks', () => {
  it('orders by date and time, with untimed tasks last in their day', () => {
    const tasks = [
      task({ id: 'c', dueTime: null }),
      task({ id: 'd', dueDate: '2026-12-22', dueTime: '08:00' }),
      task({ id: 'b', dueTime: '09:00' }),
      task({ id: 'a', dueDate: '2026-12-19', dueTime: null }),
    ];
    expect(numberedTasks(tasks, '2026-12-21').map(({ id }) => id)).toEqual(['a', 'b', 'c', 'd']);
  });

  it('keeps the tasks closest to today when there are too many', () => {
    const old = Array.from({ length: MAX_NUMBERED_TASKS }, (_, i) =>
      task({ id: `old-${i}`, dueDate: '2026-01-05' }),
    );
    const result = numberedTasks([...old, task({ id: 'today' })], '2026-12-21');
    expect(result).toHaveLength(MAX_NUMBERED_TASKS);
    expect(result[result.length - 1].id).toBe('today');
  });
});

describe('toTaskAction', () => {
  const move = (date: string | null, time: string | null): RequestedAction => ({
    type: 'RESCHEDULE',
    taskNumber: 1,
    date,
    time,
  });

  it('keeps the time when only the date was asked for, and shows both with the reminder', () => {
    expect(toTaskAction(move('2026-12-22', null), task())).toEqual({
      type: 'RESCHEDULE',
      taskId: 'task-1',
      title: 'Dişçi randevusu',
      currentDate: '2026-12-21',
      currentTime: '15:00',
      reminderMinutesBefore: 30,
      newDate: '2026-12-22',
      newTime: null,
    });
  });

  it('does not repeat a value the task already has', () => {
    expect(toTaskAction(move('2026-12-21', '16:00'), task())).toEqual(
      expect.objectContaining({ newDate: null, newTime: '16:00' }),
    );
  });

  it('is nothing when nothing would change', () => {
    expect(toTaskAction(move('2026-12-21', '15:00'), task())).toBeNull();
    expect(toTaskAction(move(null, null), task())).toBeNull();
  });

  it('completes without a new date or time', () => {
    expect(toTaskAction({ type: 'COMPLETE', taskNumber: 1 }, task())).toEqual(
      expect.objectContaining({ type: 'COMPLETE', newDate: null, newTime: null }),
    );
  });
});
