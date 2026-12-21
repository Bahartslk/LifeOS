# AI Features

## Document Information

| Field | Value |
| --- | --- |
| Document | AI Features |
| Status | Draft |
| Version | 1.2.0 |
| Last Updated | 2026-10-28 |
| Owner | Engineering – AI |

## Table of Contents

- [Purpose](#purpose)
- [Feature Overview](#feature-overview)
- [AI Capabilities](#ai-capabilities)
- [Data Requirements](#data-requirements)
- [Model Considerations](#model-considerations)
- [Limitations](#limitations)
- [Notes](#notes)

## Purpose

This document defines how AI, powered by the Gemini API, is integrated across LifeOS. It implements the [AI Integration Rules](../CLAUDE.md#ai-integration-rules) defined in `CLAUDE.md` and provides the detail behind the AI-related requirements in [07-functional-requirements.md](07-functional-requirements.md#ai-assistant).

## Feature Overview

AI in LifeOS is not confined to a single chat screen. It is a cross-cutting capability surfaced in five places:

| Surface | Behavior |
| --- | --- |
| AI Assistant (dedicated) | Free-form conversation with the assistant, aware of the user's trips and tasks. |
| Home Dashboard | A short highlight of what matters today (FR-HOME-03). Computed from the user's tasks and trips, not written by AI, and the app doesn't claim otherwise. |
| Weekly Report | A short comment and one suggestion on the numbers of the last 7 days, only when the user asks, see [Weekly report comment](#weekly-report-comment). |
| Travel | The AI trip planner: a whole plan generated from a form before the trip is saved (FR-TRAVEL-05), see [AI trip planner](#ai-trip-planner). |
| Planner | AI-assisted task suggestions surfaced through the AI Assistant when invoked from the Task List. |

## AI Capabilities

```mermaid
flowchart TD
    User[User Request] --> Assistant[AI Assistant Service]
    Assistant --> Templates[Prompt Template Service]
    Assistant --> Context[User Context: Trips and Tasks]
    Templates --> Gemini[Gemini API]
    Context --> Gemini
    Gemini --> Assistant
    Assistant --> Response[Structured Response]
    Response --> UseCase[Domain Use Case]
    UseCase --> UI[Presentation Layer]
```

| Capability | Description |
| --- | --- |
| Conversational assistance | Users can ask free-form questions and receive contextual answers. |
| Trip itinerary suggestions | Given a trip's destination and dates, the assistant proposes itinerary items the user can accept or discard. |
| Task-aware daily highlight | The assistant summarizes the user's day using their tasks and trips as input. |
| Suggestion application | Accepted suggestions are converted into real Trip/ItineraryItem or Task records through the normal domain use cases — never written directly by the AI layer. |

### Daily Brief on mobile

The AI Assistant screen opens with a "Günün Özeti" card built from **one** backend call, `POST /api/v1/daily-brief/overview`, which returns all four parts from a single AI request (one request instead of four keeps the card within the AI provider's free-tier quota):

| `result` field | Shown as |
| --- | --- |
| `summary` | "Bugünün odağı" (`suggestedFocus`) and "Öne çıkanlar" (`keyEvents`) |
| `priorities` | "Önerilen sıra": tasks ordered by `suggestedRank`, each with its `reason`; an empty array means there is nothing to rank today |
| `motivation` | "Günün motivasyonu" (`message`) |
| `reminders` | "Hatırlatma önerileri": each suggestion's title, reason and suggested date, with an "Ajandaya ekle" button; hidden when `null` or empty |

- The backend checks each part on its own and sends `null` for a part the AI got wrong; the other parts still show, with a note that the brief is incomplete. The card shows an error only when the request fails or all four parts are `null`. `reminders` is optional: when only it is missing, the brief still counts as complete (no note, cached for the day).
- "Ajandaya ekle" saves the suggestion as a Planner task through `AddReminderToAgendaUseCase`, which calls Planner's `CreateTaskUseCase`: due on the suggested date (today when there is none or it has passed), `MEDIUM` priority, `TRAVEL` category for travel-related suggestions and `PERSONAL` otherwise, and the reason as the description. It is a normal task: no notification is scheduled (the backend doesn't store `hasReminder` yet; push notifications are planned separately). While saving, the button shows progress; afterwards it turns into a disabled "Eklendi", also after a refresh of the brief, so the same suggestion can't be added twice. A failure shows a snackbar and the button can be tapped again. The AI itself never creates a task. The task context below the card never waits for, or depends on, the AI.
- A complete brief is cached in memory for the current day (`DailyBriefRepositoryImpl`). Switching tabs or returning to the screen does not call the AI again; the refresh button does. A partial brief is not cached, so the next load asks again.
- AI calls use a 60-second client timeout (normal requests use 30 seconds), because the backend may retry a provider and fall back to another before answering.
- The brief is a suggestion only. Its priority order never changes a task's stored priority.
- **Time of day and tone:** every AI prompt states the user's local date and current time (24-hour) in their stored time zone (`base-system` template, `v3`). Every Daily Brief capability adds two rules (`DAILY_BRIEF_RULES`): never suggest a time of day that has already passed (a brief read at 22:00 points to the rest of the evening or to tomorrow, not to "early in the day"), and address the user only with "sen", never "siz". The card is cached for the day, so a brief made in the morning keeps its morning wording until it is refreshed.
- The backend needs `GEMINI_API_KEY` (or `OPENROUTER_API_KEY`) set; without one, every part fails and the card shows its error message.

### AI chat

A short, **stateless** chat with the assistant: `POST /api/v1/ai/chat` with `{ message, history }` returns `{ reply, remainingMessages, suggestion, taskAction? }` (see [15-api-design.md](15-api-design.md#ai-chat)).

- **Stateless:** the server stores no conversation. The client sends the recent turns it wants remembered (at most 8, oldest first); the new message is at most 500 characters. Persistent conversation history (`ai_conversations`/`ai_messages`, FR-AI-03) is deferred until after the presentation.
- **Context and tone:** the shared `assistant` prompt template gives the model the user's Planner tasks and Travel trips. Replies are in Turkish and short (at most 4 sentences), and address the user informally with "sen". The assistant only suggests: it never creates, changes, completes or deletes anything itself. It only points to features the app really has today (tasks and meetings with title, description, date, time, duration, place, priority, category and a reminder notification; trips and itineraries; the agenda), never to ones it doesn't have or doesn't save yet (e.g. subtasks, repeating tasks, sharing, attachments).
- **Suggested task or meeting (`suggestion`):** when the user clearly asks to add something ("yarın 15:00'te diş randevusu ekle", or "ajandaya ekle" after talking about it), the same single AI call also prepares it: type, title, date, time and reminder. The assistant says it is prepared, never that it was added, and **the chat endpoint writes no task**; the app saves it after the user approves. For any other message it is `null`.
  - Dates are resolved in the user's own time zone: the prompt lists today and the next 14 days with their weekday names, so "cuma" is looked up, not calculated.
  - An hour from 1 to 6 without a part of the day is read as the afternoon ("yarın 3'te" is 15:00). "sabah 6", "gece 2" and "03:00" are taken as said.
  - If what to add or the day is unclear, or a meeting has no time, the assistant asks one short question and suggests nothing.
  - The server checks the suggestion (`task-suggestion.ts`, same limits as `CreateTaskDto`). An invalid one is dropped and logged without its content; the reply is kept. With a time and no reminder mentioned, the reminder is 0 (at the time); without a time there is none.
  - **Older app versions:** only an app that sends `?suggestions=true` gets suggestions. Versions without the card keep the plain chat, which explains how to add the task by hand instead of pointing to a card they can't show.
- **Moving or completing an existing task (`taskAction`):** "Dişçi randevumu yarına ertele", "toplantıyı 16.00'ya al" or "Kitap okuma görevini tamamladım" makes the same single AI call prepare one change. **The chat endpoint changes nothing**; the app applies it after the user approves.
  - **Finding the right task:** the model never sees a task id. The server lists the user's unfinished tasks with short numbers (`buildTaskList`: at most 40, the ones closest to today), the model answers with a number, and the server turns it into the task (`task-action.ts`). It then reads that task again for this user, so a number that is not in the list, or a task that was deleted or finished in the meantime, gives no card.
  - **No guessing:** if several tasks fit, the assistant asks which one; if none fits, it says so; if the new time is missing, it asks for it.
  - Only the requested part is in the change: without a new time, `newTime` is `null` and the task keeps its time. The reminder and every other field stay as they are, and the reminder moves with the new time.
  - **One thing per message:** a change and a new task are never offered together; a valid change wins.
  - When the server drops a change, a fixed sentence asking the user to say it more clearly replaces the reply, which would otherwise point to a missing card.
  - **Deleting is not possible from the chat.** The assistant says it can be done from Ajanda.
  - Task titles are quoted in a `<tasks>` block and labeled as data, so an instruction written in a title starts nothing. Whatever the model answers, only the user's approval changes a task.
  - **Older app versions** don't send `taskActions=true`: their prompt and response are the same as before.
  - How well this works is measured in [18-chat-evaluation.md](18-chat-evaluation.md).
- **Prompt injection:** the history and the new message are placed after the instructions in clearly delimited `<history>`/`<message>` blocks, labeled as quoted data, and the instructions tell the model to ignore anything in them that tries to change its rules. The block markers are stripped from the user's text, so it can't close a block and pose as instructions.
- **Daily limit:** each user may send `AI_CHAT_DAILY_LIMIT` messages a day (default 5), counted in the user's own time zone (`users.timezone`, default `Europe/Istanbul`), so the limit resets at the user's midnight. The count lives in `ai_chat_usage` (one row per user per day, no message content) and is reserved with a single atomic upsert before the AI call, so concurrent messages can't exceed the limit; if the AI call fails, the message is given back. When the limit is used up the endpoint answers `429` with `code: "CHAT_DAILY_LIMIT_REACHED"`; a `429` without that code means the AI provider's own quota is used up.
- Uses the same Gemini model chain as every other capability (see [12-project-architecture.md](12-project-architecture.md#ai-service-boundaries)). A model that hangs is not retried; the next one is asked, so an answer fits in the app's 60-second limit.

**On mobile** the chat is a separate "Sohbet" screen (`features/ai/presentation/chat`), opened from the AI Assistant tab ("Asistanla sohbet et") and from Home's "AI Asistanına Sor" quick action.

- User and assistant messages appear as bubbles. The input has a 500-character limit with a counter; "Asistan yazıyor…" shows while a reply is on its way.
- **Voice input:** the microphone in the input opens the phone's own speech screen in Turkish (`tr-TR`). The recognized text goes to the end of the input, within the 500 characters, and is never sent by itself: the user checks it and taps send.
  - `rememberVoiceInput` (`chat/voice`) is the shared interface. Android uses `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` through the Activity Result API; iOS reports "not supported" for now. `AiChatViewModel` only receives a `VoiceInputResult`.
  - Closing the speech screen keeps what was typed. If nothing was understood or the screen can't open, a short message says so.
  - The microphone is hidden on a phone without speech recognition and disabled while a message is being sent. With no messages left today it goes away with the input.
  - **Privacy:** the speech is processed by the phone's speech recognition service (usually Google's, under its own privacy terms), which may use the internet. LifeOS never receives, records or stores audio, so it doesn't ask for the microphone permission (`RECORD_AUDIO`); it only gets the text.
- The messages left today show as soon as the chat opens (`GetRemainingChatMessagesUseCase`, `GET /ai/chat/usage`: no AI call, uses no message). With none left the input is closed from the start and the example questions are hidden. If the count can't be loaded it stays hidden and the chat still works; once a message is sent, only its reply updates the count.
- The empty screen offers three example questions; tapping one sends it.
- The conversation lives only in `AiChatViewModel`, for as long as the screen is open. `SendChatMessageUseCase` sends the last 8 successful turns with each message.
- A suggested task appears as a card under the answer (`SuggestedTaskCard`) with its title, full date with weekday, time and reminder. "Ajandaya ekle" saves it through `AddSuggestedTaskUseCase` and Planner's `CreateTaskUseCase` (`MEDIUM` priority, `PERSONAL` category). The button then shows "Eklendi" and can't be used again; if saving fails, the card says so and the button can be tapped again. If the time, its reminder or the whole day has already passed, the app asks for confirmation first.
- A prepared change appears as a `TaskActionCard`: the task's name with its old and new date and time ("Şimdi" / "Yeni") and its reminder, or the task to complete, with "Onayla" and "Vazgeç". `ApplyTaskActionUseCase` applies it through Planner's `UpdateTaskUseCase` (`PATCH /planner/tasks/:id` with only the changed field) or `CompleteTaskUseCase` (`PATCH /planner/tasks/:id/complete`, which never reopens a finished task).
  - While it is saved and afterwards the button is off, so a double tap sends one request. A failed change can be tried again; for a task that was deleted in the meantime the card says so and has no buttons.
  - A new time that has passed, or whose reminder has, asks for the same confirmation as adding a task in the past.
  - Home, Ajanda and the weekly report load again when they are opened, so they show the change.
- "Düzenle" on the card opens the Create Task form filled with the suggestion; saving there also turns the card into "Eklendi".
- After the first reply the screen shows "Bugün N mesaj hakkın kaldı". When none are left (the reply's `remainingMessages` is 0, or the backend answers `CHAT_DAILY_LIMIT_REACHED`), the input is replaced by "Bugünlük mesaj hakkın doldu, yarın görüşürüz."
- A failed message stays in the list marked "Gönderilemedi", with the reason and a "Tekrar dene" button. A `429` without a code (the AI provider's quota) shows "Bugünlük yapay zeka hakkın doldu, yarın tekrar dene." and keeps the input open.
- Colors come from the theme (dark mode). Screen readers hear who wrote each bubble ("Sen: …", "Asistan: …"); the send button, counter and example questions have their own descriptions, and errors and the typing note are announced.

### AI trip planner

"AI Seyahat Planlayıcı" turns a form (city, country, dates, style, budget and currency, companions, transportation, accommodation type, notes) into a plan the user can look at before saving anything: `POST /api/v1/travel/ai/trips/preview` (see [15-api-design.md](15-api-design.md#trip-plan-preview)).

- **One AI call** returns a short summary, a morning/afternoon/evening suggestion for every day, tips, a budget split and a packing list. The call goes through the shared capability pipeline (`TRIP_PLAN_CAPABILITY`, prompt template, Zod schema).
- **Limits:** a trip may last at most 14 days. The output token limit grows with the number of days so that long plans aren't cut off; an answer that misses a day or is cut short is rejected, never shown partially. Each AI model gets 40 seconds; then the next one in the chain is tried, so the app waits up to 130 seconds.
- **What the server decides:** dates are computed by the server, not the AI. The budget split is adjusted so that its parts add up to exactly the amount the user entered.
- **Tone and honesty:** Turkish, addressing the user with "sen". The prompt forbids claiming that anything is booked, and inventing weather, prices or specific hotel names. The budget is shown as a suggested split of the user's own amount, not as real prices or spending. The app adds that the plan is a suggestion to be checked.
- **Prompt injection:** the place names and notes are passed as delimited, quoted data.
- **Daily limit:** `AI_TRIP_PLAN_DAILY_LIMIT` plans per user per day (default 3), counted in the user's time zone in `ai_trip_plan_usage`. A plan is reserved before the AI call and given back when the call fails. When used up: `429` with `code: "TRIP_PLAN_DAILY_LIMIT_REACHED"`.
- **Saving** is the user's decision: `POST /travel/trips` stores the trip, its plan (`trips.ai_plan`) and its program (itinerary items with a `day_period`) in one transaction. The AI layer never writes to the database.

**On mobile** (`features/travel`, `CreateTripViewModel`):

- The form is checked before the call, so a mistake doesn't use up a plan; taps during a running call are ignored.
- States: generating, failed (reason and "Tekrar dene"), and daily limit reached ("Bugünlük plan hakkın doldu, yarın yeniden deneyebilirsin.", no button). After a plan the screen shows how many are left today.
- There is **no fallback content**. A failed call shows an error and keeps the form; a failed "Yeniden Oluştur" also keeps the earlier plan.
- Trip details show the saved summary, program, tips, budget split and packing list. A section without data is hidden: a trip has no weather, flight or hotel information unless the user really has some. Packing ticks last only while the screen is open, which the list says.
- The cover photo is a decorative stock image.

### Weekly report comment

The weekly report (`GET /api/v1/reports/weekly`) is counted by code; AI has no part in it. On the user's tap, `POST /api/v1/reports/weekly/comment` returns a comment of at most 3 sentences and one suggestion about those numbers (see [15-api-design.md](15-api-design.md#weekly-report)).

- **Input:** the report's numbers only: finished per day, total, difference from the 7 days before, due/finished/overdue counts, and counts by category. Task titles, descriptions and trips are not sent.
- **Prompt:** Turkish, addressing the user with "sen", based only on the given numbers. The server also cuts a comment longer than 3 sentences.
- **Too little data:** with fewer than 3 different tasks finished or due in the 7 days, the AI is not called and nothing is used up; the report says so with `canComment: false`.
- **Daily limit:** `AI_WEEKLY_COMMENT_DAILY_LIMIT` comments per user per day (default 3), counted in the user's time zone in `ai_weekly_comment_usage`. A comment is reserved before the AI call and given back when the call fails. When used up: `429` with `code: "WEEKLY_COMMENT_DAILY_LIMIT_REACHED"`.

**On mobile** (`features/weeklyreport`): opening the screen never calls the AI. A failed comment shows its reason, with "Tekrar dene" unless the daily limit is reached, and leaves the numbers and the chart in place. A comment is removed when a refresh brings different numbers, because it is about the old ones.

## Data Requirements

- The AI module reads only the requesting user's own trips, itinerary items, and tasks — no cross-user data is ever included in a prompt.
- Data passed to Gemini is limited to what is relevant to the specific request (e.g., a single trip's destination and dates for itinerary suggestions), not the user's entire history.
- A trip plan request sends only the form's fields. A preview isn't stored; only its daily count is (`ai_trip_plan_usage`).
- A weekly report comment sends only counts, no task content. The comment isn't stored; only its daily count is (`ai_weekly_comment_usage`).
- AI chat stores no conversation content, only a per-user daily message count (`ai_chat_usage`). Persisting conversations and messages for AI Conversation History (FR-AI-03, see [14-database-design.md](14-database-design.md#entities)) is planned for after the presentation.

## Model Considerations

- All AI functionality is implemented against the Gemini API, per [CLAUDE.md](../CLAUDE.md#tech-stack).
- The AI integration is isolated behind a dedicated backend module (an "AI module") so the Gemini API is the only integration point with the model provider; no other module calls the Gemini API directly.
- Prompt templates are defined once, stored centrally, and reused across features (e.g., one itinerary-suggestion template used by both the Travel module's AI entry point and the AI Assistant conversation), per [CLAUDE.md](../CLAUDE.md#ai-integration-rules).
- Business logic — deciding what to do with an AI suggestion (e.g., creating an ItineraryItem) — lives in domain use cases, not inside the AI module or the prompt/response handling code.
- The concrete provider-abstraction design, prompt/context management, rate limiting, retry, and circuit-breaker mechanics are defined in [12-project-architecture.md](12-project-architecture.md#ai-integration-architecture).

## Limitations

- The AI Assistant must never directly modify UI state or persisted data; it returns suggestions that flow through the same domain use cases as any user-initiated action, per [CLAUDE.md](../CLAUDE.md#ai-integration-rules).
- AI responses are not treated as guaranteed-accurate; itinerary and task suggestions always require explicit user acceptance before being persisted (FR-AI-04, FR-TRAVEL-05).
- If the Gemini API is unavailable or times out, the AI Assistant surfaces a clear error state; core Travel and Planner functionality must remain usable per [08-non-functional-requirements.md](08-non-functional-requirements.md#reliability) and the error-handling/circuit-breaker strategy in [12-project-architecture.md](12-project-architecture.md#error-handling).

## Notes

Advanced AI capabilities beyond conversational assistance and suggestion generation (e.g., proactive notifications, automatic schedule optimization) are tracked as future phases in [11-roadmap.md](11-roadmap.md), not part of the current AI feature set.
