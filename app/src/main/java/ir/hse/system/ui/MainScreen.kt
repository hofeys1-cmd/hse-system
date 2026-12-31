package ir.hse.system.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ir.hse.system.core.designsystem.HseColors
import ir.hse.system.core.designsystem.Vazirmatn
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.checklists.ChecklistsScreen
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.dashboard.DashboardScreen
import ir.hse.system.ui.dashboard.DashboardViewModel
import ir.hse.system.ui.defense.DefenseScreen
import ir.hse.system.ui.documents.DocumentsScreen
import ir.hse.system.ui.environment.EnvironmentScreen
import ir.hse.system.ui.fire.FireScreen
import ir.hse.system.ui.fmea.FmeaScreen
import ir.hse.system.ui.hse.HseScreen
import ir.hse.system.ui.instructions.InstructionsScreen
import ir.hse.system.ui.insurance.InsuranceScreen
import ir.hse.system.ui.logs.LogsScreen
import ir.hse.system.ui.medical.MedicalScreen
import ir.hse.system.ui.more.MoreScreen
import ir.hse.system.ui.navigation.BottomTab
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

    val unread by container.db.notificationDao().observeUnreadCount().collectAsState(initial = 0)

    Scaffold(
        bottomBar = {
            if (currentRoute in bottomTabs.map { it.route }) {
                HseBottomBar(currentRoute = currentRoute, unread = unread) { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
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
            composable(HseDestination.ENV) { EnvironmentScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.FMEA) { FmeaScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.INSURANCE) { InsuranceScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.CHECKLISTS) { ChecklistsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.DOCUMENTS) { DocumentsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.INSTRUCTIONS) { InstructionsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.REPORTS) { ReportsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.USERS) { UsersScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.SYNC) { SyncStatusScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.LOGS) { LogsScreen(onBack = { navController.popBackStack() }) }
            composable(HseDestination.NOTIFICATIONS) { NotificationsScreen { route -> navController.navigate(route) } }
            composable(HseDestination.SETTINGS) {
                SettingsScreen(onLogout = onLogout) { route -> navController.navigate(route) }
            }
            composable(HseDestination.MORE) {
                MoreScreen { route -> navController.navigate(route) }
            }
        }
    }
}

/** نوار پایین سرمه‌ای با نشانگر سبز تب فعال و شمارنده اعلان‌ها */
@Composable
private fun HseBottomBar(currentRoute: String?, unread: Int, onTab: (BottomTab) -> Unit) {
    Surface(color = HseColors.NavyDeep, shadowElevation = 12.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(66.dp)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            bottomTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint = if (selected) HseColors.BrightGreenSoft else Color.White.copy(alpha = 0.72f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            Icon(tab.icon, tab.label, tint = tint, modifier = Modifier.size(25.dp))
                            if (tab.route == HseDestination.NOTIFICATIONS && unread > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = HseColors.RedBright,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .align(Alignment.TopEnd)
                                        .offset(x = 7.dp, y = (-5).dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            JalaliDate.toFa(if (unread > 9) 9 else unread),
                                            color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            tab.label, color = tint, fontSize = 10.5.sp, fontFamily = Vazirmatn,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .width(26.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (selected) HseColors.BrightGreenSoft else Color.Transparent)
                        )
                    }
                }
            }
        }
    }
}
