import { checkTaskSuggestion, NO_REMINDER } from './task-suggestion';

const VALID = {
  type: 'TASK',
  title: 'Diş randevusu',
  date: '2026-12-21',
  time: '15:00',
  reminderMinutesBefore: 30,
};

describe('checkTaskSuggestion', () => {
  it('accepts a valid suggestion and tidies the title', () => {
    expect(checkTaskSuggestion({ ...VALID, title: '  Diş \n randevusu ' })).toEqual({
      suggestion: VALID,
    });
  });

  it.each([null, undefined])('treats %s as "no suggestion", not as a problem', (raw) => {
    expect(checkTaskSuggestion(raw)).toEqual({ suggestion: null });
  });

  it.each([
    ['not mentioned', null, 0],
    ['left out', undefined, 0],
    ['explicitly none', NO_REMINDER, null],
    ['at the time', 0, 0],
  ])('reminder with a time, %s', (_label, reminderMinutesBefore, expected) => {
    const { suggestion } = checkTaskSuggestion({ ...VALID, reminderMinutesBefore });
    expect(suggestion?.reminderMinutesBefore).toBe(expected);
  });

  it('a task may have no time, and then has no reminder', () => {
    const { suggestion } = checkTaskSuggestion({ ...VALID, time: null, reminderMinutesBefore: 0 });
    expect(suggestion).toEqual({ ...VALID, time: null, reminderMinutesBefore: null });
  });

  it.each([
    ['an unknown type', { type: 'EVENT' }, 'type'],
    ['a blank title', { title: '   ' }, 'title'],
    ['a title over 200 characters', { title: 'a'.repeat(201) }, 'title'],
    ['a missing date', { date: null }, 'date'],
    ['a relative date', { date: 'yarın' }, 'date'],
    ['a date that does not exist', { date: '2026-02-30' }, 'date'],
    ['an impossible time', { time: '25:00' }, 'time'],
    ['a meeting without a time', { type: 'MEETING', time: null }, 'time'],
    ['a reminder over a day before', { reminderMinutesBefore: 2000 }, 'reminderMinutesBefore'],
    ['a negative reminder', { reminderMinutesBefore: -5 }, 'reminderMinutesBefore'],
  ])('drops %s and names the field', (_label, change, field) => {
    const { suggestion, problem } = checkTaskSuggestion({ ...VALID, ...change });
    expect(suggestion).toBeNull();
    expect(problem).toContain(field);
  });

  it('drops something that is not an object', () => {
    expect(checkTaskSuggestion('yarın 15:00').suggestion).toBeNull();
  });
});
