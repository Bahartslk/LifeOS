/** The throwaway database of `docker compose --profile test up postgres-test -d`; not a secret. */
export const DEFAULT_TEST_DATABASE_URL =
  'postgresql://lifeos_test:lifeos_test@localhost:5433/lifeos_test';

const LOCAL_HOSTS = new Set(['localhost', '127.0.0.1', '[::1]']);

/** "test" as a word of the name: `lifeos_test` and `test-db`, but not `latest`. */
const TEST_NAME_PATTERN = /(^|[_-])test($|[_-])/i;

/**
 * The database the end-to-end tests may erase: `TEST_DATABASE_URL`, or the
 * default above. `DATABASE_URL` is deliberately never read, so the
 * development database in `.env` can't be picked up by accident.
 *
 * Throws unless the host is this machine and the database is named as a test
 * database. The message never contains the URL, which may hold a password.
 */
export function requireTestDatabaseUrl(
  value: string = process.env.TEST_DATABASE_URL || DEFAULT_TEST_DATABASE_URL,
): string {
  let url: URL;
  try {
    url = new URL(value);
  } catch {
    throw new Error('Refusing to run the end-to-end tests: TEST_DATABASE_URL is not a valid URL.');
  }
  if (!/^postgres(ql)?:$/.test(url.protocol)) {
    throw new Error('Refusing to run the end-to-end tests: TEST_DATABASE_URL is not PostgreSQL.');
  }
  // `?host=` would silently win over the host checked here.
  if (!LOCAL_HOSTS.has(url.hostname) || url.searchParams.has('host')) {
    throw new Error('Refusing to run the end-to-end tests: the database host is not local.');
  }
  if (!TEST_NAME_PATTERN.test(decodeURIComponent(url.pathname.slice(1)))) {
    throw new Error(
      'Refusing to run the end-to-end tests: the database name does not contain "test".',
    );
  }
  return value;
}
