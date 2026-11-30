package com.campusconnect.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.campusconnect.app.data.AdminAccess
import com.campusconnect.app.data.Role

private data class Tab(val route: String, val label: String, val icon: ImageVector)

// Navigation inférieure redessinée (5 onglets principaux) :
// Accueil, Messages, Offres & Stages, Notifications, Profil.
private val tabs = listOf(
    Tab("home", "Accueil", Icons.Default.Home),
    Tab("chat", "Messages", Icons.AutoMirrored.Filled.Chat),
    Tab("jobs", "Offres", Icons.Default.Work),
    Tab("notifications", "Notifications", Icons.Default.Notifications),
    Tab("profile", "Profil", Icons.Default.Person)
)

@Composable
fun MainScaffold(authVm: AuthViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route

    val key = authVm.uid.observeAsState().value.orEmpty()
    val campusVm: CampusViewModel = viewModel(key = "campus_$key")
    val chatVm: ChatViewModel = viewModel(key = "chat_$key")
    val conversationsVm: ConversationsViewModel = viewModel(key = "conversations_$key")
    val aiVm: AssistantViewModel = viewModel(key = "ai_$key")
    val profileVm: ProfileViewModel = viewModel(key = "profile_$key")
    val scheduleVm: ScheduleViewModel = viewModel(key = "schedule_$key")
    val announcementsVm: AnnouncementsViewModel = viewModel(key = "announcements_$key")
    val eventsVm: EventsViewModel = viewModel(key = "events_$key")
    val adminVm: AdminViewModel = viewModel(key = "admin_$key")
    val jobsVm: JobsViewModel = viewModel(key = "jobs_$key")
    val notificationsVm: NotificationsViewModel = viewModel(key = "notif_$key")
    val unreadNotifications = notificationsVm.unreadCount.observeAsState(0).value
    val role = profileVm.role.observeAsState(Role.ETUDIANT).value
    val totalUnread = conversationsVm.totalUnread.observeAsState(0).value

    val pendingConversation by PendingNavigation.conversationId.collectAsStateWithLifecycle()
    LaunchedEffect(pendingConversation) {
        pendingConversation?.let { id ->
            PendingNavigation.conversationId.value = null
            nav.navigate("conversation/$id") { launchSingleTop = true }
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { t ->
                    val selected = current == t.route ||
                        (t.route == "chat" && current != null && (current.startsWith("chat/") || current.startsWith("conversation/"))) ||
                        (t.route == "jobs" && current != null && current.startsWith("job_detail/")) ||
                        (t.route == "events" && current != null && current.startsWith("event")) ||
                        (t.route == "home" && current != null && current.startsWith("announcement"))
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.navigate(t.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            val iconModifier = Modifier.semantics { contentDescription = t.label }
                            if (t.route == "chat" && totalUnread > 0) {
                                BadgedBox(badge = { Badge { Text(if (totalUnread > 99) "99+" else totalUnread.toString()) } }) {
                                    Icon(t.icon, contentDescription = null, modifier = iconModifier)
                                }
                            } else if (t.route == "notifications" && unreadNotifications > 0) {
                                BadgedBox(badge = { Badge { Text(unreadNotifications.toString()) } }) {
                                    Icon(t.icon, contentDescription = null, modifier = iconModifier)
                                }
                            } else {
                                Icon(t.icon, contentDescription = null, modifier = iconModifier)
                            }
                        },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            nav,
            startDestination = "home",
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable("home") {
                HomeScreen(
                    campusVm, authVm, announcementsVm, jobsVm,
                    onOpenProfile = { nav.navigate("profile") },
                    onOpenSchedule = { nav.navigate("schedule") },
                    onOpenAnnouncements = { nav.navigate("announcements") },
                    onOpenAnnouncement = { id -> nav.navigate("announcement/$id") },
                    onOpenRides = { nav.navigate("rides") },
                    onOpenAssistant = { nav.navigate("ai") },
                    onOpenEvents = { nav.navigate("events") },
                    onOpenNotifications = { nav.navigate("notifications") },
                    onOpenJobs = { nav.navigate("jobs") },
                    onOpenJobDetail = { id -> nav.navigate("job_detail/$id") },
                    onOpenAdmin = if (AdminAccess.canEnter(role)) { { nav.navigate("admin") } } else null,
                    onLogout = authVm::logout
                )
            }
            composable("jobs") {
                JobsScreen(jobsVm, onOpenJobDetail = { id -> nav.navigate("job_detail/$id") })
            }
            composable(
                "job_detail/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                JobDetailScreen(
                    jobId = entry.arguments?.getString("id").orEmpty(),
                    vm = jobsVm,
                    onBack = { nav.popBackStack() }
                )
            }
            composable("notifications") {
                NotificationsScreen(
                    vm = notificationsVm,
                    onOpenTarget = { type, targetId ->
                        when (type) {
                            com.campusconnect.app.data.NotificationType.JOB -> nav.navigate("job_detail/$targetId")
                            com.campusconnect.app.data.NotificationType.ANNOUNCEMENT -> nav.navigate("announcement/$targetId")
                            com.campusconnect.app.data.NotificationType.MESSAGE -> nav.navigate("conversation/$targetId")
                            com.campusconnect.app.data.NotificationType.EVENT -> nav.navigate("events")
                            else -> {}
                        }
                    }
                )
            }
            composable("announcements") {
                AnnouncementsScreen(
                    announcementsVm, role,
                    onBack = { nav.popBackStack() },
                    onOpen = { id -> nav.navigate("announcement/$id") }
                )
            }
            composable(
                "announcement/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                AnnouncementDetailScreen(
                    announcementsVm, entry.arguments?.getString("id").orEmpty(), role,
                    onBack = { nav.popBackStack() }
                )
            }
            composable("schedule") {
                ScheduleScreen(scheduleVm, role, onBack = { nav.popBackStack() })
            }
            composable("profile") {
                ProfileScreen(profileVm, authVm, onBack = { nav.popBackStack() }, onLogout = authVm::logout)
            }
            composable("events") {
                EventsScreen(eventsVm, role, onOpen = { id -> nav.navigate("event/$id") })
            }
            composable(
                "event/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                EventDetailScreen(
                    eventsVm, id, role,
                    onBack = { nav.popBackStack() },
                    onScan = { nav.navigate("event/$id/scan") },
                    onParticipants = { nav.navigate("event/$id/participants") }
                )
            }
            composable(
                "event/{id}/scan",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                EventScannerScreen(
                    eventsVm, entry.arguments?.getString("id").orEmpty(), role,
                    onBack = { nav.popBackStack() }
                )
            }
            composable(
                "event/{id}/participants",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                EventParticipantsScreen(
                    eventsVm, entry.arguments?.getString("id").orEmpty(),
                    onBack = { nav.popBackStack() }
                )
            }
            composable("rides") { RidesScreen(campusVm, onBack = { nav.popBackStack() }) }
            composable("chat") {
                ConversationsScreen(
                    conversationsVm,
                    onOpenConversation = { id -> nav.navigate("conversation/$id") },
                    onOpenGeneral = { nav.navigate("chat/general") },
                    onNewChat = { nav.navigate("chat/new") }
                )
            }
            composable("chat/general") { ChatScreen(chatVm, onBack = { nav.popBackStack() }) }
            composable("chat/new") {
                NewConversationScreen(
                    conversationsVm, onBack = { nav.popBackStack() },
                    onOpened = { id ->
                        nav.navigate("conversation/$id") { popUpTo("chat") }
                    }
                )
            }
            composable(
                "conversation/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                val convVm: ConversationViewModel = viewModel(
                    viewModelStoreOwner = entry,
                    factory = viewModelFactory { initializer { ConversationViewModel(id) } }
                )
                ConversationScreen(convVm, onBack = { nav.popBackStack() })
            }
            composable("ai") { AssistantScreen(aiVm, onBack = { nav.popBackStack() }) }
            composable("admin") {
                AdminScreen(adminVm, role, key, onBack = { nav.popBackStack() }, onOpenManage = { route -> nav.navigate(route) })
            }
        }
    }
}
