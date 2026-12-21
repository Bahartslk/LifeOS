package com.lifeos.app.core.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lifeos.app.core.designsystem.components.AppBottomNavigation
import com.lifeos.app.core.designsystem.components.AppBottomNavigationItem
import com.lifeos.app.core.presentation.CollectActions
import com.lifeos.app.features.notifications.domain.model.NotificationTarget
import com.lifeos.app.features.notifications.presentation.PushSetupEffect
import com.lifeos.app.features.profile.presentation.timezone.TimezoneSyncEffect
import kotlinx.coroutines.flow.Flow

private data class MainTab(val destination: Destination, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val mainTabs = listOf(
    MainTab(Destination.Dashboard, "Ana Sayfa", Icons.Filled.Home),
    MainTab(Destination.Travel, "Seyahat", Icons.Filled.FlightTakeoff),
    MainTab(Destination.Planner, "Ajanda", Icons.Filled.CalendarMonth),
    MainTab(Destination.AiChat, "AI Asistan", Icons.Filled.AutoAwesome),
    MainTab(Destination.Profile, "Profil", Icons.Filled.Person),
)

/**
 * The bottom-bar tab a screen belongs to, so Task Detail keeps "Ajanda"
 * selected (issue #46) and other sub-screens their own tab. It depends on the
 * screen, not on where it was opened from. Null for an unknown route.
 */
internal fun mainTabFor(route: String?): Destination? = when (route) {
    Destination.WeeklyReport.route -> Destination.Dashboard
    Destination.TripDetail.route,
    Destination.EditTrip.route,
    Destination.CreateTravel.route,
    -> Destination.Travel
    Destination.TaskDetail.route,
    Destination.CreateTask.route,
    Destination.CreateTaskFromDraft.route,
    Destination.EditTask.route,
    Destination.Calendar.route,
    Destination.TaskSearch.route,
    -> Destination.Planner
    Destination.AiConversation.route -> Destination.AiChat
    Destination.ChangePassword.route -> Destination.Profile
    else -> mainTabs.map { it.destination }.find { it.route == route }
}

/**
 * The post-authentication app shell: a bottom-nav Scaffold hosting its own
 * nested [NavHost], independent of the outer auth→main transition — the
 * standard Compose Navigation pattern for a bottom-nav-owned back stack.
 * Reuses [AppBottomNavigation] from the Design System; tab content is
 * registered per [mainGraph]. [onLoggedOut] is raised by Profile's logout
 * and handled by the outer [LifeOSNavHost], which owns the auth→main
 * transition this nested host cannot see.
 *
 * Being signed in, this shell also sets up push ([PushSetupEffect]), copies
 * the device time zone to the backend ([TimezoneSyncEffect]) so reminders
 * fire at the right local time, and opens each tapped notification from
 * [notificationTargets].
 */
@Composable
fun MainScreen(
    onLoggedOut: () -> Unit,
    notificationTargets: Flow<NotificationTarget>,
) {
    val navController = rememberNavController()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentTab = mainTabFor(currentBackStackEntry?.destination?.route)

    PushSetupEffect()
    TimezoneSyncEffect()
    CollectActions(notificationTargets) { target -> navController.openNotificationTarget(target) }

    Scaffold(
        bottomBar = {
            AppBottomNavigation(
                items = mainTabs.map { tab ->
                    AppBottomNavigationItem(
                        label = tab.label,
                        icon = tab.icon,
                        selected = currentTab == tab.destination,
                        onClick = { navController.selectMainTab(tab.destination, currentTab) },
                    )
                },
            )
        },
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = Destination.Dashboard.route,
            modifier = Modifier.padding(paddingValues),
        ) {
            mainGraph(navController, onLoggedOut = onLoggedOut)
        }
    }
}
