import * as Joi from 'joi';

/**
 * Validates process.env at bootstrap time so the application fails fast
 * with a clear error if a required variable is missing or malformed,
 * instead of failing later with a confusing runtime error deep inside a
 * request handler.
 *
 * JWT keys are asymmetric (RS256) rather than a shared secret, per
 * docs/12-project-architecture.md#jwt-strategy — this lets any API instance
 * verify a token with only the public key, without holding the private
 * signing key, once the API scales to multiple instances
 * (docs/12-project-architecture.md#scalability--production-readiness).
 * Refresh tokens are opaque, hashed server-side (not JWTs), so they need a
 * TTL only, no signing key.
 *
 * GEMINI_API_KEY remains optional here even though Sprint 18A's `AiModule`
 * now reads it (via `AiConfigService`) — making it required would break
 * every existing dev/CI environment that boots the app without an AI key,
 * a real behavioral regression for Auth/Users/Planner/Travel this sprint
 * must not cause. Instead, `GeminiProvider.isAvailable()` returns `false`
 * without a key, and `ProviderRegistry`/`ProviderRouter` simply route
 * around an unavailable provider — the app boots fine either way; only an
 * actual `AiService.generate()` call without a configured provider fails,
 * with a clear `ProviderUnavailableException`. Every other `AI_*` variable
 * below has a safe default for the same reason — Sprint 18A adds no new
 * required configuration to the existing boot sequence.
 */
export const envValidationSchema = Joi.object({
  NODE_ENV: Joi.string().valid('development', 'test', 'production').default('development'),

  PORT: Joi.number().port().default(3000),

  // Database — consumed by PrismaService via DATABASE_URL, per
  // docs/14-database-design.md
  DATABASE_URL: Joi.string().uri().required(),

  // JWT access tokens — RS256, per docs/12-project-architecture.md#jwt-strategy
  JWT_ACCESS_TOKEN_PRIVATE_KEY: Joi.string().required(),
  JWT_ACCESS_TOKEN_PUBLIC_KEY: Joi.string().required(),
  JWT_ACCESS_TOKEN_TTL: Joi.string().default('15m'),

  // Refresh tokens — opaque, hashed server-side; TTL only
  JWT_REFRESH_TOKEN_TTL: Joi.string().default('30d'),

  // Password hashing cost factor (bcrypt), per
  // docs/12-project-architecture.md#password-hashing. Configurable rather
  // than hardcoded so it can be tuned per deployment's hardware without a
  // code change, matching the JWT TTLs above.
  BCRYPT_SALT_ROUNDS: Joi.number().integer().min(10).max(15).default(12),

  // HTTP hardening. All optional with safe defaults, so no existing
  // environment needs a new variable to boot.
  // Comma-separated browser origins allowed cross-origin (the admin panel).
  CORS_ALLOWED_ORIGINS: Joi.string().optional().allow(''),
  // Reverse-proxy hops to trust for the client IP (Railway: 1).
  TRUST_PROXY_HOPS: Joi.number().integer().min(0).max(5).default(1),
  // Requests per minute per client IP — see src/config/throttle.config.ts.
  THROTTLE_LIMIT: Joi.number().integer().min(1).default(300),
  THROTTLE_LOGIN_LIMIT: Joi.number().integer().min(1).default(10),
  THROTTLE_REGISTER_LIMIT: Joi.number().integer().min(1).default(10),
  THROTTLE_REFRESH_LIMIT: Joi.number().integer().min(1).default(30),
  THROTTLE_ACCOUNT_DELETION_LIMIT: Joi.number().integer().min(1).default(5),
  THROTTLE_PASSWORD_CHANGE_LIMIT: Joi.number().integer().min(1).default(5),
  THROTTLE_FORGOT_PASSWORD_LIMIT: Joi.number().integer().min(1).default(5),
  THROTTLE_RESET_PASSWORD_LIMIT: Joi.number().integer().min(1).default(10),
  THROTTLE_DEVICE_UNREGISTER_LIMIT: Joi.number().integer().min(1).default(10),

  // Email (password reset codes) through Brevo's HTTPS API; Railway's plan
  // blocks outbound SMTP. Optional: without BREVO_API_KEY, codes are written
  // to the log in development and test, and not sent at all in production.
  // A sender address is required as soon as a key is set.
  BREVO_API_KEY: Joi.string().optional().allow(''),
  MAIL_FROM_EMAIL: Joi.when('BREVO_API_KEY', {
    is: Joi.string().min(1).required(),
    then: Joi.string().email().required(),
    otherwise: Joi.string().email().optional().allow(''),
  }),
  MAIL_FROM_NAME: Joi.string().optional().allow(''),
  // Push notifications through Firebase Cloud Messaging (HTTPS API).
  // Optional: without a key, pushes are written to the log in development
  // and test, and skipped (with a warning) in production. The value is the
  // service account key file's JSON, as-is or base64-encoded; a malformed
  // value stops the app at startup.
  FIREBASE_SERVICE_ACCOUNT_JSON: Joi.string().optional().allow(''),
  // The minute-by-minute push reminder scheduler (on unless "false"; always off in tests).
  REMINDER_SCHEDULER_ENABLED: Joi.boolean().default(true),
  PASSWORD_RESET_CODE_TTL_MINUTES: Joi.number().integer().min(5).max(60).default(15),
  PASSWORD_RESET_MAX_ATTEMPTS: Joi.number().integer().min(1).max(10).default(5),
  PASSWORD_RESET_EMAIL_HOURLY_LIMIT: Joi.number().integer().min(1).default(3),

  // AI — Sprint 18A (AI Foundation) and Sprint 18B (First AI Capabilities).
  // GEMINI_API_KEY/OPENROUTER_API_KEY stay optional (see this file's top
  // doc comment); everything else has a safe default so an environment
  // that predates either sprint still boots unchanged.
  GEMINI_API_KEY: Joi.string().optional().allow(''),
  OPENROUTER_API_KEY: Joi.string().optional().allow(''),
  AI_DEFAULT_PROVIDER: Joi.string().default('gemini'),
  AI_ENABLED_PROVIDERS: Joi.string().optional().allow(''),
  AI_PROVIDER_PRIORITY: Joi.string().optional().allow(''),
  AI_FALLBACK_ENABLED: Joi.boolean().default(false),
  AI_MODEL: Joi.string().default('gemini-3.5-flash'),
  AI_MODEL_FALLBACKS: Joi.string().optional().allow(''),
  AI_OPENROUTER_MODEL: Joi.string().default('openai/gpt-4o-mini'),
  AI_TEMPERATURE: Joi.number().min(0).max(2).default(0.7),
  AI_TOP_P: Joi.number().min(0).max(1).default(0.95),
  AI_TOP_K: Joi.number().integer().min(1).default(40),
  AI_MAX_TOKENS: Joi.number().integer().min(1).default(1024),
  AI_TIMEOUT_MS: Joi.number().integer().min(1000).default(15000),
  AI_RETRY_COUNT: Joi.number().integer().min(0).max(5).default(2),
  AI_CHAT_DAILY_LIMIT: Joi.number().integer().min(1).max(1000).default(5),
  AI_TRIP_PLAN_DAILY_LIMIT: Joi.number().integer().min(1).max(1000).default(3),
  AI_WEEKLY_COMMENT_DAILY_LIMIT: Joi.number().integer().min(1).max(1000).default(3),
  // "feature=providerId,feature2=providerId2" — see ProviderRouter.resolveChain.
  AI_FEATURE_PROVIDER_OVERRIDES: Joi.string().optional().allow(''),
});
