import { ConfigService } from '@nestjs/config';
import { AppConfig } from '../../config/configuration';
import { AiCapabilityService } from '../ai/capabilities/ai-capability.service';
import { ProviderRateLimitException } from '../ai/exceptions/ai.exceptions';
import { UsersService } from '../users/users.service';
import { AssistantChatService } from './assistant-chat.service';
import {
  ASSISTANT_CHAT,
  ASSISTANT_CHAT_WITH_SUGGESTION,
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

  const service = new AssistantChatService(
    { run } as unknown as AiCapabilityService,
    { findById } as unknown as UsersService,
    { reserve, release, countUsed } as unknown as ChatUsageRepository,
    { get: () => DAILY_LIMIT } as unknown as ConfigService<AppConfig, true>,
  );
  return { service, run, reserve, release, countUsed };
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
