import { createE2eApp, E2eApp, PASSWORD } from './support/e2e-app';

describe('Accounts and sessions (e2e)', () => {
  let app: E2eApp;

  beforeAll(async () => {
    app = await createE2eApp();
  });
  afterAll(() => app?.close());

  const refresh = (refreshToken: string) =>
    app.http.post('/api/v1/auth/refresh', { body: { refreshToken } });

  it('signs up and signs in, and stores neither the password nor the refresh token', async () => {
    const account = await app.createAccount('kayit');

    const me = await app.http.get('/api/v1/users/me', { token: account.token });
    expect(me.status).toBe(200);
    expect(me.body.data).toEqual(
      expect.objectContaining({ id: account.id, email: account.email, role: 'USER' }),
    );
    expect(me.body.data).not.toHaveProperty('passwordHash');

    const user = await app.prisma.user.findUniqueOrThrow({
      where: { id: account.id },
      include: { refreshTokens: true },
    });
    expect(user.passwordHash).toMatch(/^\$2[aby]\$/);
    expect(user.refreshTokens.length).toBeGreaterThan(0);
    expect(user.refreshTokens.map((row) => row.tokenHash)).not.toContain(account.refreshToken);
  });

  it('refuses the same email in other letter case, a wrong password and a missing token', async () => {
    const { email } = await app.createAccount('tekrar');

    const duplicate = await app.http.post('/api/v1/auth/register', {
      body: { email: email.toUpperCase(), password: PASSWORD, displayName: 'Tekrar' },
    });
    const wrongPassword = await app.http.post('/api/v1/auth/login', {
      body: { email, password: 'not-the-password' },
    });
    const noToken = await app.http.get('/api/v1/users/me');

    expect([duplicate.status, wrongPassword.status, noToken.status]).toEqual([409, 401, 401]);
  });

  it('rotates the refresh token and ends the session when the old one is used again', async () => {
    const account = await app.createAccount('yenileme');

    const renewed = await refresh(account.refreshToken);
    expect(renewed.status).toBe(200);
    const next = renewed.body.data;
    expect(next.refreshToken).not.toBe(account.refreshToken);
    expect((await app.http.get('/api/v1/users/me', { token: next.accessToken })).status).toBe(200);

    expect((await refresh(account.refreshToken)).status).toBe(401);
    // The old token may have been stolen, so its whole session is over, the new token included.
    expect((await refresh(next.refreshToken)).status).toBe(401);
  });

  it('refuses the refresh token after sign-out and leaves other sessions alone', async () => {
    const account = await app.createAccount('cikis');
    const otherDevice = await app.http.post('/api/v1/auth/login', {
      body: { email: account.email, password: PASSWORD },
    });

    const logout = await app.http.post('/api/v1/auth/logout', {
      token: account.token,
      body: { refreshToken: account.refreshToken },
    });

    expect(logout.status).toBe(200);
    expect((await refresh(account.refreshToken)).status).toBe(401);
    expect((await refresh(otherDevice.body.data.refreshToken)).status).toBe(200);
  });

  it('answers 403 to a normal user on every admin endpoint and lets an admin in', async () => {
    const account = await app.createAccount('yonetici');
    const paths = ['session', 'dashboard', 'users', `users/${account.id}`];
    const statuses = (token?: string) =>
      Promise.all(
        paths.map(async (path) => (await app.http.get(`/api/v1/admin/${path}`, { token })).status),
      );

    expect(await statuses()).toEqual([401, 401, 401, 401]);
    expect(await statuses(account.token)).toEqual([403, 403, 403, 403]);

    // No API request can grant the role; the guard reads it from the database on every request.
    await app.prisma.user.update({ where: { id: account.id }, data: { role: 'ADMIN' } });
    expect(await statuses(account.token)).toEqual([200, 200, 200, 200]);
  });
});
