import { generateKeyPairSync, sign, verify } from 'crypto';
import configuration from './configuration';

describe('jwt key configuration', () => {
  const KEYS = ['JWT_ACCESS_TOKEN_PRIVATE_KEY', 'JWT_ACCESS_TOKEN_PUBLIC_KEY'] as const;
  const saved: Record<string, string | undefined> = {};
  const { privateKey, publicKey } = generateKeyPairSync('rsa', {
    modulusLength: 2048,
    publicKeyEncoding: { type: 'spki', format: 'pem' },
    privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
  });
  const escape = (pem: string) => pem.replace(/\n/g, '\\n');

  beforeEach(() => KEYS.forEach((key) => (saved[key] = process.env[key])));
  afterEach(() =>
    KEYS.forEach((key) =>
      saved[key] === undefined ? delete process.env[key] : (process.env[key] = saved[key]),
    ),
  );

  it('keeps a key with real line breaks unchanged', () => {
    process.env.JWT_ACCESS_TOKEN_PRIVATE_KEY = privateKey;
    process.env.JWT_ACCESS_TOKEN_PUBLIC_KEY = publicKey;

    expect(configuration().jwt.accessTokenPrivateKey).toBe(privateKey);
    expect(configuration().jwt.accessTokenPublicKey).toBe(publicKey);
  });

  it('turns a single-line key with \\n escapes back into a working PEM', () => {
    process.env.JWT_ACCESS_TOKEN_PRIVATE_KEY = escape(privateKey);
    process.env.JWT_ACCESS_TOKEN_PUBLIC_KEY = escape(publicKey);
    expect(process.env.JWT_ACCESS_TOKEN_PRIVATE_KEY).not.toContain('\n');

    const { accessTokenPrivateKey, accessTokenPublicKey } = configuration().jwt;
    expect(accessTokenPrivateKey).toBe(privateKey);
    expect(accessTokenPublicKey).toBe(publicKey);

    const message = Buffer.from('lifeos');
    const signature = sign('sha256', message, accessTokenPrivateKey);
    expect(verify('sha256', message, accessTokenPublicKey, signature)).toBe(true);
  });
});
