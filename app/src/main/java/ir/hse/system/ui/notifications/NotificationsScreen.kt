package ir.hse.system.ui.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import ir.hse.system.core.data.db.NotificationEntity
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.navigation.HseDestination
import kotlinx.coroutines.launch

private enum class NotificationFilter { ALL, UNREAD }

/** صفحه اعلان‌ها: مرکز اعلان‌های محلی با فیلتر، علامت‌گذاری، حذف و پرش به بخش مرتبط */
@Composable
fun NotificationsScreen(onOpen: (String) -> Unit) {
    val container = appContainer()
    val notifications by container.db.notificationDao().observeAll().collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf(NotificationFilter.ALL) }
    val unread = notifications.count { !it.read }
    val filtered = when (filter) {
        NotificationFilter.ALL -> notifications
        NotificationFilter.UNREAD -> notifications.filter { !it.read }
    }

    SectionScaffold(
        title = "اعلان‌ها",
        onBack = null,
        actions = {
            if (unread > 0) {
                TextButton(onClick = { scope.launch { container.db.notificationDao().markAllRead() } }) {
                    Text("خواندن همه")
                }
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filter == NotificationFilter.ALL,
                onClick = { filter = NotificationFilter.ALL },
                label = { Text("همه (${JalaliDate.toFa(notifications.size)})") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = filter == NotificationFilter.UNREAD,
                onClick = { filter = NotificationFilter.UNREAD },
                label = { Text("خوانده‌نشده (${JalaliDate.toFa(unread)})") },
                modifier = Modifier.weight(1f)
            )
        }
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    if (notifications.isEmpty()) "اعلانی وجود ندارد" else "اعلان خوانده‌نشده‌ای وجود ندارد",
                    icon = Icons.Rounded.Notifications
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { n ->
                    NotificationCard(
                        notification = n,
                        onClick = {
                            scope.launch {
                                if (!n.read) container.db.notificationDao().markRead(n.id)
                                notificationRoute(n.type)?.let(onOpen)
                            }
                        },
                        onDelete = { scope.launch { container.db.notificationDao().delete(n.id) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(notification: NotificationEntity, onClick: () -> Unit, onDelete: () -> Unit) {
    val n = notification
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (n.read) MaterialTheme.colorScheme.surface else HseColors.LightBlue
        ),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val (icon, color) = notificationStyle(n.type)
            Icon(icon, null, tint = color)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(n.title, style = MaterialTheme.typography.titleSmall)
                if (n.body.isNotBlank()) {
                    Text(
                        n.body, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    JalaliDate.relative(n.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!n.read) {
                Surface(
                    shape = CircleShape,
                    color = HseColors.OrgBlue,
                    modifier = Modifier.size(8.dp)
                ) {}
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline, "حذف اعلان",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun notificationStyle(type: String): Pair<ImageVector, Color> = when (type) {
    "HSE" -> Icons.Rounded.ReportProblem to HseColors.DangerRed
    "CHECKLIST" -> Icons.Rounded.FactCheck to HseColors.Purple
    "INSTRUCTION" -> Icons.Rounded.Description to HseColors.SafetyGreen
    "FIRE" -> Icons.Rounded.LocalFireDepartment to HseColors.DangerRed
    "FMEA" -> Icons.Rounded.Assessment to HseColors.TealBright
    "INSURANCE" -> Icons.Rounded.HealthAndSafety to HseColors.TealBright
    "ENV" -> Icons.Rounded.Eco to HseColors.SafetyGreen
    "DEFENSE" -> Icons.Rounded.Shield to HseColors.Amber
    "MEDICAL" -> Icons.Rounded.LocalHospital to HseColors.OrgBlue
    "DOCUMENT" -> Icons.Rounded.FolderOpen to HseColors.WarningOrange
    else -> Icons.Rounded.Info to HseColors.OrgBlue
}

private fun notificationRoute(type: String): String? = when (type) {
    "HSE" -> HseDestination.HSE
    "CHECKLIST" -> HseDestination.CHECKLISTS
    "INSTRUCTION" -> HseDestination.INSTRUCTIONS
    "ENV" -> HseDestination.ENV
    "FIRE" -> HseDestination.FIRE
    "FMEA" -> HseDestination.FMEA
    "INSURANCE" -> HseDestination.INSURANCE
    "DEFENSE" -> HseDestination.DEFENSE
    "MEDICAL" -> HseDestination.MEDICAL
    "DOCUMENT" -> HseDestination.DOCUMENTS
    else -> null
}
