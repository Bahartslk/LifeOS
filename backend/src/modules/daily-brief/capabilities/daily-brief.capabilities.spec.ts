import {
  DAILY_BRIEF_RULES,
  DAILY_MOTIVATION,
  DAILY_OVERVIEW,
  DAILY_PRIORITIES,
  DAILY_SUMMARY,
  PREPARATION_SUGGESTIONS,
  SCHEDULE_CONFLICTS,
  UPCOMING_RISK_ANALYSIS,
} from './daily-brief.capabilities';

describe('Daily Brief capabilities', () => {
  const capabilities = [
    DAILY_SUMMARY,
    SCHEDULE_CONFLICTS,
    PREPARATION_SUGGESTIONS,
    UPCOMING_RISK_ANALYSIS,
    DAILY_PRIORITIES,
    DAILY_MOTIVATION,
    DAILY_OVERVIEW,
  ];

  it.each(capabilities.map((capability) => [capability.id, capability]))(
    '%s ends with the shared local-time and "sen" rules',
    (_id, capability) => {
      expect(capability.basePrompt.endsWith(` ${DAILY_BRIEF_RULES}`)).toBe(true);
    },
  );

  it('the shared rules forbid suggesting past hours and "siz"', () => {
    expect(DAILY_BRIEF_RULES).toContain("Use the user's current local time given above");
    expect(DAILY_BRIEF_RULES).toContain('already passed today');
    expect(DAILY_BRIEF_RULES).toContain('address the user informally with "sen"');
    expect(DAILY_BRIEF_RULES).toContain('never with "siz"');
  });
});
