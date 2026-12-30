package ir.hse.system.ui.logs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.RolePermissions
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer

/** تاریخچه کامل فعالیت کاربران (نیازمند مجوز VIEW_LOGS) با جستجو */
@Composable
fun LogsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val userId by produceState<String?>(null) { value = container.session.currentUserId() }
    val user by container.db.userDao().observeById(userId ?: "").collectAsState(null)
    val role = user?.let { Role.from(it.role) }
    val canView = role?.let { RolePermissions.of(it).contains(Permission.VIEW_LOGS) } == true
    val logs by container.db.logDao().observeAll().collectAsState(emptyList())
    var query by remember { mutableStateOf("") }

    val filtered = remember(logs, query) {
        val q = query.trim()
        if (q.isBlank()) logs
        else logs.filter {
            it.action.contains(q, ignoreCase = true) ||
                it.detail.contains(q, ignoreCase = true) ||
                it.userName.contains(q, ignoreCase = true)
        }
    }

    SectionScaffold(title = "تاریخچه فعالیت‌ها", onBack = onBack) {
        if (!canView) {
            EmptyState("مجوز مشاهده تاریخچه فعالیت‌ها را ندارید", icon = Icons.Rounded.Lock)
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("جستجو در اقدام، توضیحات یا کاربر") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, null) }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            )
            if (filtered.isEmpty()) {
                EmptyState(
                    if (query.isBlank()) "فعالیتی ثبت نشده است" else "فعالیتی با این عبارت یافت نشد",
                    icon = Icons.Rounded.History
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            "مجموع ${JalaliDate.toFa(filtered.size)} رویداد",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(filtered, key = { it.id }) { log ->
                        Card(shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        log.action,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        JalaliDate.dateTime(log.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (log.detail.isNotBlank()) {
                                    Text(
                                        log.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Person, null, tint = HseColors.OrgBlue, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(log.userName, style = MaterialTheme.typography.labelSmall, color = HseColors.OrgBlue)
                                    Spacer(Modifier.weight(1f))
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
            }
        }
    }
}
