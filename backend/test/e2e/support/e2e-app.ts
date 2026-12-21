import { generateKeyPairSync, randomUUID } from 'crypto';
import { ConfigService } from '@nestjs/config';
import { NestExpressApplication } from '@nestjs/platform-express';
import { Test } from '@nestjs/testing';
import type { PrismaService } from '../../../src/prisma/prisma.service';
import { createHttpClient, HttpClient } from '../../support/http-client';
import { FakeAiProvider, FakeMailService, FakePushSender } from './fakes';
import { requireTestDatabaseUrl } from './test-database';

export const PASSWORD = 'e2e-test-password';

export interface TestAccount {
  id: string;
  email: string;
  token: string;
  refreshToken: string;
}

export interface E2eApp {
  http: HttpClient;
  prisma: PrismaService;
  ai: FakeAiProvider;
  mail: FakeMailService;
  push: FakePushSender;
  /** Signs up through the API with a unique email, then signs in. */
  createAccount(name: string): Promise<TestAccount>;
  close(): Promise<void>;
}

/**
 * Sets everything the app could otherwise take from the developer's `.env`:
 * values already in `process.env` win over that file, so real keys are
 * blanked here and the limits are fixed.
 */
function setEnvironment(): void {
  const keys = generateKeyPairSync('rsa', {
    modulusLength: 2048,
    publicKeyEncoding: { type: 'spki', format: 'pem' },
    privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
  });
  Object.assign(process.env, {
    NODE_ENV: 'test',
    DATABASE_URL: requireTestDatabaseUrl(),
    JWT_ACCESS_TOKEN_PRIVATE_KEY: keys.privateKey,
    JWT_ACCESS_TOKEN_PUBLIC_KEY: keys.publicKey,
    JWT_ACCESS_TOKEN_TTL: '15m',
    JWT_REFRESH_TOKEN_TTL: '30d',
    BCRYPT_SALT_ROUNDS: '10',
    GEMINI_API_KEY: '',
    OPENROUTER_API_KEY: '',
    BREVO_API_KEY: '',
    FIREBASE_SERVICE_ACCOUNT_JSON: '',
    AI_ENABLED_PROVIDERS: '',
    AI_PROVIDER_PRIORITY: '',
    AI_FEATURE_PROVIDER_OVERRIDES: '',
    AI_CHAT_DAILY_LIMIT: '5',
    // All requests come from one address, so the per-IP limits would only get in the way.
    THROTTLE_LIMIT: '10000',
    THROTTLE_LOGIN_LIMIT: '1000',
    THROTTLE_REGISTER_LIMIT: '1000',
    THROTTLE_REFRESH_LIMIT: '1000',
    THROTTLE_ACCOUNT_DELETION_LIMIT: '1000',
  });
}

/** A second safety net behind the fakes: a `fetch` that would leave this machine throws instead. */
function blockOutsideRequests(): () => void {
  const realFetch = globalThis.fetch;
  globalThis.fetch = (input, init) => {
    const url = new URL(input instanceof Request ? input.url : input);
    if (url.hostname !== '127.0.0.1') {
      throw new Error(`An end-to-end test tried to reach ${url.hostname}.`);
    }
    return realFetch(input, init);
  };
  return () => {
    globalThis.fetch = realFetch;
  };
}

/**
 * Boots the real `AppModule` behind the real HTTP pipeline on the real test
 * database. Only the three services that talk to the outside world are
 * replaced: Gemini, email and push.
 */
export async function createE2eApp(): Promise<E2eApp> {
  setEnvironment();
  const restoreFetch = blockOutsideRequests();

  // Imported lazily: `ConfigModule.forRoot()` reads the environment on import.
  const { AppModule } = await import('../../../src/app.module');
  const { configureApp } = await import('../../../src/app.setup');
  const { PrismaService } = await import('../../../src/prisma/prisma.service');
  const { AI_PROVIDERS } = await import('../../../src/modules/ai/constants/ai.constants');
  const { MailService } = await import('../../../src/modules/mail/mail.service');
  const { PushSender } = await import('../../../src/modules/notifications/push/push-sender');

  const ai = new FakeAiProvider();
  const mail = new FakeMailService();
  const push = new FakePushSender();
  const moduleRef = await Test.createTestingModule({ imports: [AppModule] })
    .overrideProvider(AI_PROVIDERS)
    .useValue([ai])
    .overrideProvider(MailService)
    .useValue(mail)
    .overrideProvider(PushSender)
    .useValue(push)
    .compile();

  const app = moduleRef.createNestApplication<NestExpressApplication>({ logger: false });
  configureApp(app, app.get(ConfigService));
  await app.listen(0, '127.0.0.1');
  const http = createHttpClient(app);

  return {
    http,
    prisma: app.get(PrismaService),
    ai,
    mail,
    push,
    createAccount: async (name) => {
      const email = `${name}-${randomUUID()}@example.com`;
      const registered = await http.post('/api/v1/auth/register', {
        body: { email, password: PASSWORD, displayName: name },
      });
      expect(registered.status).toBe(201);
      const login = await http.post('/api/v1/auth/login', { body: { email, password: PASSWORD } });
      expect(login.status).toBe(200);
      const { accessToken, refreshToken, user } = login.body.data;
      return { id: user.id, email, token: accessToken, refreshToken };
    },
    close: async () => {
      await app.close();
      restoreFetch();
    },
  };
}
