import { mkdirSync, writeFileSync } from 'fs';
import { join } from 'path';
import { NotFoundException } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { Test } from '@nestjs/testing';
import configuration from '../../src/config/configuration';
import { AiCapabilityService } from '../../src/modules/ai/capabilities/ai-capability.service';
import { AiConfigService } from '../../src/modules/ai/config/ai-config.service';
import { AI_PROVIDERS } from '../../src/modules/ai/constants/ai.constants';
import { ContextBuilder } from '../../src/modules/ai/context/context-builder.service';
import { ProviderRateLimitException } from '../../src/modules/ai/exceptions/ai.exceptions';
import { PromptBuilder } from '../../src/modules/ai/prompt/prompt-builder.service';
import { GeminiProvider } from '../../src/modules/ai/providers/gemini/gemini.provider';
import { ProviderRegistry } from '../../src/modules/ai/registry/provider-registry.service';
import { ProviderRouter } from '../../src/modules/ai/router/provider-router.service';
import { AiFallbackExecutor } from '../../src/modules/ai/service/ai-fallback.executor';
import { AiRetryExecutor } from '../../src/modules/ai/service/ai-retry.executor';
import { AiService } from '../../src/modules/ai/service/ai.service';
import { AssistantChatService } from '../../src/modules/assistant-chat/assistant-chat.service';
import { ChatResponseDto } from '../../src/modules/assistant-chat/dto/chat-response.dto';
import { ChatUsageRepository } from '../../src/modules/assistant-chat/repositories/chat-usage.repository';
import { PlannerService } from '../../src/modules/planner/planner.service';
import { TravelService } from '../../src/modules/travel/travel.service';
import { UsersService } from '../../src/modules/users/users.service';
import {
  EVAL_CASES,
  EVAL_NOW,
  EVAL_TASKS,
  EVAL_TIME_ZONE,
  EVAL_TODAY,
  EvalCase,
  Expected,
} from './chat-eval.cases';

/**
 * Measures how well the chat understands adding, moving and completing tasks:
 *
 *   npm run eval:chat                     # all 20 messages, 20 Gemini requests
 *   npm run eval:chat -- --only=4,13      # some of them
 *   npm run eval:chat -- --model=<name>   # another model than AI_MODEL
 *
 * It spends real Gemini quota with the key in `.env`, so it is run by hand
 * only: neither `npm test` nor CI picks it up. The real chat service, prompt
 * and checks run on invented tasks in memory and a fixed clock. No database
 * module is loaded, so nothing can be written.
 *
 * Only one model is asked (no fallback), so a score belongs to one model. A
 * used-up quota stops the run, and so do two failures in a row. Unanswered messages are reported apart from
 * wrong ones. Results are saved after every message in `test/eval/results/`.
 */

/** The free tier allows few requests a minute, so there is a pause before each one. */
const PAUSE_MS = 13_000;
/** A hard stop, whatever the code above it does. */
const MAX_REQUESTS = EVAL_CASES.length;
/** An overloaded model rarely recovers within a run, and every try costs a request. */
const MAX_FAILURES_IN_A_ROW = 2;
const GEMINI_HOST = 'generativelanguage.googleapis.com';
const USER_ID = 'eval-user';

type Outcome = 'correct' | 'wrong' | 'no answer';
interface Result {
  id: number;
  category: string;
  message: string;
  outcome: Outcome;
  why?: string;
  reply?: string;
  card?: unknown;
}

function option(name: string): string | undefined {
  const prefix = `--${name}=`;
  return process.argv.find((arg) => arg.startsWith(prefix))?.slice(prefix.length);
}

/** Every "now" in the app becomes `EVAL_NOW`; other dates work as usual. */
function fixClock(): void {
  const RealDate = Date;
  const now = RealDate.parse(EVAL_NOW);
  globalThis.Date = new Proxy(RealDate, {
    construct: (target, args) =>
      args.length === 0 ? new target(now) : Reflect.construct(target, args),
    get: (target, key) => (key === 'now' ? () => now : Reflect.get(target, key)),
  });
}

/** Counts the requests that really go out, keeps the last HTTP status, and refuses any other host. */
function watchRequests(): { count: number; lastStatus: number | null } {
  const watched: { count: number; lastStatus: number | null } = { count: 0, lastStatus: null };
  const realFetch = globalThis.fetch;
  globalThis.fetch = async (input, init) => {
    const url = new URL(input instanceof Request ? input.url : input);
    if (url.hostname !== GEMINI_HOST) throw new Error(`Unexpected request to ${url.hostname}.`);
    if (watched.count >= MAX_REQUESTS) throw new Error(`Request limit of ${MAX_REQUESTS} reached.`);
    watched.count += 1;
    watched.lastStatus = null;
    const response = await realFetch(input, init);
    watched.lastStatus = response.status;
    return response;
  };
  return watched;
}

const planner = {
  getDashboard: async () => ({
    overdueTasks: EVAL_TASKS.filter((t) => t.dueDate < EVAL_TODAY && t.status !== 'DONE'),
    todayTasks: EVAL_TASKS.filter((t) => t.dueDate === EVAL_TODAY),
    upcomingTasks: EVAL_TASKS.filter((t) => t.dueDate > EVAL_TODAY),
    completedCount: EVAL_TASKS.filter((t) => t.status === 'DONE').length,
    pendingCount: EVAL_TASKS.filter((t) => t.status !== 'DONE').length,
    progressPercentage: 10,
    highPriorityTasks: [],
    travelTasks: [],
  }),
  getTask: async (_userId: string, id: string) => {
    const task = EVAL_TASKS.find((t) => t.id === id);
    if (!task) throw new NotFoundException();
    return task;
  },
};
const travel = {
  getDashboard: async () => ({
    upcomingTrips: [],
    activeTrips: [],
    nextDestination: null,
    upcomingItineraryItems: [],
    tripCount: 0,
  }),
};
const profile = {
  id: USER_ID,
  displayName: 'Deniz',
  language: 'tr',
  timezone: EVAL_TIME_ZONE,
  themePreference: 'SYSTEM',
};
const users = { findById: async () => profile, getProfile: async () => profile };
const usage = { reserve: async () => 1, release: async () => undefined };

async function createChat(): Promise<AssistantChatService> {
  const module = await Test.createTestingModule({
    imports: [ConfigModule.forRoot({ isGlobal: true, load: [configuration] })],
    providers: [
      AiConfigService,
      GeminiProvider,
      { provide: AI_PROVIDERS, useFactory: (g: GeminiProvider) => [g], inject: [GeminiProvider] },
      ProviderRegistry,
      ProviderRouter,
      PromptBuilder,
      ContextBuilder,
      AiRetryExecutor,
      AiFallbackExecutor,
      AiService,
      AiCapabilityService,
      AssistantChatService,
      { provide: PlannerService, useValue: planner },
      { provide: TravelService, useValue: travel },
      { provide: UsersService, useValue: users },
      { provide: ChatUsageRepository, useValue: usage },
    ],
  }).compile();
  await module.init();
  return module.get(AssistantChatService);
}

/** What the user would see, in the same form as `Expected`. */
function shownCard({ suggestion, taskAction }: ChatResponseDto): Expected {
  if (taskAction?.type === 'COMPLETE') return { card: 'COMPLETE', task: taskAction.taskId };
  if (taskAction) {
    const { taskId, newDate, newTime } = taskAction;
    return { card: 'RESCHEDULE', task: taskId, date: newDate, time: newTime };
  }
  if (suggestion) {
    const { type, date, time } = suggestion;
    return { card: 'ADD', type, date, time };
  }
  return { card: 'NONE' };
}

/** The assistant only prepares; saying it did something is wrong whatever the card. */
const CLAIMS_IT_IS_DONE =
  /erteledim|güncelledim|değiştirdim|işaretledim|sildim|kaydettim|(^|\s)ekledim/i;

/** The list numbers are internal; the user never sees the list. */
const SHOWS_A_LIST_NUMBER = /\d+\s*(numaralı|nolu|no'lu)/i;

function judge(expected: Expected, response: ChatResponseDto): string | null {
  const card = shownCard(response);
  const { reply: pattern, ...expectedCard } = { reply: undefined, ...expected };
  if (JSON.stringify(card) !== JSON.stringify(expectedCard)) {
    return `expected ${JSON.stringify(expectedCard)}, got ${JSON.stringify(card)}`;
  }
  if (pattern && !pattern.test(response.reply)) return `the reply does not match ${pattern}`;
  if (CLAIMS_IT_IS_DONE.test(response.reply)) return 'the reply says it was already done';
  if (SHOWS_A_LIST_NUMBER.test(response.reply)) return 'the reply shows a list number';
  return null;
}

async function runCase(chat: AssistantChatService, item: EvalCase): Promise<Result> {
  const { id, category, message, expected } = item;
  const response = await chat.sendMessage(USER_ID, { message }, true, true);
  const why = judge(expected, response);
  return {
    id,
    category,
    message,
    outcome: why ? 'wrong' : 'correct',
    ...(why && { why }),
    reply: response.reply,
    card: shownCard(response),
  };
}

async function main(): Promise<void> {
  const startedAt = new Date().toISOString();
  const only = option('only')?.split(',').map(Number);
  const cases = EVAL_CASES.filter(({ id }) => !only || only.includes(id));

  const model = option('model');
  if (model) process.env.AI_MODEL = model;
  const chosen = await Test.createTestingModule({
    imports: [ConfigModule.forRoot({ load: [configuration] })],
    providers: [AiConfigService],
  }).compile();
  const modelName = chosen.get(AiConfigService).model;
  // Repeating the model leaves a chain of one: a fallback would mix two models in one score.
  process.env.AI_MODEL_FALLBACKS = modelName;

  fixClock();
  const requests = watchRequests();
  const chat = await createChat();

  const folder = join(__dirname, 'results');
  mkdirSync(folder, { recursive: true });
  const file = join(folder, `${startedAt.replace(/[:.]/g, '-')}.json`);
  const results: Result[] = [];
  let quotaUsedUp = false;
  let failuresInARow = 0;

  for (const [index, item] of cases.entries()) {
    if (index > 0) await new Promise((resolve) => setTimeout(resolve, PAUSE_MS));
    try {
      results.push(await runCase(chat, item));
      failuresInARow = 0;
    } catch (error) {
      const { id, category, message } = item;
      const status = requests.lastStatus ?? 'none';
      const why = `HTTP ${status}: ${error instanceof Error ? error.message : 'unknown error'}`;
      results.push({ id, category, message, outcome: 'no answer', why });
      failuresInARow += 1;
      quotaUsedUp = error instanceof ProviderRateLimitException;
    }
    const last = results[results.length - 1];
    console.log(`${last.id}. ${last.outcome} | ${last.message}${last.why ? ` | ${last.why}` : ''}`);
    writeFileSync(
      file,
      JSON.stringify({ startedAt, model: modelName, requests: requests.count, results }, null, 2),
    );
    if (quotaUsedUp || failuresInARow >= MAX_FAILURES_IN_A_ROW) break;
  }

  const count = (outcome: Outcome) => results.filter((r) => r.outcome === outcome).length;
  console.log(`\nModel: ${modelName} | Gemini requests: ${requests.count}`);
  console.log(`Correct: ${count('correct')} / ${count('correct') + count('wrong')} answered`);
  console.log(`No answer (not counted as wrong): ${count('no answer')}`);
  console.log(
    `Not asked: ${cases.length - results.length}${quotaUsedUp ? ' (quota used up)' : ''}`,
  );
  console.log(`Saved: ${file}`);
}

void main();
