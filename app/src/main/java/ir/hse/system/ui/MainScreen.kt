package ir.hse.system.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ir.hse.system.ui.checklists.ChecklistsScreen
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.dashboard.DashboardScreen
import ir.hse.system.ui.dashboard.DashboardViewModel
import ir.hse.system.ui.defense.DefenseScreen
import ir.hse.system.ui.documents.DocumentsScreen
import ir.hse.system.ui.fire.FireScreen
import ir.hse.system.ui.hse.HseScreen
import ir.hse.system.ui.instructions.InstructionsScreen
import ir.hse.system.ui.medical.MedicalScreen
import ir.hse.system.ui.more.MoreScreen
import ir.hse.system.ui.navigation.HseDestination
import ir.hse.system.ui.navigation.bottomTabs
import ir.hse.system.ui.notifications.NotificationsScreen
import ir.hse.system.ui.reports.ReportsScreen
import ir.hse.system.ui.settings.SettingsScreen
import ir.hse.system.ui.sync.SyncStatusScreen
import ir.hse.system.ui.users.UsersScreen

/** اسکلت اصلی: نوار پایین + ناوبری بین بخش‌ها */
@Composable
fun MainScreen(onLogout: () -> Unit) {
    val navController: NavHostController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val container = appContainer()

    // رفرش آمار هر بار تغییر مسیر
    LaunchedEffect(currentRoute) { }

    Scaffold(
        bottomBar = {
            if (currentRoute in bottomTabs.map { it.route }) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = HseDestination.HOME,
            modifier = Modifier.padding(padding)
        ) {
            composable(HseDestination.HOME) {
                val vm: DashboardViewModel = viewModel(initializer = { DashboardViewModel(container) })
                DashboardScreen(vm) { route -> navController.navigate(route) }
            }
            composable(HseDestination.HSE) { HseScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.MEDICAL) { MedicalScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.FIRE) { FireScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.DEFENSE) { DefenseScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.CHECKLISTS) { ChecklistsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.DOCUMENTS) { DocumentsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.INSTRUCTIONS) { InstructionsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.REPORTS) { ReportsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.USERS) { UsersScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.SYNC) { SyncStatusScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.NOTIFICATIONS) { NotificationsScreen() }
            composable(HseDestination.SETTINGS) {
                SettingsScreen(onLogout = onLogout) { route -> navController.navigate(route) }
            }
            composable(HseDestination.MORE) {
                MoreScreen { route -> navController.navigate(route) }
            }
        }
    }
}
