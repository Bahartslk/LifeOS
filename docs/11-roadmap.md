# Roadmap

## Document Information

| Field | Value |
| --- | --- |
| Document | Roadmap |
| Status | Draft |
| Version | 1.1.0 |
| Last Updated | 2026-12-21 |
| Owner | Product & Engineering |

## Table of Contents

- [Purpose](#purpose)
- [Current Status](#current-status)
- [Roadmap Overview](#roadmap-overview)
- [Phases](#phases)
- [Milestones](#milestones)
- [Timeline](#timeline)
- [Notes](#notes)

## Purpose

This document sequences LifeOS's development beyond the MVP defined in [10-mvp.md](10-mvp.md), showing how the product grows from core functionality toward the full vision in [02-product-vision.md](02-product-vision.md).

## Current Status

As of 2026-12-21:

| Phase | Status | Still open |
| --- | --- | --- |
| Phase 0 — Foundation | Done | — |
| Phase 1 — MVP | Mostly done | Task lists (FR-PLANNER-02): the table exists, but there is no endpoint or screen. Adding, editing and removing single itinerary items (FR-TRAVEL-03) and changing the avatar (FR-PROFILE-02): the API supports them, the app has no screen. |
| Phase 2 — AI Depth | Mostly done | AI conversation history (FR-AI-03). |
| Phase 3 — Planning Intelligence | Mostly done | Viewing and ending single sessions (FR-PROFILE-05). |
| Phase 4 — Polish & Scale | Started | Performance measurements, wider accessibility checks and other languages. |

Built beyond the original phases: meetings and their reminders, the 08:00 morning summary, voice input in the chat, moving and completing tasks from the chat, the weekly report, task search and filters, password reset by email, in-app account deletion, the admin web panel, and end-to-end tests on a real database.

The backend runs on Render and the Android app uses it. The iOS source sets exist but have not been built or tested.

**Next, in this order:** tests on real Android phones and with a screen reader; an iOS build, with the session tokens in the Keychain; editing itinerary items in the app; conversation history, repeating tasks and task lists; trip reminders.

## Roadmap Overview

```mermaid
flowchart LR
    P0[Phase 0: Foundation] --> P1[Phase 1: MVP]
    P1 --> P2[Phase 2: AI Depth]
    P2 --> P3[Phase 3: Planning Intelligence]
    P3 --> P4[Phase 4: Polish & Scale]
```

## Phases

### Phase 0 — Foundation

- Repository, folder structure, and CI scaffolding per [13-folder-structure.md](13-folder-structure.md).
- Backend and mobile project scaffolding following [12-project-architecture.md](12-project-architecture.md).
- Docker-based local development environment (backend + PostgreSQL).

### Phase 1 — MVP

- All **Must**-priority functionality defined in [10-mvp.md](10-mvp.md) across all six modules.
- Baseline Swagger documentation for every endpoint.
- Baseline Material 3 implementation of the design system in [06-design-system.md](06-design-system.md).

### Phase 2 — AI Depth

- AI-generated trip itinerary suggestions (FR-TRAVEL-05).
- AI conversation history (FR-AI-03).
- Applying AI suggestions directly into Trip/Task records (FR-AI-04), completing the write-back flow described in [09-ai-features.md](09-ai-features.md).

### Phase 3 — Planning Intelligence

- Calendar view for tasks (FR-PLANNER-04) and task priority (FR-PLANNER-06).
- AI-assisted daily/weekly scheduling suggestions that consider both trips and tasks together, fulfilling the "intelligent scheduling" pillar of the vision statement.
- App preferences (FR-PROFILE-04) and session management (FR-PROFILE-05).

### Phase 4 — Polish & Scale

- Push notifications and deep-linking into specific trips, tasks, or AI conversations.
- Performance hardening against the targets in [08-non-functional-requirements.md](08-non-functional-requirements.md#performance).
- Expanded accessibility and localization coverage.

## Milestones

| Milestone | Phase | Definition of Done |
| --- | --- | --- |
| Dev Environment Ready | Phase 0 | A new engineer can run the backend, database, and mobile client locally following [16-development-guidelines.md](16-development-guidelines.md). |
| MVP Feature-Complete | Phase 1 | All Must-priority requirements in [07-functional-requirements.md](07-functional-requirements.md) implemented and documented in Swagger. |
| AI Write-Back Live | Phase 2 | Users can accept an AI suggestion and see it reflected as a real Trip or Task record. |
| Unified Scheduling Live | Phase 3 | The AI Assistant can produce scheduling suggestions spanning both Travel and Planner data. |
| Production Hardening Complete | Phase 4 | Non-functional targets in [08-non-functional-requirements.md](08-non-functional-requirements.md) are met and verified. |

## Timeline

Phases are sequenced by dependency, not fixed calendar dates. The work up to the internship presentation on 28 December 2026 is described in [Current Status](#current-status); what follows has no dates yet.

## Notes

**Before a Google Play release:** Google Play requires apps that let users create an account to offer, besides in-app deletion (`DELETE /api/v1/users/me`, in the Profile screen), a **web link** where a user can request account and data deletion without installing the app. Not built yet: it will be added together with the public privacy policy page if and when a store release is decided.

This roadmap reflects current product intent and will shift as the MVP surfaces real user feedback. Phase order should be revisited whenever [02-product-vision.md](02-product-vision.md) or [03-user-personas.md](03-user-personas.md) is revised.
