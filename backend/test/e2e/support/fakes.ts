import { GEMINI_PROVIDER_ID } from '../../../src/modules/ai/constants/ai.constants';
import {
  AiGenerateRequest,
  AiGenerateResult,
  AiProvider,
} from '../../../src/modules/ai/interfaces/ai-provider.interface';
import { MailMessage, MailService } from '../../../src/modules/mail/mail.service';
import {
  PushMessage,
  PushSender,
  PushSendResult,
} from '../../../src/modules/notifications/push/push-sender';

/** Stands in for Gemini: answers with `answer` and remembers what it was asked. */
export class FakeAiProvider implements AiProvider {
  readonly id = GEMINI_PROVIDER_ID;
  readonly displayName = 'Fake AI';
  readonly requests: AiGenerateRequest[] = [];
  answer: unknown = { reply: 'Merhaba!', suggestion: null };

  isAvailable(): boolean {
    return true;
  }

  async generate(request: AiGenerateRequest): Promise<AiGenerateResult> {
    this.requests.push(request);
    return {
      text: JSON.stringify(this.answer),
      providerId: this.id,
      model: 'fake-model',
      usage: { estimatedInputTokens: 0, estimatedOutputTokens: 0 },
      latencyMs: 0,
    };
  }
}

/** Keeps emails instead of sending them. */
export class FakeMailService extends MailService {
  readonly sent: MailMessage[] = [];

  async send(message: MailMessage): Promise<void> {
    this.sent.push(message);
  }
}

/** Accepts push notifications without sending them. */
export class FakePushSender extends PushSender {
  readonly sent: { tokens: string[]; message: PushMessage }[] = [];

  async send(tokens: string[], message: PushMessage): Promise<PushSendResult> {
    this.sent.push({ tokens, message });
    return { sent: tokens.length, invalidTokens: [], failed: 0 };
  }
}
