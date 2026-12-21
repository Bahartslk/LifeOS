# Deployment Guide

How to deploy the backend and build a release APK that works on any Android device, on any network. Written for the internship demo and mentor testing, not a Play Store submission.

The backend runs on **Render's free plan**, defined in [`render.yaml`](../render.yaml) at the repo root (see [Render deployment](#render-deployment)). Railway was used before and is no longer in use; its steps (sections 1–4) and `backend/railway.json` are kept for reference only.

## Render deployment

Everything in `render.yaml` is on the free plan: one web service (`lifeos-backend`, from `backend/`) and one Postgres database (`lifeos-db`), both in **Frankfurt**. The region cannot be changed after creation, and the service reaches the database over Render's private network only when both are in the same region.

### What `render.yaml` sets up

| Item | Value | Why |
|---|---|---|
| Build command | `npm ci --include=dev && npm run build` | Render sets `NODE_ENV=production`, and a plain `npm ci` then skips devDependencies, where `@nestjs/cli` and `prisma` live. Measured: without `--include=dev` the build fails with `nest: not found`. `postinstall` runs `prisma generate`. |
| Start command | `npm run start:prod` | `prisma migrate deploy && node dist/main`. The free plan has no pre-deploy command, so migrations run on every start; an already-migrated database just logs `No pending migrations to apply.` |
| Health check | `/health` | Outside the `/api/v1` prefix; returns `{"status":"ok",...}`. A deploy goes live only after it answers. |
| Port | not set | Render passes `PORT` (default `10000`); `configuration.ts` reads it. |
| Node.js | `NODE_VERSION=22` | Same major as `engines.node` and CI. Render's own default (Node 24) is not used. |
| `DATABASE_URL` | from `lifeos-db` (internal connection string) | Never typed by hand. |
| Database access | `ipAllowList: []` | Only Render services can connect. See [Making an account admin](#making-an-account-admin-on-the-live-database) for the one time you need access from your machine. |

### Measured locally (Docker, Render-like limits)

Built from a clean `git archive` of `backend/` (no `.env`), run in `node:22` with `--memory=512m`, `NODE_ENV=production`, `PORT=10000` and a fresh Postgres 16:

- All 14 migrations were applied at the first start, and `/health` answered `200` on the mapped port.
- Under load (3 accounts, 75 meeting creates, 150 dashboard reads in parallel batches; all 232 requests succeeded), the Node process peaked at **~144 MiB** of 512 MiB.
- With the CPU limited to 0.1 (the free plan's share), a start took **~35 s** until `/health` answered. Render's own spin-up adds to this; Render says about one minute in total.

### First deploy (Blueprint)

1. Sign in at [render.com](https://render.com) with GitHub and allow access to this repository.
2. **New → Blueprint**, pick this repository and the branch to deploy (`master`).
3. Render reads `render.yaml` and asks for each `sync: false` variable. Enter the secrets now, using the table below. **Render asks for them only this once**: later Blueprint syncs ignore `sync: false` entries, so a secret added later must be set in the service's **Environment** page by hand.
4. Apply. Render creates the database, then builds and starts the service. Watch **Logs** for `No pending migrations` / `LifeOS API listening on port 10000`.
5. Copy the service URL from the dashboard (Render adds a suffix to the name; LifeOS production is `https://lifeos-backend-0kqm.onrender.com`) and check it:
   ```
   curl https://lifeos-backend-0kqm.onrender.com/health
   ```

Each push to `master` redeploys the service (Render's default for a Blueprint).

### Environment variables

Set by `render.yaml`, no action needed: `NODE_ENV`, `NODE_VERSION`, `DATABASE_URL`.

Entered by you in Render (`sync: false`, never stored in the repo):

| Variable | Required | Value |
|---|---|---|
| `JWT_ACCESS_TOKEN_PRIVATE_KEY` | yes | From `scripts/new-render-jwt-keys.ps1`, see [JWT keys for Render](#jwt-keys-for-render). |
| `JWT_ACCESS_TOKEN_PUBLIC_KEY` | yes | Same script, second value. |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | for push | The service account JSON of project `lifeos-15a7f`, or its base64. Without it the backend boots, but no push is sent. |
| `GEMINI_API_KEY` | for AI | The **production** Google project's key (local and production use separate keys). Without it AI features answer with an error; the rest works. |
| `BREVO_API_KEY` | for password reset | Brevo's HTTPS API key. Render blocks outbound SMTP ports (25, 465, 587) on free services; Brevo is used over HTTPS, so this is unaffected. |
| `MAIL_FROM_EMAIL` | with `BREVO_API_KEY` | The verified Brevo sender. Boot fails if the key is set without it. |
| `CORS_ALLOWED_ORIGINS` | for the admin panel | `http://localhost:5173` to use the panel from your machine. See [Admin panel against Render](#admin-panel-against-render). |

Optional, with working defaults (set in the Environment page only to change them): `JWT_ACCESS_TOKEN_TTL` (`15m`), `JWT_REFRESH_TOKEN_TTL` (`30d`), `BCRYPT_SALT_ROUNDS` (`12`), `MAIL_FROM_NAME` (`LifeOS`), `REMINDER_SCHEDULER_ENABLED` (`true`), `TRUST_PROXY_HOPS` (`1`), `THROTTLE_*`, `PASSWORD_RESET_*`, `AI_*` (daily limits `AI_CHAT_DAILY_LIMIT` `5`, `AI_TRIP_PLAN_DAILY_LIMIT` `3` and `AI_WEEKLY_COMMENT_DAILY_LIMIT` `3`; the model chain defaults to `gemini-3.5-flash` → `gemini-2.5-flash` → `gemini-3.5-flash-lite`; OpenRouter is deliberately not configured). The full list and defaults are in `backend/.env.example` and `backend/src/config/env.validation.ts`.

`TRUST_PROXY_HOPS=1` worked behind Railway. Render's docs don't say how many proxies sit in front of the app. If it is more than one, every client shares one rate-limit counter. To check: compare `req.ip` in a log line with your own public IP.

### JWT keys for Render

Render gets a **new** key pair, separate from the one in your local `backend/.env`. The Render database starts empty, so there are no existing tokens to keep valid, and a leaked local key cannot sign production tokens.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\new-render-jwt-keys.ps1
```

The script generates an RSA 2048 pair in memory and checks it by signing and verifying a test message. It never prints a key or writes one to disk. It puts the private key on the clipboard, waits for Enter, then the public key, then clears the clipboard. Entries are marked to stay out of Windows clipboard history (Win+V) and cloud clipboard sync. `backend/.env` is not read or changed.

Each key is copied as a single line with its line breaks written as `\n`, so a single-line value field cannot break it. The backend turns `\n` back into line breaks when it reads the key (`parsePemKey` in `backend/src/config/configuration.ts`). A key with real line breaks, as in a local `.env`, is read unchanged.

### Admin panel against Render

The panel is not hosted; it runs on your machine and talks to the Render backend.

1. In Render, set the service's `CORS_ALLOWED_ORIGINS` to:
   ```
   http://localhost:5173
   ```
   Saving restarts the service. Only this origin is allowed; the backend sends no credentials over CORS, and `GET /admin/session` still requires an admin token.
2. Run the panel against the live URL (PowerShell, in `admin/`):
   ```powershell
   $env:VITE_API_BASE_URL = "https://lifeos-backend-0kqm.onrender.com"; npm run dev
   ```
   The value is the origin only, without `/api/v1`. It applies to this terminal only; `admin/.env` is not needed.

### Making an account admin on the live database

No API request can change a role. The backend's CLI does it, and it is a dry run unless `--confirm` is given. The free plan has no shell on Render, so run it from your machine:

1. Register the account in the app first (the CLI only changes an existing account).
2. Database → **Info → Networking**: add your current public IP to the access control list.
3. Database → **Connect → External Database URL**: copy it. Then, in PowerShell in `backend/` (the URL goes from the clipboard into this terminal's environment and is never shown):
   ```powershell
   $env:DATABASE_URL = (Get-Clipboard) + "?sslmode=require"   # if the copied URL already has a "?", use "&sslmode=require"
   npm run admin:promote:dev -- you@example.com
   ```
   This changes nothing. Check the printed `Database:` line (host and database, no password): it must be the Render host (ending in `render.com`, database `lifeos`), not `localhost`. Check the account and role it reports.
4. Only if both are right:
   ```powershell
   npm run admin:promote:dev -- you@example.com --confirm
   ```
   It takes effect on the next request, with no sign-out needed. To undo it, use `--revoke`, dry run first.
5. Clean up: `Remove-Item Env:DATABASE_URL`, then remove your IP from the database's access control list again.

`admin:promote:dev` runs the TypeScript source through `ts-node`, so no build is needed. An already-set `DATABASE_URL` takes precedence over `backend/.env`, which is neither read for it nor changed.

### APK for the live backend

```powershell
cd mobile
.\gradlew :composeApp:assembleRelease
```

Output: `mobile/composeApp/build/outputs/apk/release/composeApp-release.apk`. `mobile/gradle.properties` sets `LIFEOS_API_BASE_URL=https://lifeos-backend-0kqm.onrender.com/api/v1`, so no extra argument is needed; section 6 covers building against another backend. For push, `mobile/composeApp/google-services.json` must be present on the machine that builds (section 9).

### Free plan limits (important for the demo)

- **Sleep:** the service spins down after 15 minutes without requests and needs about a minute to wake.
  - Measured in the app's code, not on a sleeping Render service: requests time out after 30 s (connect 15 s; AI calls 60 s). A screen opened during the wake-up shows its error state with **Tekrar dene**, and retrying after the wake-up works.
  - A timeout never signs the user out: only a refresh the backend rejects (400/401/403) ends the session. Splash reads the stored session without a network call.
  - Render shows browsers a loading page while the service wakes. Its docs don't say what an API client receives; either way the app shows its error state.
  - **Before the demo:** open `https://lifeos-backend-0kqm.onrender.com/health` in a browser two or three minutes early and wait for the JSON. Requests from the app keep it awake after that.
- **No reminders while asleep:** the reminder scheduler and the 08:00 morning summary run inside the service. While it sleeps nothing is sent. A reminder whose moment passed during sleep still goes out if the service wakes within 10 minutes (`CATCH_UP_WINDOW_MS`); older ones are skipped, never sent late. For a push demo, wake the service first and set the reminder a few minutes ahead.
- **Restarts:** Render may restart a free service at any time; with migrations on every start this is safe.
- **750 free instance hours per month** per workspace, enough for one service.
- **Database:** 1 GB, **no backups**, and it **expires 30 days after creation**. It is then inaccessible, and after a 14-day grace period it is deleted. Created today (2026-12-19), it lasts past the 28 December demo. Only one free database can be active per workspace.

## 1. Railway deployment steps (legacy, no longer in use)

1. Go to [railway.app](https://railway.app) and sign in (GitHub login is simplest, since this project is a git repo).
2. **New Project → Deploy from GitHub repo** → select this repository.
3. Railway will create a service from the repo root. Open that service's **Settings → Root Directory** and set it to:
   ```
   backend
   ```
   This repo is a monorepo (`mobile/` + `backend/`); Railway needs to know only `backend/` is the deployable service. `backend/railway.json` (already committed) takes over from there — it tells Railway to build with Nixpacks, run `npm run build`, start with `npm run start:prod`, and healthcheck `/health`. It also sets the restart policy: on failure, up to **10** restarts (raised from 3 in week 4). The backend now runs the push reminder scheduler, so a crash loop that outlasts the restart budget would leave reminders silent until someone redeploys by hand. The scheduler catches its own errors, so these restarts are only for real process crashes (e.g. the database being unreachable at boot). Railway's "Serverless" (app sleeping) must stay **off**, or the scheduler stops while the app sleeps.
4. Add a **PostgreSQL** plugin to the project (**+ New → Database → PostgreSQL**). Railway provisions it and exposes a `DATABASE_URL` variable automatically.
5. In the backend service's **Variables** tab, set every variable listed in section 2 below. For `DATABASE_URL`, reference the Postgres plugin's value: Railway lets you pick `${{Postgres.DATABASE_URL}}` from its variable-reference dropdown instead of retyping it.
6. Deploy. Railway will run (automatically, per `backend/package.json`):
   - `npm install` → triggers `postinstall` → `prisma generate`
   - `npm run build` → `nest build`
   - `npm run start:prod` → `prisma migrate deploy && node dist/main`
7. Once deployed, open the service's **Settings → Networking → Generate Domain** to get a public URL. LifeOS used a Railway domain here until December 2026; that service no longer exists. Confirm a deployment is alive with `curl https://<domain>/health`.
   Expected: `{"status":"ok","timestamp":"...","version":"0.1.0"}`.

### Node.js version

The backend's Node.js major version is pinned in `backend/package.json` under `"engines": { "node": "22.x" }`, and CI's backend job uses the same major (`.github/workflows/ci.yml`). Until this was pinned, nothing selected a version and Railway built with Node 18.20.5, which two production dependencies (`@google/genai`, `@nestjs/throttler`) do not support.

`engines.node` is the only Node setting kept in the repository. A Node version variable on the Railway service (for example `NIXPACKS_NODE_VERSION`) or the builder's own defaults can override it, so the real version must be confirmed from each deployment's logs rather than assumed:

1. Open the service's **Deployments** tab and select the deployment (match it by commit).
2. In **Build Logs**, find the Node.js and npm versions the builder installed.
3. In the same log, search for `EBADENGINE`. Each warning names the package, the Node range it requires, and the version that was used. With the pinned major there should be none.

The builder is Nixpacks (set in `backend/railway.json`), which Railway marks as deprecated. Moving to its successor is a separate, later step; it is not part of pinning the Node version. Whether a given Nixpacks release honors `22.x` is only proven by the build log above.

## 2. Environment variables (set these in Railway's Variables tab)

| Variable | Value |
|---|---|
| `NODE_ENV` | `production` |
| `DATABASE_URL` | `${{Postgres.DATABASE_URL}}` (variable reference to the Postgres plugin) |
| `JWT_ACCESS_TOKEN_PRIVATE_KEY` | Paste the PEM with real line breaks (multi-line value), **no surrounding quotes**. A `\n`-escaped single-line value also works (the backend turns `\n` back into line breaks). Railway's variable editor accepts multi-line text directly. |
| `JWT_ACCESS_TOKEN_PUBLIC_KEY` | Same — paste the matching public key PEM, real line breaks, no quotes. |
| `JWT_ACCESS_TOKEN_TTL` | `15m` (or your preferred value) |
| `JWT_REFRESH_TOKEN_TTL` | `30d` |
| `BCRYPT_SALT_ROUNDS` | `12` |
| `GEMINI_API_KEY` / `OPENROUTER_API_KEY` | Optional — leave unset if you don't need AI features working for this test; the app boots fine without them. |

Do **not** generate new JWT keys unless you want every existing local account invalidated — reuse the key pair already in your local `backend/.env` (never commit that file; it's gitignored).

`PORT` does **not** need to be set — Railway injects its own and the app already reads `process.env.PORT` (`backend/src/config/configuration.ts`).

## 3. Database setup

The Postgres plugin from step 1.4 is all you need — no manual schema setup. `prisma migrate deploy` (wired into `start:prod`) applies every migration in `backend/prisma/migrations/` against it on first boot, in order, including the initial schema and the `add_task_category` migration — creating all tables, the case-insensitive unique email index, the soft-delete partial indexes, and every foreign key exactly as they exist in local dev.

## 4. Prisma migration (already automatic — for reference)

Locally, when you change `schema.prisma`:
```
cd backend
npx prisma migrate dev --name <describe_the_change>
```
This creates a new file under `prisma/migrations/`. Commit it. The next Railway deploy picks it up automatically via `prisma migrate deploy` in `start:prod` — no manual migration step on Railway, ever.

## 5. How to build the Release APK

```
cd mobile
./gradlew :composeApp:assembleRelease
```
The release build connects to the production API on Render by default: `mobile/gradle.properties` sets `LIFEOS_API_BASE_URL=https://lifeos-backend-0kqm.onrender.com/api/v1`, which `composeApp/build.gradle.kts` writes into `BuildConfig.API_BASE_URL`.

Output: `mobile/composeApp/build/outputs/apk/release/composeApp-release.apk` — already signed (with the project's debug keystore; see section 7's note) and installable on any device via `adb install` or direct file transfer.

Only if `LIFEOS_API_BASE_URL` is missing entirely does the build fall back to an obvious placeholder URL (`https://REPLACE_WITH_DEPLOYED_BACKEND_URL/api/v1`) that won't resolve.

## 6. How to change the API URL in future

Never edit source code for this. The URL is the `LIFEOS_API_BASE_URL` Gradle property:

- **One-off build**: pass `-PLIFEOS_API_BASE_URL=https://new-url/api/v1` on the `gradlew` command line. It overrides the value in `mobile/gradle.properties` for that build only.
- **Project default**: change the `LIFEOS_API_BASE_URL` line in `mobile/gradle.properties` (currently the production API on Render). This is the value every release build uses unless overridden.
- **CI/automated builds**: set the `ORG_GRADLE_PROJECT_LIFEOS_API_BASE_URL` environment variable; Gradle exposes it as the same property.

`mobile/local.properties` is **not** read for this property.

Debug builds are unaffected by all of this — they always use `http://10.0.2.2:3000/api/v1` (the emulator's local-backend alias), matching pre-existing local dev behavior exactly.

## 7. How to publish future versions

1. Bump `versionCode` (must strictly increase) and `versionName` in `mobile/composeApp/build.gradle.kts`'s `defaultConfig`.
2. Rebuild: `./gradlew :composeApp:assembleRelease` (targets the production API on Render by default; see section 6 to point at another backend).
3. Redeploy the backend the same way as before (merge to `master` — Render redeploys on each push to it; `prisma migrate deploy` only ever applies migrations that haven't run yet, so redeploying is always safe to repeat).
4. Distribute the new APK the same way as the first one.

For an actual Play Store release later (not needed for mentor testing): generate a real upload keystore and replace `signingConfig = signingConfigs.getByName("debug")` in the release build type with a proper `signingConfigs.create("release") { ... }` referencing it — flagged directly in `build.gradle.kts` where that line lives.

## 8. Admin web panel (not deployed yet)

To use the panel from your machine against the Render backend, see [Admin panel against Render](#admin-panel-against-render) and [Making an account admin on the live database](#making-an-account-admin-on-the-live-database). The rest of this section is about hosting the panel itself.

The admin panel in `admin/` (see [`admin/README.md`](../admin/README.md)) is **not deployed**. It has been run and tested only locally, against a local backend and database. Nothing in sections 1–7 changes because of it: Railway keeps building only `backend/`.

When it is deployed, these steps are needed — each one deliberate and separate from merging code:

1. **Host the static build.** `cd admin && npm ci && npm run build` produces `admin/dist/`. Any static host works; it must serve `index.html` for unknown paths (single-page-application fallback), because routes such as `/users/<id>` exist only in the browser.
2. **Point it at the backend.** Set `VITE_API_BASE_URL` at build time to the backend origin, without `/api/v1` (for production: `https://lifeos-backend-0kqm.onrender.com`). `VITE_*` values end up in the public bundle; they are configuration, never secrets.
3. **Allow the panel's origin on the backend.** Add the panel's public URL to the backend's `CORS_ALLOWED_ORIGINS` variable (comma-separated). With `NODE_ENV=production` and this variable empty, the backend allows no cross-origin browser requests, so the panel cannot work until it is set. This is a variable change in the Render service's Environment page and restarts the backend.
4. **Grant an admin account.** No account is an admin by default and no API request can change a role. Run the backend's tool against the production database, dry run first:
   ```
   npm run admin:promote -- <email>
   npm run admin:promote -- <email> --confirm
   ```

Until steps 3 and 4 are done, production is unaffected by the panel's existence: the `/admin/*` routes answer `401`/`403` to everyone.

## 9. Push notifications (Firebase)

Firebase project `lifeos-15a7f` (Spark plan), Android app `com.lifeos.app`. Two separate keys:

- **Backend:** `FIREBASE_SERVICE_ACCOUNT_JSON` (the service account key's JSON, or base64 of it), set in `backend/.env` locally and in the Render service's Environment page. See [15-api-design.md](15-api-design.md#notifications).
- **App:** `google-services.json`, downloaded from the Firebase console (Project settings → Your apps → `com.lifeos.app`). Put it at `mobile/composeApp/google-services.json`. That path is in `.gitignore` and must never be committed. Check with `git check-ignore -v mobile/composeApp/google-services.json`.

`composeApp/build.gradle.kts` applies the Google Services Gradle plugin only when that file exists:

- With it, the APK has push.
- Without it (CI, a fresh clone), the build and the unit tests still pass, and the app runs with push off. Profile says notifications aren't available on the device, and Logcat shows one warning at start (`Firebase is not configured`).

A release APK meant to receive push must therefore be built on a machine that has the file. Debug builds behave the same way. Push needs a device or emulator image with Google Play services ("Google APIs" / "Google Play" system images).

Android delivers nothing to an app the user force-stopped (Settings → "Durmaya zorla", or `adb shell am force-stop`) until it is opened again. Swiping it away from recents is not a force stop, and pushes still arrive.
