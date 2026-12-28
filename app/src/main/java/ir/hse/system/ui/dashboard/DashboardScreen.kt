package ir.hse.system.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.navigation.HseDestination

@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    onOpen: (String) -> Unit
) {
    LaunchedEffect(Unit) { vm.refresh() }
    val user by vm.user.collectAsState()
    val stats by vm.stats.collectAsState()
    val sync by vm.syncState.collectAsState()
    val unread by vm.unreadNotifications.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(MaterialTheme.colorScheme.background)
    ) {
        // هدر گرادیان
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(HseColors.DarkBlue, HseColors.OrgBlue)),
                    RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)
                )
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        user?.fullName ?: "کاربر مهمان",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp
                    )
                    Text(
                        user?.let { Role.from(it.role).fa } ?: "",
                        color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp
                    )
                }
                Box(contentAlignment = Alignment.TopEnd) {
                    IconButton(onClick = { onOpen(HseDestination.NOTIFICATIONS) }) {
                        Icon(Icons.Rounded.Notifications, null, tint = Color.White)
                    }
                    if (unread > 0) {
                        Surface(
                            shape = CircleShape, color = HseColors.DangerRed,
                            modifier = Modifier.size(18.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    JalaliDate.toFa(if (unread > 9) 9 else unread),
                                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f))
                HseLogo(size = 52)
                Box(Modifier.weight(1f))
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "به سامانه جامع HSE خوش آمدید",
                color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "${JalaliDate.full(System.currentTimeMillis())}",
                color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        Spacer(Modifier.height(16.dp))

        // کارت‌های آماری ۲×۲ (مطابق طرح)
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    icon = Icons.Rounded.Description, value = JalaliDate.toFa(stats.instructions),
                    label = "دستورالعمل‌های کاری", color = HseColors.SafetyGreen,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    icon = Icons.Rounded.FactCheck, value = JalaliDate.toFa(stats.checklistsApproved),
                    label = "چک‌لیست‌های تأییدشده", color = HseColors.OrgBlue,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    icon = Icons.Rounded.ReportProblem, value = JalaliDate.toFa(stats.urgentReports),
                    label = "گزارش‌های حادثه (فعال)", color = HseColors.DangerRed,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    icon = Icons.Rounded.Folder, value = JalaliDate.toFa(stats.activeDocs),
                    label = "اسناد و مدارک", color = HseColors.Purple,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // نوار وضعیت اتصال و همگام‌سازی
        SyncStatusBanner(
            online = sync.online || !sync.cloudMode,
            syncing = sync.syncing,
            pendingOps = sync.pendingOps,
            cloudMode = sync.cloudMode,
            lastSyncAt = sync.lastSyncAt,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(18.dp))

        // دسترسی سریع
        SectionTitle(
            "دسترسی سریع",
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(10.dp))

        val tiles = quickAccessTiles(vm)
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.chunked(2).forEach { rowTiles ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowTiles.forEach { tile ->
                        QuickTile(tile, Modifier.weight(1f)) { onOpen(tile.route) }
                    }
                    if (rowTiles.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // آخرین فعالیت‌ها
        Card(
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("آخرین فعالیت‌ها", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                if (stats.recentLogs.isEmpty()) {
                    Text(
                        "فعالیتی ثبت نشده است",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    stats.recentLogs.take(5).forEach { log ->
                        Row(
                            modifier = Modifier.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = HseColors.SafetyGreen.copy(alpha = 0.15f),
                                modifier = Modifier.size(8.dp)
                            ) {}
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${log.action} — ${log.userName}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                JalaliDate.relative(log.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

data class QuickTile(val label: String, val icon: ImageVector, val color: Color, val route: String)

private fun quickAccessTiles(vm: DashboardViewModel): List<QuickTile> {
    val t = mutableListOf<QuickTile>()
    if (vm.hasPermission(Permission.VIEW_HSE)) t += QuickTile("گزارش‌های HSE", Icons.Rounded.Shield, HseColors.SafetyGreen, HseDestination.HSE)
    if (vm.hasPermission(Permission.VIEW_FIRE)) t += QuickTile("آتش‌نشانی", Icons.Rounded.LocalFireDepartment, HseColors.DangerRed, HseDestination.FIRE)
    if (vm.hasPermission(Permission.VIEW_MEDICAL)) t += QuickTile("بهداری", Icons.Rounded.MedicalServices, HseColors.DangerRed, HseDestination.MEDICAL)
    if (vm.hasPermission(Permission.VIEW_DEFENSE)) t += QuickTile("پدافند غیرعامل", Icons.Rounded.GppGood, HseColors.OrgBlue, HseDestination.DEFENSE)
    if (vm.hasPermission(Permission.FILL_CHECKLISTS)) t += QuickTile("چک‌لیست‌ها", Icons.Rounded.FactCheck, HseColors.Purple, HseDestination.CHECKLISTS)
    t += QuickTile("دستورالعمل‌ها", Icons.Rounded.Description, HseColors.WarningOrange, HseDestination.INSTRUCTIONS)
    if (vm.hasPermission(Permission.VIEW_DOCS)) t += QuickTile("کنترل اسناد", Icons.Rounded.Folder, HseColors.Teal, HseDestination.DOCUMENTS)
    if (vm.hasPermission(Permission.VIEW_REPORTS)) t += QuickTile("گزارش‌ها", Icons.Rounded.BarChart, HseColors.SafetyGreen, HseDestination.REPORTS)
    return t
}

@Composable
private fun QuickTile(tile: QuickTile, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 18.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(tile.color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(tile.icon, null, tint = tile.color, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(tile.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
