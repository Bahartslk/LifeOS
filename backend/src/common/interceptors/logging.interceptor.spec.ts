import { CallHandler, ExecutionContext, Logger } from '@nestjs/common';
import { lastValueFrom, of } from 'rxjs';
import { LoggingInterceptor } from './logging.interceptor';

describe('LoggingInterceptor', () => {
  it('logs the request without the text the user searched for', async () => {
    const log = jest.spyOn(Logger.prototype, 'log').mockImplementation();
    const http = {
      getRequest: () => ({
        method: 'GET',
        originalUrl: '/tasks?limit=5&search=%C4%B1%C5%9F%C4%B1k&sort=x',
      }),
      getResponse: () => ({ statusCode: 200 }),
    };
    const context = { switchToHttp: () => http } as unknown as ExecutionContext;
    const next: CallHandler = { handle: () => of(null) };

    await lastValueFrom(new LoggingInterceptor().intercept(context, next));

    expect(log.mock.calls[0][0]).toContain('GET /tasks?limit=5&search=***&sort=x 200');
    log.mockRestore();
  });
});
