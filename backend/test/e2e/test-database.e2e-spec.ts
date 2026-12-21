import { DEFAULT_TEST_DATABASE_URL, requireTestDatabaseUrl } from './support/test-database';

describe('The test database check', () => {
  it.each([
    ['the default', DEFAULT_TEST_DATABASE_URL],
    ['a test database on 127.0.0.1', 'postgresql://user:secret@127.0.0.1:5432/lifeos_test'],
    ['a test database on ::1', 'postgres://user:secret@[::1]:5432/test?schema=public'],
  ])('accepts %s', (_label, url) => {
    expect(requireTestDatabaseUrl(url)).toBe(url);
  });

  it.each([
    ['the development database', 'postgresql://user:secret@localhost:5432/lifeos'],
    ['a name that only looks like "test"', 'postgresql://user:secret@localhost:5432/latest'],
    ['a remote host', 'postgresql://user:secret@db.example.com:5432/lifeos_test'],
    ['a host that starts like a local one', 'postgresql://u:secret@localhost.example.com/a_test'],
    ['a host hidden in the parameters', 'postgresql://u:secret@localhost/a_test?host=example.com'],
    ['another database server', 'mysql://user:secret@localhost/lifeos_test'],
    ['something that is not a URL', 'secret'],
  ])('refuses %s without showing the URL', (_label, url) => {
    let message = '';
    try {
      requireTestDatabaseUrl(url);
    } catch (error) {
      message = (error as Error).message;
    }
    expect(message).toMatch(/^Refusing to run/);
    expect(message).not.toMatch(/secret/);
  });
});
