package ir.hse.system.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hse.system.R
import ir.hse.system.core.data.db.ActivityLogEntity
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.RolePermissions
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
    val permissions = remember(user) {
        user?.let { RolePermissions.of(Role.from(it.role)) } ?: emptySet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HseColors.Background)
            .verticalScroll(rememberScrollState())
    ) {
        DashboardHero(user = user, unread = unread) { onOpen(HseDestination.NOTIFICATIONS) }

        // برگه اصلی که روی لبه پایین هدر قرار می‌گیرد
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-26).dp)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(HseColors.Background)
                .padding(top = 18.dp, bottom = 26.dp)
        ) {
            StatsGrid(stats = stats, onOpen = onOpen)

            Spacer(Modifier.height(12.dp))

            SyncStatusBanner(
                online = sync.online,
                syncing = sync.syncing,
                pendingOps = sync.pendingOps,
                cloudMode = sync.cloudMode,
                lastSyncAt = sync.lastSyncAt,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) { onOpen(HseDestination.SYNC) }

            Spacer(Modifier.height(18.dp))

            Text(
                "دسترسی سریع",
                color = HseColors.DarkBlue, fontSize = 15.5.sp, fontWeight = FontWeight.Bold,
                fontFamily = Vazirmatn,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(10.dp))

            QuickAccessGrid(permissions, onOpen)

            Spacer(Modifier.height(18.dp))

            RecentActivities(stats.recentLogs, Modifier.padding(horizontal = 16.dp))
        }
    }
}

// ---------------------------------------------------------------- هدر داشبورد

@Composable
private fun DashboardHero(user: UserEntity?, unread: Int, onBell: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().height(322.dp)) {
        Image(
            painter = painterResource(R.drawable.hero_dashboard),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        )
        // پوشش رنگی آبی تیره برای خوانایی
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    listOf(
                        HseColors.NavyDeep.copy(alpha = 0.82f),
                        HseColors.NavyDeep.copy(alpha = 0.55f),
                        HseColors.NavyDeep.copy(alpha = 0.42f)
                    )
                )
            )
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        HseColors.NavyDeep.copy(alpha = 0.55f),
                        HseColors.NavyDeep.copy(alpha = 0.25f),
                        HseColors.NavyDeep.copy(alpha = 0.92f)
                    )
                )
            )
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // ردیف بالا: پروفایل (راست) + زنگ اعلان (چپ)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val fullName = user?.fullName?.takeIf { it.isNotBlank() } ?: "کاربر سامانه"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(HseColors.BrightGreen, HseColors.OrgBlue))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                initialsOf(fullName), color = Color.White, fontSize = 16.sp,
                                fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(HseColors.BrightGreenSoft)
                                .border(2.dp, HseColors.NavyDeep, CircleShape)
                                .align(Alignment.BottomStart)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            fullName, color = Color.White, fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold, fontFamily = Vazirmatn, maxLines = 1
                        )
                        Text(
                            user?.let { Role.from(it.role).fa } ?: "",
                            color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontFamily = Vazirmatn
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                Box {
                    IconButton(onClick = onBell) {
                        Icon(Icons.Rounded.Notifications, "اعلان‌ها", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    if (unread > 0) {
                        Surface(
                            shape = CircleShape,
                            color = HseColors.RedBright,
                            modifier = Modifier.size(18.dp).align(Alignment.TopEnd)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    JalaliDate.toFa(if (unread > 9) 9 else unread),
                                    color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            // لوگو، نام مجتمع و خوش‌آمد (وسط)
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                MiscoLogoBadge(logoHeight = 36.dp, corner = 12.dp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "مجتمع فولاد بافق",
                    color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                )
                Text(
                    "سامانه جامع مدیریت ایمنی، بهداشت و محیط زیست (HSE)",
                    color = Color.White.copy(alpha = 0.9f), fontSize = 11.5.sp, fontFamily = Vazirmatn
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.CalendarMonth, null, tint = Color.White.copy(alpha = 0.95f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                JalaliDate.full(System.currentTimeMillis()),
                                color = Color.White, fontSize = 12.sp, fontFamily = Vazirmatn
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = HseColors.BrightGreen.copy(alpha = 0.9f)
                    ) {
                        Text(
                            "HSE",
                            color = HseColors.NavyDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            fontFamily = Vazirmatn, letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun initialsOf(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "HSE"
        parts.size == 1 -> parts[0].take(1)
        else -> parts[0].take(1) + parts[1].take(1)
    }
}

// ---------------------------------------------------------------- کارت‌های آماری

@Composable
private fun StatsGrid(stats: DashboardStats, onOpen: (String) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(
                icon = Icons.Rounded.Description, color = HseColors.SkyBlue,
                value = stats.instructions, label = "دستورالعمل‌های کاری",
                trend = stats.instructionsTrend, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.INSTRUCTIONS) }
            StatBox(
                icon = Icons.Rounded.Check, color = HseColors.BrightGreen,
                value = stats.checklistsCompleted, label = "چک‌لیست‌های تکمیل‌شده",
                trend = stats.checklistsTrend, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.CHECKLISTS) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(
                icon = Icons.Rounded.Folder, color = HseColors.Violet,
                value = stats.docsTotal, label = "اسناد و مدارک",
                trend = stats.docsTrend, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.DOCUMENTS) }
            StatBox(
                icon = Icons.Rounded.Warning, color = HseColors.RedBright,
                value = stats.incidents, label = "گزارش‌های حادثه",
                trend = stats.incidentsTrend, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.HSE) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(
                icon = Icons.Rounded.Eco, color = HseColors.SafetyGreen,
                value = stats.envRecords, label = "رکوردهای محیط زیست",
                trend = null, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.ENV) }
            StatBox(
                icon = Icons.Rounded.FireExtinguisher, color = HseColors.WarningOrange,
                value = stats.fireEquipment, label = "تجهیزات آتش‌نشانی",
                trend = null, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.FIRE) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(
                icon = Icons.Rounded.Assessment, color = HseColors.TealBright,
                value = stats.fmeaRisks, label = "ارزیابی‌های ریسک FMEA",
                trend = null, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.FMEA) }
            StatBox(
                icon = Icons.Rounded.WarningAmber, color = HseColors.RedBright,
                value = stats.fmeaHigh, label = "ریسک‌های با اولویت بالا",
                trend = null, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.FMEA) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(
                icon = Icons.Rounded.HealthAndSafety, color = HseColors.TealBright,
                value = stats.insuranceActive, label = "بیمه‌نامه‌های معتبر",
                trend = null, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.INSURANCE) }
            StatBox(
                icon = Icons.Rounded.WarningAmber, color = HseColors.WarningOrange,
                value = stats.insuranceAlerting, label = "بیمه‌نامه نیازمند تمدید",
                trend = null, modifier = Modifier.weight(1f)
            ) { onOpen(HseDestination.INSURANCE) }
        }
    }
}

@Composable
private fun StatBox(
    icon: ImageVector, color: Color, value: Int, label: String, trend: Int?,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    Card(
        modifier = modifier.height(118.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Color(0xFFEDF2F7))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 11.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    JalaliDate.toFa(value),
                    color = HseColors.DarkBlue, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    fontFamily = Vazirmatn, lineHeight = 27.sp
                )
                Text(
                    label, color = HseColors.DarkBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                    fontFamily = Vazirmatn, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                if (trend != null) {
                    val up = trend >= 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (up) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                            null,
                            tint = if (up) HseColors.BrightGreen else HseColors.RedBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${JalaliDate.toFa(if (trend > 0) "+$trend" else "$trend")}٪",
                            color = if (up) HseColors.BrightGreen else HseColors.RedBright,
                            fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                        )
                    }
                } else {
                    Text(
                        "—", color = HseColors.TextSecondary, fontSize = 11.sp,
                        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(color),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(23.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- دسترسی سریع

private data class QuickItem(
    val label: String, val icon: ImageVector, val color: Color, val route: String,
    val permissions: List<Permission> = emptyList()
)

@Composable
private fun QuickAccessGrid(permissions: Set<Permission>, onOpen: (String) -> Unit) {
    val all = listOf(
        QuickItem("پدافند غیرعامل", Icons.Rounded.GppGood, HseColors.SkyBlue, HseDestination.DEFENSE, listOf(Permission.VIEW_DEFENSE)),
        QuickItem("آتش‌نشانی", Icons.Rounded.FireExtinguisher, HseColors.RedBright, HseDestination.FIRE, listOf(Permission.VIEW_FIRE)),
        QuickItem("بهداری", Icons.Rounded.MedicalServices, HseColors.RedBright, HseDestination.MEDICAL, listOf(Permission.VIEW_MEDICAL)),
        QuickItem("HSE گزارش‌ها", Icons.Rounded.HealthAndSafety, HseColors.SafetyGreen, HseDestination.HSE, listOf(Permission.VIEW_HSE)),
        QuickItem("محیط زیست", Icons.Rounded.Eco, HseColors.SafetyGreen, HseDestination.ENV, listOf(Permission.VIEW_ENV)),
        QuickItem("ارزیابی FMEA", Icons.Rounded.Assessment, HseColors.TealBright, HseDestination.FMEA, listOf(Permission.VIEW_FMEA)),
        QuickItem("گزارش‌ها", Icons.Rounded.BarChart, HseColors.BrightGreen, HseDestination.REPORTS, listOf(Permission.VIEW_REPORTS)),
        QuickItem("کنترل اسناد", Icons.Rounded.Folder, HseColors.TealBright, HseDestination.DOCUMENTS, listOf(Permission.VIEW_DOCS)),
        QuickItem("دستورالعمل‌ها", Icons.Rounded.Description, HseColors.Amber, HseDestination.INSTRUCTIONS),
        QuickItem("چک‌لیست‌ها", Icons.AutoMirrored.Rounded.Assignment, HseColors.Violet, HseDestination.CHECKLISTS, listOf(Permission.FILL_CHECKLISTS, Permission.MANAGE_CHECKLISTS)),
        QuickItem("بیمه‌نامه‌ها", Icons.Rounded.HealthAndSafety, HseColors.TealBright, HseDestination.INSURANCE, listOf(Permission.VIEW_INSURANCE))
    )
    val items = all.filter { item ->
        item.permissions.isEmpty() || item.permissions.any { it in permissions }
    }

    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        items.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { item ->
                    QuickTile(item, Modifier.weight(1f)) { onOpen(item.route) }
                }
                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun QuickTile(item: QuickItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Color(0xFFEDF2F7))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(item.icon, null, tint = item.color, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(7.dp))
            Text(
                item.label, color = HseColors.DarkBlue, fontSize = 10.sp,
                fontWeight = FontWeight.Bold, fontFamily = Vazirmatn,
                textAlign = TextAlign.Center, lineHeight = 13.5.sp, maxLines = 1,
                softWrap = false, overflow = TextOverflow.Visible
            )
        }
    }
}

// ---------------------------------------------------------------- آخرین فعالیت‌ها

@Composable
private fun RecentActivities(logs: List<ActivityLogEntity>, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Color(0xFFEDF2F7))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, null, tint = HseColors.DarkBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "آخرین فعالیت‌ها", color = HseColors.DarkBlue, fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                )
            }
            Spacer(Modifier.height(4.dp))
            if (logs.isEmpty()) {
                Text(
                    "هنوز فعالیتی ثبت نشده است. پس از ثبت گزارش، تکمیل چک‌لیست یا انتشار دستورالعمل، آخرین رویدادها اینجا نمایش داده می‌شود.",
                    color = HseColors.TextSecondary, fontSize = 12.sp, fontFamily = Vazirmatn,
                    lineHeight = 20.sp, modifier = Modifier.padding(vertical = 10.dp)
                )
            } else {
                val visible = logs.take(4)
                visible.forEachIndexed { index, log ->
                    ActivityRow(log)
                    if (index < visible.size - 1) {
                        HorizontalDivider(color = Color(0xFFEEF2F6), thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(log: ActivityLogEntity) {
    val (icon, color) = activityStyle(log.action)
    val title = if (log.userName.isNotBlank() && log.userName != "سامانه" && !log.action.contains(log.userName))
        "${log.action} توسط ${log.userName}" else log.action
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            title, color = HseColors.DarkBlue, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            fontFamily = Vazirmatn, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            JalaliDate.relative(log.timestamp), color = HseColors.TextSecondary,
            fontSize = 10.5.sp, fontFamily = Vazirmatn, maxLines = 1
        )
    }
}

private fun activityStyle(action: String): Pair<ImageVector, Color> = when {
    action.contains("FMEA") || action.contains("ریسک") -> Icons.Rounded.Assessment to HseColors.TealBright
    action.contains("محیط زیست") || action.contains("زیست") -> Icons.Rounded.Eco to HseColors.SafetyGreen
    action.contains("گزارش") -> Icons.Rounded.HealthAndSafety to HseColors.SafetyGreen
    action.contains("دستورالعمل") -> Icons.Rounded.Description to HseColors.SkyBlue
    action.contains("چک‌لیست") || action.contains("چک لیست") -> Icons.AutoMirrored.Rounded.Assignment to HseColors.BrightGreen
    action.contains("سند") -> Icons.Rounded.Folder to HseColors.TealBright
    action.contains("آتش") || action.contains("تجهیز") -> Icons.Rounded.FireExtinguisher to HseColors.RedBright
    action.contains("بهداری") -> Icons.Rounded.MedicalServices to HseColors.RedBright
    action.contains("پدافند") -> Icons.Rounded.GppGood to HseColors.SkyBlue
    action.contains("رمز") || action.contains("کاربر") || action.contains("نقش") -> Icons.Rounded.Person to HseColors.Violet
    action.contains("ورود") || action.contains("خروج") -> Icons.AutoMirrored.Rounded.Login to HseColors.SkyBlue
    else -> Icons.Rounded.Notifications to HseColors.OrgBlue
}
