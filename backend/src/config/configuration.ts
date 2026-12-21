/**
 * Typed accessor for environment configuration, consumed via
 * `ConfigService.get<AppConfig>('...')` throughout the app. Centralizing
 * this here means no other file reads `process.env` directly, per
 * docs/12-project-architecture.md#secrets-management.
 */
export interface AppConfig {
  nodeEnv: string;
  port: number;
  database: {
    url: string;
  };
  jwt: {
    accessTokenPrivateKey: string;
    accessTokenPublicKey: string;
    accessTokenTtl: string;
    refreshTokenTtl: string;
  };
  auth: {
    bcryptSaltRounds: number;
  };
  http: {
    /**
     * Browser origins allowed to call the API cross-origin (the admin
     * panel). Empty in production means no cross-origin access at all.
     * Native mobile clients and same-origin Swagger UI are unaffected.
     */
    corsAllowedOrigins: string[];
    /**
     * How many reverse-proxy hops in front of the app to trust for the
     * client IP (`X-Forwarded-For`). Rate limiting is per IP, so behind
     * Railway's proxy this must be at least 1 — otherwise every request
     * appears to come from the proxy and all clients share one bucket.
     */
    trustProxyHops: number;
  };
  mail: {
    /** Brevo's transactional email API key. Without it, mail is only logged locally (never in production). */
    brevoApiKey: string | undefined;
    /** Sender address; must be a sender verified in Brevo. */
    fromEmail: string | undefined;
    fromName: string;
  };
  notifications: {
    /**
     * The Firebase service account key (JSON, or the JSON base64-encoded)
     * used to send push notifications through FCM. Without it, pushes are
     * only logged locally (never in production, where they are skipped).
     */
    firebaseServiceAccountJson: string | undefined;
    /** The minute-by-minute reminder scheduler. Off with REMINDER_SCHEDULER_ENABLED=false, and always in tests. */
    schedulerEnabled: boolean;
  };
  passwordReset: {
    /** How long a reset code stays valid. */
    codeTtlMinutes: number;
    /** Wrong guesses allowed per code before it stops working. */
    maxAttempts: number;
    /** Reset codes that may be requested per email address per hour. */
    emailHourlyLimit: number;
  };
  ai: {
    geminiApiKey: string | undefined;
    /** OpenRouter's own API key (Sprint 18B's second provider) — same "optional, provider just reports unavailable without it" pattern as `geminiApiKey`. */
    openRouterApiKey: string | undefined;
    /** Provider id used when no feature-specific/config-based override applies — see `AiModule`'s `ProviderRouter`. */
    defaultProvider: string;
    /** Provider ids the router is allowed to select from; a registered provider not listed here is never routed to even if available. */
    enabledProviders: string[];
    /** Ordered provider ids `ProviderRouter.resolveChain` tries, most-preferred first. */
    providerPriority: string[];
    /** Consulted by `AiFallbackExecutor` (Sprint 18B) — when true, a failed provider (after its own retries are exhausted) falls through to the next entry in `providerPriority`; when false, only the first resolved provider is ever tried. */
    fallbackEnabled: boolean;
    /** Gemini's own model id — read only by `GeminiProvider`. */
    model: string;
    /** Gemini models `GeminiProvider` tries, in order, after `model` answers 429 or 503. Each model has its own free-tier quota. */
    modelFallbacks: string[];
    /** OpenRouter's own model id (an OpenRouter model slug, e.g. `"openai/gpt-4o-mini"`) — read only by `OpenRouterProvider`. Deliberately a separate field from `model`, not a rename of it — different providers' model id namespaces mean nothing to each other. */
    openRouterModel: string;
    temperature: number;
    topP: number;
    topK: number;
    maxTokens: number;
    timeoutMs: number;
    retryCount: number;
    /** AI chat messages each user may send per day (in their own time zone); read by `AssistantChatService`. */
    chatDailyLimit: number;
    /** AI trip plans each user may generate per day (in their own time zone); read by `TripPlanService`. */
    tripPlanDailyLimit: number;
    /** AI comments on the weekly report each user may get per day (in their own time zone); read by `WeeklyReportService`. */
    weeklyCommentDailyLimit: number;
    /**
     * Raw `"feature=providerId"` pairs (e.g. `{ planner: "gemini", travel:
     * "openrouter" }`) — kept as a plain string map here since this config
     * layer never depends on a feature module's types (the same reason
     * `AiFeature`/`ProviderId` aren't imported here); `AiConfigService`
     * narrows this to `Partial<Record<AiFeature, ProviderId>>` at the AI
     * module boundary. Consulted by `ProviderRouter.resolveChain`.
     */
    featureProviderOverrides: Record<string, string>;
  };
}

/** Vite's dev and preview servers — the admin panel during local development. Never applied in production. */
const DEV_CORS_ORIGINS = ['http://localhost:5173', 'http://localhost:4173'];

/** Splits a comma-separated env var into trimmed, non-empty entries. */
function parseList(value: string | undefined, fallback: string[]): string[] {
  if (!value) return fallback;
  const items = value
    .split(',')
    .map((item) => item.trim())
    .filter((item) => item.length > 0);
  return items.length > 0 ? items : fallback;
}

/**
 * A PEM key as stored in the environment. Hosts whose dashboards keep a value
 * on one line (Render's Environment page, for one) get it with `\n` escapes
 * instead of line breaks — scripts/new-render-jwt-keys.ps1 copies it that
 * way — so the escapes are turned back into line breaks. A key that already
 * has real line breaks (a local .env) contains no `\n` text and is unchanged.
 */
function parsePemKey(value: string | undefined): string {
  return (value ?? '').replace(/\\n/g, '\n');
}

/** Parses `"key1=value1,key2=value2"` into a plain object; malformed/empty pairs are skipped rather than throwing, since this drives optional routing, not a required boot-time setting. */
function parseKeyValueMap(value: string | undefined): Record<string, string> {
  if (!value) return {};
  const entries = value
    .split(',')
    .map((pair) => pair.trim())
    .filter((pair) => pair.length > 0)
    .map((pair): [string, string] => {
      const [key, val] = pair.split('=').map((part) => part.trim());
      return [key ?? '', val ?? ''];
    })
    .filter(([key, val]) => key.length > 0 && val.length > 0);
  return Object.fromEntries(entries);
}

export default (): AppConfig => ({
  nodeEnv: process.env.NODE_ENV ?? 'development',
  port: parseInt(process.env.PORT ?? '3000', 10),
  database: {
    url: process.env.DATABASE_URL as string,
  },
  jwt: {
    accessTokenPrivateKey: parsePemKey(process.env.JWT_ACCESS_TOKEN_PRIVATE_KEY),
    accessTokenPublicKey: parsePemKey(process.env.JWT_ACCESS_TOKEN_PUBLIC_KEY),
    accessTokenTtl: process.env.JWT_ACCESS_TOKEN_TTL ?? '15m',
    refreshTokenTtl: process.env.JWT_REFRESH_TOKEN_TTL ?? '30d',
  },
  auth: {
    bcryptSaltRounds: parseInt(process.env.BCRYPT_SALT_ROUNDS ?? '12', 10),
  },
  http: {
    corsAllowedOrigins: parseList(
      process.env.CORS_ALLOWED_ORIGINS,
      process.env.NODE_ENV === 'production' ? [] : DEV_CORS_ORIGINS,
    ),
    trustProxyHops: parseInt(process.env.TRUST_PROXY_HOPS ?? '1', 10),
  },
  mail: {
    brevoApiKey: process.env.BREVO_API_KEY || undefined,
    fromEmail: process.env.MAIL_FROM_EMAIL || undefined,
    fromName: process.env.MAIL_FROM_NAME || 'LifeOS',
  },
  notifications: {
    firebaseServiceAccountJson: process.env.FIREBASE_SERVICE_ACCOUNT_JSON || undefined,
    schedulerEnabled:
      process.env.NODE_ENV !== 'test' && process.env.REMINDER_SCHEDULER_ENABLED !== 'false',
  },
  passwordReset: {
    codeTtlMinutes: parseInt(process.env.PASSWORD_RESET_CODE_TTL_MINUTES ?? '15', 10),
    maxAttempts: parseInt(process.env.PASSWORD_RESET_MAX_ATTEMPTS ?? '5', 10),
    emailHourlyLimit: parseInt(process.env.PASSWORD_RESET_EMAIL_HOURLY_LIMIT ?? '3', 10),
  },
  ai: {
    geminiApiKey: process.env.GEMINI_API_KEY,
    openRouterApiKey: process.env.OPENROUTER_API_KEY,
    defaultProvider: process.env.AI_DEFAULT_PROVIDER ?? 'gemini',
    enabledProviders: parseList(process.env.AI_ENABLED_PROVIDERS, ['gemini', 'openrouter']),
    providerPriority: parseList(process.env.AI_PROVIDER_PRIORITY, ['gemini', 'openrouter']),
    fallbackEnabled: (process.env.AI_FALLBACK_ENABLED ?? 'false') === 'true',
    model: process.env.AI_MODEL ?? 'gemini-3.5-flash',
    modelFallbacks: parseList(process.env.AI_MODEL_FALLBACKS, [
      'gemini-2.5-flash',
      'gemini-3.5-flash-lite',
    ]),
    openRouterModel: process.env.AI_OPENROUTER_MODEL ?? 'openai/gpt-4o-mini',
    temperature: parseFloat(process.env.AI_TEMPERATURE ?? '0.7'),
    topP: parseFloat(process.env.AI_TOP_P ?? '0.95'),
    topK: parseInt(process.env.AI_TOP_K ?? '40', 10),
    maxTokens: parseInt(process.env.AI_MAX_TOKENS ?? '1024', 10),
    timeoutMs: parseInt(process.env.AI_TIMEOUT_MS ?? '15000', 10),
    retryCount: parseInt(process.env.AI_RETRY_COUNT ?? '2', 10),
    chatDailyLimit: parseInt(process.env.AI_CHAT_DAILY_LIMIT ?? '5', 10),
    tripPlanDailyLimit: parseInt(process.env.AI_TRIP_PLAN_DAILY_LIMIT ?? '3', 10),
    weeklyCommentDailyLimit: parseInt(process.env.AI_WEEKLY_COMMENT_DAILY_LIMIT ?? '3', 10),
    featureProviderOverrides: parseKeyValueMap(process.env.AI_FEATURE_PROVIDER_OVERRIDES),
  },
});
