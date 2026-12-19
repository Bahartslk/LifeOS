import { AiContext } from '../types/ai-context.types';
import { BASE_SYSTEM_TEMPLATE } from './base-system.template';

function contextAt(generatedAt: string, timezone: string): AiContext {
  return {
    user: { displayName: 'Deniz' },
    preferences: { language: 'tr', timezone, themePreference: 'SYSTEM' },
    planner: null,
    travel: null,
    metadata: { userId: 'user-1', generatedAt },
    conversation: [],
  };
}

describe('BASE_SYSTEM_TEMPLATE', () => {
  it("gives today's date and the current local time in the user's timezone", () => {
    const prompt = BASE_SYSTEM_TEMPLATE.renderSystem(
      contextAt('2026-12-19T19:00:00Z', 'Europe/Istanbul'),
    );

    expect(prompt).toContain(
      "Today's date is 2026-12-19 and the user's current local time is 22:00 (24-hour)",
    );
    expect(prompt).toContain('("Europe/Istanbul")');
  });

  it('moves to the next local day after local midnight', () => {
    const prompt = BASE_SYSTEM_TEMPLATE.renderSystem(
      contextAt('2026-12-19T21:30:00Z', 'Europe/Istanbul'),
    );

    expect(prompt).toContain(
      "Today's date is 2026-12-20 and the user's current local time is 00:30",
    );
  });
});
