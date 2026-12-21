import { execFileSync } from 'child_process';
import { join } from 'path';
import { PrismaClient } from '@prisma/client';
import { requireTestDatabaseUrl } from './test-database';

const BACKEND_ROOT = join(__dirname, '..', '..', '..');

/**
 * Runs once before all end-to-end tests: empties the test database and builds
 * it again with the real migrations, exactly as production does
 * (`prisma migrate deploy`). Nothing is touched before the URL is checked.
 */
export default async function globalSetup(): Promise<void> {
  const databaseUrl = requireTestDatabaseUrl();

  const prisma = new PrismaClient({ datasources: { db: { url: databaseUrl } } });
  try {
    await prisma.$executeRawUnsafe('DROP SCHEMA IF EXISTS public CASCADE');
    await prisma.$executeRawUnsafe('CREATE SCHEMA public');
  } finally {
    await prisma.$disconnect();
  }

  execFileSync(process.execPath, [require.resolve('prisma/build/index.js'), 'migrate', 'deploy'], {
    cwd: BACKEND_ROOT,
    env: { ...process.env, DATABASE_URL: databaseUrl },
    stdio: ['ignore', 'ignore', 'inherit'],
  });
}
