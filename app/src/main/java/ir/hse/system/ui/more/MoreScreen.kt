package ir.hse.system.ui.more

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hse.system.R
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.designsystem.*
import ir.hse.system.ui.navigation.HseDestination

/** منوی بیشتر: همه بخش‌ها بر اساس مجوز نقش فعلی */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(onNavigate: (String) -> Unit) {
    val container = ir.hse.system.ui.common.appContainer()
    val userId by produceState<String?>(null) {
        value = container.session.currentUserId()
    }
    val user by container.db.userDao().observeById(userId ?: "").collectAsState(null)
    val sync by container.syncEngine.state.collectAsState()
    val pendingRequests by container.db.accountRequestDao().observePendingCount().collectAsState(0)

    val role = user?.let { ir.hse.system.core.data.model.Role.from(it.role) }
    val permissions = role?.let { ir.hse.system.core.data.model.RolePermissions.of(it) } ?: emptySet()

    data class Item(val route: String, val label: String, val desc: String, val icon: ImageVector, val color: Color, val need: Permission? = null)

    val items = listOf(
        Item(HseDestination.USERS, "مدیریت کاربران", "ایجاد کاربر، نقش‌ها و مجوزها", Icons.Rounded.ManageAccounts, HseColors.OrgBlue, Permission.MANAGE_USERS),
        Item(HseDestination.SYNC, "وضعیت همگام‌سازی", "صف ارسال، تعارض‌ها و سطل بازیافت", Icons.Rounded.CloudSync, HseColors.SafetyGreen),
        Item(HseDestination.LOGS, "تاریخچه فعالیت‌ها", "گزارش کامل رویدادها و اقدامات کاربران", Icons.Rounded.History, HseColors.Purple, Permission.VIEW_LOGS),
        Item(HseDestination.CHECKLISTS, "چک‌لیست‌ها", "قالب‌ها و نتایج تکمیل‌شده", Icons.Rounded.FactCheck, HseColors.Purple, Permission.FILL_CHECKLISTS),
        Item(HseDestination.DOCUMENTS, "کنترل اسناد", "شماره‌گذاری، نسخه و وضعیت", Icons.Rounded.Folder, HseColors.Teal, Permission.VIEW_DOCS),
        Item(HseDestination.INSTRUCTIONS, "دستورالعمل‌ها", "انتشار و ثبت مطالعه", Icons.Rounded.Description, HseColors.WarningOrange),
        Item(HseDestination.HSE, "گزارش‌های HSE", "شرایط و رفتار ناایمن، حوادث", Icons.Rounded.Shield, HseColors.SafetyGreen, Permission.VIEW_HSE),
        Item(HseDestination.FIRE, "آتش‌نشانی", "تجهیزات و بازدیدهای دوره‌ای", Icons.Rounded.LocalFireDepartment, HseColors.DangerRed, Permission.VIEW_FIRE),
        Item(HseDestination.MEDICAL, "بهداری", "رکوردهای پزشکی محرمانه", Icons.Rounded.MedicalServices, HseColors.DangerRed, Permission.VIEW_MEDICAL),
        Item(HseDestination.DEFENSE, "پدافند غیرعامل", "آسیب‌پذیری و اقدامات حفاظتی", Icons.Rounded.GppGood, HseColors.OrgBlue, Permission.VIEW_DEFENSE),
        Item(HseDestination.ENV, "محیط زیست", "پسماند، پساب، هوا، مواد خطرناک و پایش", Icons.Rounded.Eco, HseColors.SafetyGreen, Permission.VIEW_ENV),
        Item(HseDestination.FMEA, "ارزیابی ریسک FMEA", "کاربرگ رسمی، امتیازدهی S/O/D و همیار هوشمند", Icons.Rounded.Assessment, HseColors.TealBright, Permission.VIEW_FMEA),
        Item(HseDestination.INSURANCE, "بیمه‌نامه‌ها", "پیمانکاران و مجتمع؛ ثبت، تمدید و هشدار انقضا", Icons.Rounded.HealthAndSafety, HseColors.TealBright, Permission.VIEW_INSURANCE),
        Item(HseDestination.REPORTS, "گزارش‌های مدیریتی", "آمار، روند و خروجی PDF/Excel", Icons.Rounded.BarChart, HseColors.SafetyGreen, Permission.VIEW_REPORTS)
    ).filter { it.need == null || permissions.contains(it.need) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            // هدر وضعیت
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = HseColors.DarkBlue)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    MiscoLogoBadge(logoHeight = 24.dp, corner = 8.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(user?.fullName ?: "کاربر", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text(
                            role?.fa ?: "",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Box(
                        modifier = Modifier.size(46.dp).clip(CircleShape).background(
                            if (sync.cloudMode) HseColors.SafetyGreen else HseColors.WarningOrange
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (sync.cloudMode) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            null, tint = Color.White, modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(4.dp).height(16.dp).clip(RoundedCornerShape(2.dp)).background(HseColors.OrgBlue))
                Spacer(Modifier.width(8.dp))
                Text(
                    "بخش‌های سامانه",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = HseColors.DarkBlue,
                    modifier = Modifier.weight(1f)
                )
                StatusChip("${ir.hse.system.core.util.JalaliDate.toFa(items.size)} بخش", HseColors.OrgBlue)
            }
        }
        items(items.size) { index ->
            val item = items[index]
            Card(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().clickable { onNavigate(item.route) }
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(item.color.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(item.icon, null, tint = item.color, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            item.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.route == HseDestination.USERS && pendingRequests > 0) {
                        Badge(
                            containerColor = HseColors.DangerRed,
                            contentColor = Color.White
                        ) { Text(ir.hse.system.core.util.JalaliDate.toFa(pendingRequests)) }
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            // کارت معرفی مجتمع و سامانه
            Card(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
                    Image(
                        painter = painterResource(R.drawable.photo_mill),
                        contentDescription = "خط تولید مجتمع فولاد بافق",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(
                                    HseColors.NavyDeep.copy(alpha = 0.25f),
                                    HseColors.NavyDeep.copy(alpha = 0.88f)
                                )
                            )
                        )
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiscoLogoBadge(logoHeight = 30.dp, corner = 10.dp)
                        Column {
                            Text(
                                "مجتمع فولاد بافق",
                                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                fontFamily = Vazirmatn
                            )
                            Text(
                                "سامانه جامع مدیریت ایمنی، بهداشت و محیط زیست (HSE)",
                                color = Color.White.copy(alpha = 0.9f), fontSize = 11.5.sp, fontFamily = Vazirmatn
                            )
                        }
                    }
                }
            }
        }
    }
}
