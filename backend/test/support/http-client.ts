import { AddressInfo } from 'net';
import { NestExpressApplication } from '@nestjs/platform-express';

export interface HttpResult {
  status: number;
  /** Response headers, lower-cased names. */
  headers: Record<string, string>;
  /** Parsed JSON body, or `undefined` when the response has none. */
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  body: any;
}

export interface HttpRequestOptions {
  /** Sent as `Authorization: Bearer <token>`. */
  token?: string;
  headers?: Record<string, string>;
  body?: unknown;
}

export interface HttpClient {
  get(path: string, options?: HttpRequestOptions): Promise<HttpResult>;
  post(path: string, options?: HttpRequestOptions): Promise<HttpResult>;
  patch(path: string, options?: HttpRequestOptions): Promise<HttpResult>;
  put(path: string, options?: HttpRequestOptions): Promise<HttpResult>;
  delete(path: string, options?: HttpRequestOptions): Promise<HttpResult>;
  options(path: string, options?: HttpRequestOptions): Promise<HttpResult>;
}

/** Talks to a listening app over real HTTP, with Node's built-in `fetch`. */
export function createHttpClient(app: NestExpressApplication): HttpClient {
  const address = app.getHttpServer().address() as AddressInfo;
  const baseUrl = `http://127.0.0.1:${address.port}`;

  const send = async (
    method: string,
    path: string,
    options: HttpRequestOptions = {},
  ): Promise<HttpResult> => {
    const response = await fetch(baseUrl + path, {
      method,
      headers: {
        ...(options.body === undefined ? {} : { 'Content-Type': 'application/json' }),
        ...(options.token ? { Authorization: `Bearer ${options.token}` } : {}),
        ...options.headers,
      },
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
    const text = await response.text();
    return {
      status: response.status,
      headers: Object.fromEntries(response.headers.entries()),
      body: text ? JSON.parse(text) : undefined,
    };
  };

  return {
    get: (path, options) => send('GET', path, options),
    post: (path, options) => send('POST', path, options),
    patch: (path, options) => send('PATCH', path, options),
    put: (path, options) => send('PUT', path, options),
    delete: (path, options) => send('DELETE', path, options),
    options: (path, options) => send('OPTIONS', path, options),
  };
}
