package com.lifeos.app.core.navigation

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.lifeos.app.features.ai.presentation.AiAssistantRoute
import com.lifeos.app.features.ai.presentation.chat.AiChatRoute
import com.lifeos.app.features.home.presentation.HomeRoute
import com.lifeos.app.features.notifications.domain.model.NotificationTarget
import com.lifeos.app.features.planner.presentation.CalendarRoute
import com.lifeos.app.features.planner.presentation.CreateTaskRoute
import com.lifeos.app.features.planner.presentation.PlannerRoute
import com.lifeos.app.features.planner.presentation.TaskDetailRoute
import com.lifeos.app.features.planner.presentation.TaskSearchRoute
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.lifeos.app.features.profile.presentation.ProfileRoute
import com.lifeos.app.features.profile.presentation.changepassword.ChangePasswordRoute
import com.lifeos.app.features.travel.presentation.CreateTripRoute
import com.lifeos.app.features.travel.presentation.EditTripRoute
import com.lifeos.app.features.travel.presentation.TravelDetailRoute
import com.lifeos.app.features.travel.presentation.TravelRoute
import com.lifeos.app.features.weeklyreport.presentation.WeeklyReportRoute

/**
 * Registers the five main-navigation destinations plus Travel Detail and
 * Create Travel (AI) — non-tab destinations pushed onto the Travel tab's own
 * back stack, not sixth/seventh bottom-nav items. Home Dashboard, Travel
 * (List, Detail, Create Travel AI), Planner Dashboard, and AI Assistant
 * (its Planner-backed context dashboard — no LLM provider wired yet), and
 * Profile all register their real screens now, the same way
 * `features/auth/presentation/navigation/AuthNavGraph.kt` registers
 * Authentication's real screens.
 *
 * [navController] is the bottom-nav-owned controller from [MainScreen] —
 * Home's quick actions switch tabs through it via [navigateToMainTab], the
 * same tab-switch semantics [AppBottomNavigation] itself uses, so tapping
 * "Seyahat Oluştur" from Home lands exactly where tapping the Travel tab
 * would.
 */
fun NavGraphBuilder.mainGraph(
    navController: NavHostController,
    onLoggedOut: () -> Unit,
) {
    composable(Destination.Dashboard.route) {
        HomeRoute(
            onNavigateToTravel = { navController.navigateToMainTab(Destination.Travel.route) },
            onNavigateToPlanner = { navController.navigateToMainTab(Destination.Planner.route) },
            // "AI Asistanına Sor" opens the chat directly.
            onNavigateToAiChat = { navController.navigate(Destination.AiConversation.route) },
            onNavigateToProfile = { navController.navigateToMainTab(Destination.Profile.route) },
            onNavigateToTaskDetail = { taskId ->
                navController.navigate(Destination.TaskDetail.createRoute(taskId))
            },
            onNavigateToCreateTask = { navController.navigate(Destination.CreateTask.route) },
            onNavigateToWeeklyReport = { navController.navigate(Destination.WeeklyReport.route) },
        )
    }
    composable(Destination.WeeklyReport.route) {
        WeeklyReportRoute(onNavigateBack = { navController.popBackStack() })
    }
    composable(Destination.Travel.route) {
        TravelRoute(
            onNavigateToTripDetail = { tripId ->
                navController.navigate(Destination.TripDetail.createRoute(tripId))
            },
            onNavigateToCreateTravel = { navController.navigate(Destination.CreateTravel.route) },
        )
    }
    composable(
        route = Destination.TripDetail.route,
        arguments = listOf(navArgument(Destination.TripDetail.ARG_TRIP_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val tripId = backStackEntry.arguments?.getString(Destination.TripDetail.ARG_TRIP_ID).orEmpty()
        TravelDetailRoute(
            tripId = tripId,
            onNavigateBack = { navController.popBackStack() },
            onNavigateToTaskDetail = { taskId ->
                navController.navigate(Destination.TaskDetail.createRoute(taskId))
            },
            onNavigateToEdit = { id -> navController.navigate(Destination.EditTrip.createRoute(id)) },
        )
    }
    composable(
        route = Destination.EditTrip.route,
        arguments = listOf(navArgument(Destination.EditTrip.ARG_TRIP_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        EditTripRoute(
            tripId = backStackEntry.arguments?.getString(Destination.EditTrip.ARG_TRIP_ID).orEmpty(),
            onNavigateBack = { navController.popBackStack() },
        )
    }
    composable(Destination.CreateTravel.route) {
        CreateTripRoute(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToTripDetail = { tripId ->
                navController.navigate(Destination.TripDetail.createRoute(tripId)) {
                    popUpTo(Destination.Travel.route)
                }
            },
        )
    }
    composable(Destination.Planner.route) {
        PlannerRoute(
            onNavigateToProfile = { navController.navigateToMainTab(Destination.Profile.route) },
            onNavigateToTaskDetail = { taskId ->
                navController.navigate(Destination.TaskDetail.createRoute(taskId))
            },
            onNavigateToCreateTask = { navController.navigate(Destination.CreateTask.route) },
            onNavigateToCalendar = { navController.navigate(Destination.Calendar.route) },
            onNavigateToSearch = { navController.navigate(Destination.TaskSearch.route) },
        )
    }
    composable(Destination.TaskSearch.route) {
        TaskSearchRoute(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToTaskDetail = { taskId ->
                navController.navigate(Destination.TaskDetail.createRoute(taskId))
            },
        )
    }
    composable(
        route = Destination.TaskDetail.route,
        arguments = listOf(navArgument(Destination.TaskDetail.ARG_TASK_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val taskId = backStackEntry.arguments?.getString(Destination.TaskDetail.ARG_TASK_ID).orEmpty()
        TaskDetailRoute(
            taskId = taskId,
            onNavigateBack = { navController.popBackStack() },
            onNavigateToEdit = { id -> navController.navigate(Destination.EditTask.createRoute(id)) },
        )
    }
    composable(Destination.CreateTask.route) {
        CreateTaskRoute(
            onNavigateBack = { navController.popBackStack() },
        )
    }
    composable(
        route = Destination.CreateTaskFromDraft.route,
        arguments = Destination.CreateTaskFromDraft.args.map { name ->
            navArgument(name) {
                type = NavType.StringType
                defaultValue = ""
            }
        },
    ) { backStackEntry ->
        CreateTaskRoute(
            onNavigateBack = { navController.popBackStack() },
            draft = Destination.CreateTaskFromDraft.draftFrom { backStackEntry.arguments?.getString(it) },
            onDraftSaved = {
                navController.previousBackStackEntry?.savedStateHandle
                    ?.set(Destination.CreateTaskFromDraft.RESULT_DRAFT_SAVED, true)
                navController.popBackStack()
            },
        )
    }
    composable(
        route = Destination.EditTask.route,
        arguments = listOf(navArgument(Destination.EditTask.ARG_TASK_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        CreateTaskRoute(
            onNavigateBack = { navController.popBackStack() },
            taskId = backStackEntry.arguments?.getString(Destination.EditTask.ARG_TASK_ID).orEmpty(),
        )
    }
    composable(Destination.Calendar.route) {
        CalendarRoute(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToTaskDetail = { taskId ->
                navController.navigate(Destination.TaskDetail.createRoute(taskId))
            },
            onNavigateToCreateTask = { navController.navigate(Destination.CreateTask.route) },
        )
    }
    composable(Destination.AiChat.route) {
        AiAssistantRoute(
            onNavigateToTaskDetail = { taskId ->
                navController.navigate(Destination.TaskDetail.createRoute(taskId))
            },
            onNavigateToCreateTask = { navController.navigate(Destination.CreateTask.route) },
            onNavigateToChat = { navController.navigate(Destination.AiConversation.route) },
        )
    }
    composable(Destination.AiConversation.route) { backStackEntry ->
        val resultKey = Destination.CreateTaskFromDraft.RESULT_DRAFT_SAVED
        val draftSaved by backStackEntry.savedStateHandle.getStateFlow(resultKey, false).collectAsState()
        AiChatRoute(
            onNavigateBack = { navController.popBackStack() },
            onEditDraft = { draft -> navController.navigate(Destination.CreateTaskFromDraft.createRoute(draft)) },
            draftSaved = draftSaved,
            onDraftSavedHandled = { backStackEntry.savedStateHandle[resultKey] = false },
        )
    }
    composable(Destination.Profile.route) { backStackEntry ->
        val resultKey = Destination.ChangePassword.RESULT_PASSWORD_CHANGED
        val passwordChanged by backStackEntry.savedStateHandle.getStateFlow(resultKey, false).collectAsState()
        ProfileRoute(
            onLoggedOut = onLoggedOut,
            onNavigateToChangePassword = { navController.navigate(Destination.ChangePassword.route) },
            passwordChanged = passwordChanged,
            onPasswordChangedShown = { backStackEntry.savedStateHandle[resultKey] = false },
        )
    }
    composable(Destination.ChangePassword.route) {
        ChangePasswordRoute(
            onNavigateBack = { navController.popBackStack() },
            onPasswordChanged = {
                navController.previousBackStackEntry?.savedStateHandle
                    ?.set(Destination.ChangePassword.RESULT_PASSWORD_CHANGED, true)
                navController.popBackStack()
            },
        )
    }
}

/**
 * Switches to a main-nav tab with the standard bottom-nav semantics (save
 * and restore each tab's own back stack, never stack duplicate copies of
 * the same tab). Shared by [AppBottomNavigation][com.lifeos.app.core.designsystem.components.AppBottomNavigation]'s
 * click handling in [MainScreen] and by Home's quick actions above, so the
 * two never drift into different navigation behaviors.
 */
fun NavHostController.navigateToMainTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().route!!) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * A tap on the bottom bar. Tapping the tab that is already selected goes back
 * from a sub-screen (e.g. Task Detail) to the tab's own screen; a plain
 * [navigateToMainTab] would save the sub-screen and restore it right away.
 * Home is always the bottom of the back stack, so it is popped to for the same
 * reason. The tab being left keeps its state either way.
 */
fun NavHostController.selectMainTab(tab: Destination, currentTab: Destination?) {
    when {
        tab.route == graph.findStartDestination().route ->
            popBackStack(tab.route, inclusive = false, saveState = true)
        tab == currentTab && popBackStack(tab.route, inclusive = false) -> Unit
        else -> navigateToMainTab(tab.route)
    }
}

/**
 * Opens a tapped notification's destination. A task opens its Task Detail
 * on top of the Planner tab, so back stays in the app (Planner, then Home).
 * A task that was deleted meanwhile shows Task Detail's "not found" state.
 */
fun NavHostController.openNotificationTarget(target: NotificationTarget) {
    when (target) {
        is NotificationTarget.Task -> {
            navigateToMainTab(Destination.Planner.route)
            navigate(Destination.TaskDetail.createRoute(target.taskId))
        }
        NotificationTarget.Planner -> navigateToMainTab(Destination.Planner.route)
        NotificationTarget.DailyBrief -> navigateToMainTab(Destination.AiChat.route)
    }
}
