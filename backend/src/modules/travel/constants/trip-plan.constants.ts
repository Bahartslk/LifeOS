/**
 * Limits of an AI trip plan, shared by the request that generates it, the
 * code that trims the AI's answer, and the DTOs that save it, so a generated
 * plan can always be saved.
 */

/** Longest trip the planner covers day by day; keeps the AI answer within its token budget. */
export const TRIP_PLAN_MAX_DAYS = 14;
/** Morning, afternoon and evening. */
export const DAY_PERIODS_PER_DAY = 3;

export const TRIP_PLAN_SUMMARY_MAX_LENGTH = 1000;
/** One program suggestion, tip or budget note. */
export const TRIP_PLAN_TEXT_MAX_LENGTH = 300;
export const TRIP_PLAN_MAX_TIPS = 8;
export const TRIP_PLAN_MAX_PACKING_CATEGORIES = 8;
export const TRIP_PLAN_MAX_PACKING_ITEMS = 15;
export const TRIP_PLAN_PACKING_TEXT_MAX_LENGTH = 100;

export const TRIP_PLAN_MAX_BUDGET = 100_000_000;
export const TRIP_PLAN_CURRENCIES = ['TRY', 'USD', 'EUR', 'GBP'] as const;
export type TripPlanCurrency = (typeof TRIP_PLAN_CURRENCIES)[number];
