package com.lifeos.app.core.navigation

import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskType
import io.ktor.http.encodeURLParameter
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Route contracts for the app's navigation graph, matching the canonical
 * screen names in docs/05-screen-inventory.md. Declaring routes centrally
 * lets each feature register its own composables against a shared, stable
 * contract instead of inventing its own route strings.
 *
 * This bootstrap declares routes only — no screen composables are
 * implemented against them yet. See LifeOSNavHost.kt.
 */
sealed interface Destination {
    val route: String

    // Authentication stack — docs/05-screen-inventory.md#authentication
    data object Splash : Destination {
        override val route: String = "auth/splash"
    }
    data object Onboarding : Destination {
        override val route: String = "auth/onboarding"
    }
    data object SignIn : Destination {
        override val route: String = "auth/sign-in"
    }
    data object SignUp : Destination {
        override val route: String = "auth/sign-up"
    }
    data object ForgotPassword : Destination {
        override val route: String = "auth/forgot-password"
    }

    /** Enter the emailed code and a new password; the address travels as a query argument. */
    data object ResetPassword : Destination {
        const val ARG_EMAIL = "email"
        override val route: String = "auth/reset-password?$ARG_EMAIL={$ARG_EMAIL}"

        fun createRoute(email: String): String = "auth/reset-password?$ARG_EMAIL=${email.encodeURLParameter()}"
    }

    // Bottom navigation — docs/05-screen-inventory.md#navigation-map
    data object Dashboard : Destination {
        override val route: String = "home/dashboard"
    }

    /** The weekly report, pushed onto Home's back stack. */
    data object WeeklyReport : Destination {
        override val route: String = "home/weekly-report"
    }
    data object Travel : Destination {
        override val route: String = "travel/my-trips"
    }

    /**
     * A parameterized destination: [route] is the pattern registered with
     * `NavHost` (`{tripId}` as a placeholder), while [createRoute] builds
     * the concrete, navigable path for a specific trip. Every other
     * [Destination] is a fixed singleton route with no arguments — this is
     * the first to need one, added for Travel Detail rather than as
     * speculative infrastructure.
     */
    data object TripDetail : Destination {
        override val route: String = "travel/trip-detail/{tripId}"
        const val ARG_TRIP_ID = "tripId"
        fun createRoute(tripId: String): String = "travel/trip-detail/$tripId"
    }

    /** "Edit Trip", opened from [TripDetail]. */
    data object EditTrip : Destination {
        override val route: String = "travel/edit/{tripId}"
        const val ARG_TRIP_ID = "tripId"
        fun createRoute(tripId: String): String = "travel/edit/$tripId"
    }

    /** "Create Travel (AI)" — pushed onto the Travel tab's back stack, same as [TripDetail]. */
    data object CreateTravel : Destination {
        override val route: String = "travel/create"
    }

    data object Planner : Destination {
        override val route: String = "planner/task-list"
    }

    /** Task Detail — a parameterized destination, mirroring [TripDetail]'s exact `{arg}`-plus-`createRoute` shape. */
    data object TaskDetail : Destination {
        override val route: String = "planner/task-detail/{taskId}"
        const val ARG_TASK_ID = "taskId"
        fun createRoute(taskId: String): String = "planner/task-detail/$taskId"
    }

    /** "Create Task" — pushed onto the Planner tab's back stack, same as [CreateTravel] for Travel. */
    data object CreateTask : Destination {
        override val route: String = "planner/create"
    }

    /** The Create Task form filled with a task the assistant prepared, opened from the chat's "Düzenle". */
    data object CreateTaskFromDraft : Destination {
        private const val ARG_TYPE = "type"
        private const val ARG_TITLE = "title"
        private const val ARG_DATE = "date"
        private const val ARG_TIME = "time"
        private const val ARG_REMINDER = "reminder"
        val args = listOf(ARG_TYPE, ARG_TITLE, ARG_DATE, ARG_TIME, ARG_REMINDER)
        override val route: String = "planner/create-from-draft?" + args.joinToString("&") { "$it={$it}" }

        /** Set on the chat's back-stack entry when the draft was saved, so its card can show "Eklendi". */
        const val RESULT_DRAFT_SAVED = "draft_saved"

        fun createRoute(draft: TaskDraft): String = "planner/create-from-draft?" + listOf(
            ARG_TYPE to draft.type.name,
            ARG_TITLE to draft.title,
            ARG_DATE to draft.date.toString(),
            ARG_TIME to draft.time?.toString().orEmpty(),
            ARG_REMINDER to draft.reminderMinutesBefore?.toString().orEmpty(),
        ).joinToString("&") { (name, value) -> "$name=${value.encodeURLParameter()}" }

        /** Reads the draft back from the route's arguments ([argument] looks one up by name). */
        fun draftFrom(argument: (String) -> String?): TaskDraft? {
            val date = argument(ARG_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
            return TaskDraft(
                type = TaskType.entries.find { it.name == argument(ARG_TYPE) } ?: TaskType.TASK,
                title = argument(ARG_TITLE).orEmpty(),
                date = date,
                time = argument(ARG_TIME)?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                reminderMinutesBefore = argument(ARG_REMINDER)?.toIntOrNull(),
            )
        }
    }

    /** "Edit Task" — the Create Task form filled from an existing task, opened from Task Detail (issue #39). */
    data object EditTask : Destination {
        override val route: String = "planner/edit/{taskId}"
        const val ARG_TASK_ID = "taskId"
        fun createRoute(taskId: String): String = "planner/edit/$taskId"
    }

    /** Task Search, opened from the agenda's header. */
    data object TaskSearch : Destination {
        override val route: String = "planner/search"
    }

    /** Planner Calendar — pushed onto the Planner tab's back stack, same as [CreateTask]. */
    data object Calendar : Destination {
        override val route: String = "planner/calendar"
    }

    /** The AI Assistant tab (Daily Brief and task context); the route name predates the chat screen. */
    data object AiChat : Destination {
        override val route: String = "ai/chat"
    }

    /** The chat screen with the assistant (`POST /ai/chat`), opened from the AI Assistant tab and Home. */
    data object AiConversation : Destination {
        override val route: String = "ai/conversation"
    }
    data object Profile : Destination {
        override val route: String = "profile/overview"
    }
    data object ChangePassword : Destination {
        override val route: String = "profile/change-password"

        /** Set on Profile's back-stack entry when the password was changed, so Profile can confirm it. */
        const val RESULT_PASSWORD_CHANGED = "password_changed"
    }
}
