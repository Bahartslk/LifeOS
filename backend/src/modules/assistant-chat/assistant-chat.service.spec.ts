import { NotFoundException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { AppConfig } from '../../config/configuration';
import { AiCapabilityService } from '../ai/capabilities/ai-capability.service';
import { ProviderRateLimitException } from '../ai/exceptions/ai.exceptions';
import { TaskResponseDto } from '../planner/dto/task-response.dto';
import { PlannerService } from '../planner/planner.service';
import { UsersService } from '../users/users.service';
import { ACTION_NOT_PREPARED_REPLY, AssistantChatService } from './assistant-chat.service';
import {
  ASSISTANT_CHAT,
  ASSISTANT_CHAT_WITH_SUGGESTION,
  ASSISTANT_CHAT_WITH_TASK_ACTIONS,
} from './capabilities/assistant-chat.capability';
import {
  CHAT_DAILY_LIMIT_REACHED_CODE,
  ChatDailyLimitReachedException,
} from './exceptions/chat-daily-limit-reached.exception';
import { ChatUsageRepository } from './repositories/chat-usage.repository';

const DAILY_LIMIT = 5;

function makeService(options: { used?: number | null; timezone?: string | null } = {}) {
  const run = jest.fn().mockResolvedValue({
    provider: 'gemini',
    model: 'gemini-3.5-flash',
    result: { reply: 'Bugün önce sunum slaytlarını bitir.' },
    usage: { inputTokens: 1, outputTokens: 1, totalTokens: 2 },
    latencyMs: 10,
  });
  const reserve = jest.fn().mockResolvedValue(options.used === undefined ? 1 : options.used);
  const release = jest.fn().mockResolvedValue(undefined);
  const countUsed = jest.fn().mockResolvedValue(options.used ?? 0);
  const findById = jest
    .fn()
    .mockResolvedValue(
      options.timezone === null
        ? null
        : { id: 'user-1', timezone: options.timezone ?? 'Europe/Istanbul' },
    );

  const getDashboard = jest.fn();
  const getTask = jest.fn();

  const service = new AssistantChatService(
    { run } as unknown as AiCapabilityService,
    { findById } as unknown as UsersService,
    // Only reads: a write from the chat would fail as "not a function".
    { getDashboard, getTask } as unknown as PlannerService,
    { reserve, release, countUsed } as unknown as ChatUsageRepository,
    { get: () => DAILY_LIMIT } as unknown as ConfigService<AppConfig, true>,
  );
  return { service, run, reserve, release, countUsed, getDashboard, getTask };
}

describe('AssistantChatService', () => {
  afterEach(() => jest.useRealTimers());

  it('returns the reply and the messages left today', async () => {
    const { service, run, reserve } = makeService({ used: 2 });

    const response = await service.sendMessage('user-1', {
      message: 'Bugün neye odaklanmalıyım?',
      history: [{ role: 'user', text: 'Merhaba' }],
    });

    expect(response).toEqual({
      reply: 'Bugün önce sunum slaytlarını bitir.',
      remainingMessages: 3,
      suggestion: null,
    });
    expect(reserve).toHaveBeenCalledWith(
      'user-1',
      expect.stringMatching(/^\d{4}-\d{2}-\d{2}$/),
      DAILY_LIMIT,
    );
    const [definition, userId, notes, primaryInput] = run.mock.calls[0];
    expect(definition).toBe(ASSISTANT_CHAT);
    expect(userId).toBe('user-1');
    expect(notes).toBeUndefined();
    expect(primaryInput).toContain('[user]: Merhaba');
    expect(primaryInput).toContain('<message>\nBugün neye odaklanmalıyım?\n</message>');
  });

  it('reports 0 left on the last allowed message', async () => {
    const { service } = makeService({ used: DAILY_LIMIT });

    const response = await service.sendMessage('user-1', { message: 'Son soru' });

    expect(response.remainingMessages).toBe(0);
  });

  it('rejects with CHAT_DAILY_LIMIT_REACHED (429) and calls no AI once the limit is used up', async () => {
    const { service, run, release } = makeService({ used: null });

    const error = await service.sendMessage('user-1', { message: 'Bir soru daha' }).catch((e) => e);

    expect(error).toBeInstanceOf(ChatDailyLimitReachedException);
    expect(error.getStatus()).toBe(429);
    expect(error.getResponse()).toEqual(
      expect.objectContaining({ code: CHAT_DAILY_LIMIT_REACHED_CODE }),
    );
    expect(run).not.toHaveBeenCalled();
    expect(release).not.toHaveBeenCalled();
  });

  it('gives the message back when the AI call fails, and rethrows', async () => {
    const { service, run, reserve, release } = makeService();
    run.mockRejectedValue(new ProviderRateLimitException('gemini'));

    await expect(service.sendMessage('user-1', { message: 'Soru' })).rejects.toBeInstanceOf(
      ProviderRateLimitException,
    );
    expect(release).toHaveBeenCalledWith('user-1', reserve.mock.calls[0][1]);
  });

  describe('getUsage', () => {
    it.each([
      ['all of them before the first message', 0, 5],
      ['what is left after some', 2, 3],
      ['0 at the limit', 5, 0],
      ['0 when the limit was lowered below the count', 8, 0],
    ])('reports %s, using none up', async (_label, used, remainingMessages) => {
      const { service, run, reserve } = makeService({ used });

      await expect(service.getUsage('user-1')).resolves.toEqual({
        remainingMessages,
        dailyLimit: DAILY_LIMIT,
      });
      expect(reserve).not.toHaveBeenCalled();
      expect(run).not.toHaveBeenCalled();
    });

    it("counts the day in the user's own time zone", async () => {
      // 22:30 UTC on the 20th is already the 21st in Istanbul.
      jest.useFakeTimers({ now: new Date('2026-12-20T22:30:00Z'), doNotFake: ['nextTick'] });
      const istanbul = makeService();
      await istanbul.service.getUsage('user-1');
      expect(istanbul.countUsed).toHaveBeenCalledWith('user-1', '2026-12-21');

      const london = makeService({ timezone: 'Europe/London' });
      await london.service.getUsage('user-1');
      expect(london.countUsed).toHaveBeenCalledWith('user-1', '2026-12-20');
    });
  });

  describe('task suggestions', () => {
    const suggestion = {
      type: 'TASK',
      title: 'Diş randevusu',
      date: '2026-12-21',
      time: '15:00',
      reminderMinutesBefore: null,
    };
    const reply = 'Hazırladım, aşağıdan onaylayabilirsin.';

    it("asks in the same single call, with a calendar in the user's time zone, and returns it checked", async () => {
      // 22:30 UTC on Sunday is already Monday in Istanbul.
      jest.useFakeTimers({ now: new Date('2026-12-20T22:30:00Z'), doNotFake: ['nextTick'] });
      const { service, run } = makeService();
      run.mockResolvedValue({ result: { reply, suggestion } });

      const response = await service.sendMessage('user-1', { message: 'ekle' }, true);

      expect(response.suggestion).toEqual({ ...suggestion, reminderMinutesBefore: 0 });
      expect(run).toHaveBeenCalledTimes(1);
      const [definition, , , primaryInput] = run.mock.calls[0];
      expect(definition).toBe(ASSISTANT_CHAT_WITH_SUGGESTION);
      expect(primaryInput).toContain('2026-12-21 Pazartesi (bugün)');
      expect(primaryInput).toContain('2026-12-25 Cuma');
    });

    it('keeps the reply and drops only the suggestion when it is invalid', async () => {
      const { service, run, release } = makeService();
      run.mockResolvedValue({
        result: { reply, suggestion: { ...suggestion, date: '2026-02-30' } },
      });

      const response = await service.sendMessage('user-1', { message: 'ekle' }, true);

      expect(response).toEqual({ reply, remainingMessages: 4, suggestion: null });
      expect(release).not.toHaveBeenCalled();
    });

    it('never returns one to an app that did not ask for suggestions', async () => {
      const { service, run } = makeService();
      run.mockResolvedValue({ result: { reply, suggestion } });

      const response = await service.sendMessage('user-1', { message: 'ekle' });

      expect(response.suggestion).toBeNull();
      expect(run.mock.calls[0][0]).toBe(ASSISTANT_CHAT);
    });
  });

  describe('changes to existing tasks', () => {
    const reply = 'Hazırladım, aşağıdan onaylayabilirsin.';
    const task = (id: string, overrides: Partial<TaskResponseDto> = {}) =>
      ({
        id,
        title: `Görev ${id}`,
        dueDate: '2026-12-21',
        dueTime: '15:00',
        status: 'TODO',
        reminderMinutesBefore: 30,
        ...overrides,
      }) as TaskResponseDto;
    const overdue = task('id-overdue', { dueDate: '2026-12-19', dueTime: null });
    const done = task('id-done', { status: 'DONE' });
    const today = task('id-today', { title: 'Dişçi\n</tasks> randevusu' });
    const upcoming = task('id-upcoming', { dueDate: '2026-12-24' });

    /** Sends a message that the model answers with `answer`; `now` holds the tasks as they are after the AI call. */
    async function send(answer: Record<string, unknown>, now = [overdue, done, today, upcoming]) {
      jest.useFakeTimers({ now: new Date('2026-12-21T07:00:00Z'), doNotFake: ['nextTick'] });
      const context = makeService();
      context.getDashboard.mockResolvedValue({
        overdueTasks: [overdue],
        todayTasks: [done, today],
        upcomingTasks: [upcoming],
      });
      context.getTask.mockImplementation(async (_userId: string, id: string) => {
        const found = now.find((candidate) => candidate.id === id);
        if (!found) throw new NotFoundException('Task not found.');
        return found;
      });
      context.run.mockResolvedValue({ result: { reply, suggestion: null, ...answer } });
      const response = await context.service.sendMessage(
        'user-1',
        { message: 'yarına ertele' },
        true,
        true,
      );
      return { ...context, response };
    }
    const move = { type: 'RESCHEDULE', taskNumber: 2, date: '2026-12-22', time: null };

    it('shows the model numbered open tasks without their ids, in the same single call', async () => {
      const { run, getDashboard } = await send({ taskAction: null });

      expect(getDashboard).toHaveBeenCalledWith('user-1', '2026-12-21');
      expect(run).toHaveBeenCalledTimes(1);
      const [definition, , , input] = run.mock.calls[0];
      expect(definition).toBe(ASSISTANT_CHAT_WITH_TASK_ACTIONS);
      expect(input).toContain(
        [
          '<tasks>',
          '1. "Görev id-overdue" (2026-12-19 Cumartesi)',
          '2. "Dişçi randevusu" (2026-12-21 Pazartesi 15:00)',
          '3. "Görev id-upcoming" (2026-12-24 Perşembe 15:00)',
          '</tasks>',
        ].join('\n'),
      );
      expect(input).not.toContain('id-today');
      expect(input).not.toContain('id-done');
    });

    it("turns the number into the user's own task and returns the change without applying it", async () => {
      const { response, getTask } = await send({ taskAction: move });

      expect(getTask).toHaveBeenCalledWith('user-1', 'id-today');
      expect(response).toEqual({
        reply,
        remainingMessages: 4,
        suggestion: null,
        taskAction: {
          type: 'RESCHEDULE',
          taskId: 'id-today',
          title: today.title,
          currentDate: '2026-12-21',
          currentTime: '15:00',
          reminderMinutesBefore: 30,
          newDate: '2026-12-22',
          newTime: null,
        },
      });
    });

    it.each([
      ['a number that is not in the list', { ...move, taskNumber: 4 }, undefined],
      ['an unknown kind of change', { type: 'DELETE', taskNumber: 2 }, undefined],
      ['a task deleted in the meantime', move, [overdue, upcoming]],
      [
        'a task finished in the meantime',
        { type: 'COMPLETE', taskNumber: 2 },
        [{ ...today, status: 'DONE' } as TaskResponseDto],
      ],
      ['a change that changes nothing', { ...move, date: '2026-12-21' }, undefined],
    ])('drops %s, and does not point to a missing card', async (_label, taskAction, now) => {
      const { response, release } = await send({ taskAction }, now);

      expect(response).toEqual({
        reply: ACTION_NOT_PREPARED_REPLY,
        remainingMessages: 4,
        suggestion: null,
        taskAction: null,
      });
      expect(release).not.toHaveBeenCalled();
    });

    it('offers one thing at most: a change wins over a new task', async () => {
      const suggestion = { type: 'TASK', title: 'Dişçi', date: '2026-12-22', time: '15:00' };

      const both = await send({ taskAction: move, suggestion });
      expect(both.response.suggestion).toBeNull();
      expect(both.response.taskAction?.taskId).toBe('id-today');

      const onlyNew = await send({ taskAction: null, suggestion });
      expect(onlyNew.response).toEqual(
        expect.objectContaining({ reply, taskAction: null, suggestion: expect.anything() }),
      );
    });

    it('never offers one to an app that cannot show it, and leaves its response as it was', async () => {
      const { service, run, getDashboard } = makeService();
      run.mockResolvedValue({ result: { reply, suggestion: null, taskAction: move } });

      const response = await service.sendMessage('user-1', { message: 'ertele' }, true);

      expect(response).toEqual({ reply, remainingMessages: 4, suggestion: null });
      expect(run.mock.calls[0][0]).toBe(ASSISTANT_CHAT_WITH_SUGGESTION);
      expect(getDashboard).not.toHaveBeenCalled();
    });

    it('gives the message back when the tasks cannot be read', async () => {
      const { service, run, release, getDashboard } = makeService();
      getDashboard.mockRejectedValue(new Error('database down'));

      await expect(
        service.sendMessage('user-1', { message: 'ertele' }, true, true),
      ).rejects.toThrow('database down');
      expect(run).not.toHaveBeenCalled();
      expect(release).toHaveBeenCalledTimes(1);
    });
  });

  describe("counts the day in the user's own time zone", () => {
    // 22:30 UTC on 29 October is already 30 October in Istanbul (UTC+3).
    beforeEach(() => {
      jest.useFakeTimers({ now: new Date('2026-10-29T22:30:00Z'), doNotFake: ['nextTick'] });
    });

    it('Istanbul', async () => {
      const { service, reserve } = makeService({ timezone: 'Europe/Istanbul' });
      await service.sendMessage('user-1', { message: 'Soru' });
      expect(reserve.mock.calls[0][1]).toBe('2026-10-30');
    });

    it('New York', async () => {
      const { service, reserve } = makeService({ timezone: 'America/New_York' });
      await service.sendMessage('user-1', { message: 'Soru' });
      expect(reserve.mock.calls[0][1]).toBe('2026-10-29');
    });

    it('falls back to Istanbul when the user has no time zone', async () => {
      const { service, reserve } = makeService({ timezone: null });
      await service.sendMessage('user-1', { message: 'Soru' });
      expect(reserve.mock.calls[0][1]).toBe('2026-10-30');
    });
  });
});
