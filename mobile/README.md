# LifeOS Mobile

Kotlin Multiplatform + Compose Multiplatform client. See
[docs/12-project-architecture.md](../docs/12-project-architecture.md#mobile-architecture)
for the architecture this module implements and
[docs/13-folder-structure.md](../docs/13-folder-structure.md#mobile) for the
package layout.

## Status

The Android app works with the real backend: authentication,
Home, Planner (tasks, meetings, calendar, search), Travel with the AI trip
planner, AI Assistant (daily brief and chat), weekly report, push
notifications and Profile. The iOS source sets exist, but there is no iOS app
project yet and the iOS target has not been built or tested.

## Getting Started

1. Install a recent stable Android Studio (Koala or newer) with the Kotlin
   Multiplatform plugin, and Xcode if building the iOS target.
2. Use JDK 17. The Gradle wrapper is checked in.
3. Open `mobile/` in Android Studio, let it sync, and run the `composeApp`
   Android configuration, or run `./gradlew :composeApp:installDebug`. A debug
   build talks to a backend on your own machine (`10.0.2.2:3000` from the
   emulator); a release build talks to the live one.
4. Run the unit tests with `./gradlew :composeApp:testDebugUnitTest`.

## Adding a Feature

Each feature has its own `presentation/domain/data` folders under
`composeApp/src/commonMain/kotlin/com/lifeos/app/features/<feature>/`. When
adding one:

1. Add its Koin module under `features/<feature>/di/` and register it in
   `core/di/AppModule.kt#coreModules()`.
2. Build domain use cases and a repository interface in `domain/`, and the
   implementation (using the shared `HttpClient` and `PreferencesStorage`)
   in `data/`.
3. Build ViewModels and Composables in `presentation/`, registering routes
   from `core/navigation/Destination.kt` into `LifeOSNavHost.kt`.

See [docs/12-project-architecture.md#mobile-architecture](../docs/12-project-architecture.md#mobile-architecture)
for the full layering rules.
