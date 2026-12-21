# Screen Inventory

## Document Information

| Field | Value |
| --- | --- |
| Document | Screen Inventory |
| Status | Draft |
| Version | 1.0.0 |
| Last Updated | 2026-07-16 |
| Owner | Product & Design |

## Table of Contents

- [Purpose](#purpose)
- [Screen List](#screen-list)
- [Screen Details](#screen-details)
- [Navigation Map](#navigation-map)
- [Notes](#notes)

## Purpose

This document catalogues every screen in LifeOS, grouped by module, and defines how they connect. It is the bridge between the flows in [04-user-flow.md](04-user-flow.md) and the visual language defined in [06-design-system.md](06-design-system.md). Visual references for these screens originate from the Stitch designs in `design/stitch/`; this inventory is the textual source of truth for scope and naming.

## Screen List

### Authentication

| Screen | Description |
| --- | --- |
| Splash | Initial launch screen; determines session state and routes accordingly. |
| Onboarding | Introductory carousel presenting the LifeOS value proposition. |
| Sign In | Email/password sign-in. Google sign-in is hidden: it is not built. |
| Sign Up | New account creation. |
| Forgot Password | Initiates a password reset request. |
| Reset Password | Sets a new password with the 6-digit code emailed from Forgot Password (built; see [15-api-design.md](15-api-design.md#password-reset)). |

### Home Dashboard

| Screen | Description |
| --- | --- |
| Dashboard | The main landing screen after sign-in; surfaces upcoming trips, today's tasks, and a daily highlight computed from them. Quick actions: "Yeni Görev", "Seyahat Oluştur", "AI Asistanına Sor", "Haftalık Rapor". The design's "Not Oluştur" tile is hidden: no notes screen exists. |
| Weekly Report | The last 7 days, today included: finished tasks and the difference from the 7 days before, tasks that were due (finished, overdue), a 7-day bar chart, and the finished tasks by category. An AI comment comes only on the tap of "AI yorumu al". The numbers refresh each time the screen comes to the front. Has loading, error and empty states. |

### AI Assistant

| Screen | Description |
| --- | --- |
| AI Chat | Conversational interface with the Gemini-powered assistant. A task or meeting the user asks for appears as a card to approve ("Ajandaya ekle") or change ("Düzenle", the filled Create Task form); moving or completing an existing task appears as a card with "Onayla" and "Vazgeç". The messages left today show from the start. A microphone fills the input by voice, on phones with speech recognition. |
| AI Conversation History | List of past AI conversations. |

### Travel

| Screen | Description |
| --- | --- |
| My Trips | List of the user's trips, grouped by status (upcoming, ongoing, past). The app works the status out from the dates: the backend keeps a trip `PLANNED`, so one that has started shows "Devam ediyor" and one that is over moves to "Anılar" as completed. The design's search, filters, trip options and archive are hidden: they are not built. |
| Trip Details | Itinerary and details for a single trip, with the saved AI plan's summary, tips, budget split and packing list. Sections without data are hidden. "Seyahat Görevleri" lists only tasks linked to one of this trip's itinerary items (`itinerary_items.task_id`); without a link it is hidden. Sharing, booking, documents and notes are hidden: nothing saves them yet. "Düzenle" opens Edit Trip. "Seyahati Sil" asks first, then returns to My Trips; Planner tasks linked to the trip are kept, and the question says so. |
| Create / Edit Trip | Form to create a new trip or edit an existing one. Creating uses the AI trip planner: form, generated preview, then save (see [09-ai-features.md](09-ai-features.md#ai-trip-planner)). Editing changes the name, country, city and dates and never calls the AI. The program moves with the start date; when its last days don't fit the new dates, the app says they will be deleted and saves only after the user agrees. |
| Itinerary Item Editor | Form to add or edit a single itinerary item within a trip. |

### Planner

| Screen | Description |
| --- | --- |
| Task List | List of tasks, filterable by list/status. Quick actions: "Yeni Görev", "Takvim". |
| Calendar View | Calendar-based view of tasks with due dates/times. |
| Task Search | Search in the title and description of all the user's tasks, opened from the search button in Task List's header. Filters: status, category, priority; one tap clears them. Has start, loading, error and "no result" states. |
| Task Details | Details for a single task, with "Düzenle" (opens Edit Task), complete and delete. It refreshes quietly when it comes back on screen, so an edit shows up at once. The due date always names the day ("Bugün, 15:50"). Subtasks, notes, attachments, tags and activity are hidden: the backend doesn't store them. |
| Create / Edit Task | Form to create a new task or edit an existing one. Built for both, including meetings (type, time picker, duration, place, reminder). Editing reuses the same form, filled from the task and opened from Task Details; see [15-api-design.md](15-api-design.md#planner). |

### Profile

| Screen | Description |
| --- | --- |
| Profile Overview | Summary of the user's profile information. |
| Edit Profile | Form to edit display name, avatar, and related fields. |
| Settings | App preferences (theme, notifications, locale). |
| Account & Security | Password change and active session management. |

Built so far: name editing is a dialog inside Profile Overview (not a separate Edit Profile screen), the theme selector sits on the same screen, and password change is its own screen opened from the "Şifre Değiştir" row (active session management is not built). Rows with nothing behind them (security, language, AI and travel preferences, privacy policy, terms) are hidden until they are built. The Session section has "Çıkış Yap" and "Hesabı Sil" (password-confirmed, permanent account deletion; see [15-api-design.md](15-api-design.md#users--profile)).

The bottom bar keeps the tab a screen belongs to selected on its sub-screens too (`mainTabFor` in `MainScreen.kt`): Task Details, Create / Edit Task and Calendar select "Ajanda" wherever they were opened from. Tapping the selected tab on a sub-screen returns to the tab's own screen, and "Ana Sayfa" always returns to Home (`selectMainTab`). Switching to another tab keeps the sub-screen for later.

## Screen Details

| Screen | Module | Primary Entry Point | Primary Actions |
| --- | --- | --- | --- |
| Splash | Authentication | App launch | Route to Dashboard or Onboarding |
| Onboarding | Authentication | Splash (no session) | Continue to Sign Up / Sign In |
| Sign In | Authentication | Onboarding, Sign Up | Submit credentials, navigate to Forgot Password |
| Sign Up | Authentication | Onboarding, Sign In | Submit registration |
| Forgot Password | Authentication | Sign In | Submit reset request |
| Reset Password | Authentication | Reset link/code | Submit new password |
| Dashboard | Home Dashboard | Sign In/Up success | Navigate to any module |
| Weekly Report | Home Dashboard | Dashboard quick action | Get an AI comment |
| AI Chat | AI Assistant | Dashboard, Trip Details, Task List | Send message, apply suggestion |
| AI Conversation History | AI Assistant | AI Chat | Resume a past conversation |
| My Trips | Travel | Dashboard, bottom navigation | Open trip, create trip |
| Trip Details | Travel | My Trips, Dashboard | Add itinerary item, ask AI, edit trip, delete trip |
| Create / Edit Trip | Travel | My Trips, Trip Details | Save trip |
| Itinerary Item Editor | Travel | Trip Details | Save itinerary item |
| Task List | Planner | Dashboard, bottom navigation | Open task, create task, switch to calendar |
| Calendar View | Planner | Task List | Open task, create task |
| Task Search | Planner | Task List | Search, filter, open task |
| Task Details | Planner | Task List, Calendar View, Task Search | Edit task, mark complete |
| Create / Edit Task | Planner | Task List, Calendar View | Save task |
| Profile Overview | Profile | Bottom navigation | Navigate to Edit Profile, Settings, Security |
| Edit Profile | Profile | Profile Overview | Save profile changes |
| Settings | Profile | Profile Overview | Toggle preferences |
| Account & Security | Profile | Profile Overview | Change password, review sessions, sign out |

## Navigation Map

The primary navigation is a bottom navigation bar with five destinations; Authentication is a separate pre-login stack.

```mermaid
flowchart LR
    subgraph AuthStack [Authentication Stack]
        Splash --> Onboarding --> SignIn[Sign In]
        Onboarding --> SignUp[Sign Up]
        SignIn --> ForgotPassword[Forgot Password] --> ResetPassword[Reset Password]
    end

    SignIn --> Dashboard
    SignUp --> Dashboard

    subgraph MainNav [Bottom Navigation]
        Dashboard --- Travel[My Trips]
        Dashboard --- Planner[Task List]
        Dashboard --- AIChat[AI Chat]
        Dashboard --- Profile[Profile Overview]
    end

    Dashboard --> WeeklyReport[Weekly Report]
    Travel --> TripDetails[Trip Details] --> ItineraryEditor[Itinerary Item Editor]
    Planner --> TaskDetails[Task Details]
    Planner --> Calendar[Calendar View]
    Planner --> TaskSearch[Task Search] --> TaskDetails
    Profile --> EditProfile[Edit Profile]
    Profile --> Settings
    Profile --> Security[Account & Security]
```

## Notes

Screen names in this inventory are the canonical names to be used in code (Composable/route names), design files, and QA test cases. Any renaming should be reflected here first.
