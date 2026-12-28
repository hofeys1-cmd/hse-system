package ir.hse.system.ui.notifications

import androidx.compose.foundation.clickable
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
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.appContainer
import kotlinx.coroutines.launch

/** صفحه اعلان‌ها: اعلان‌های محلی سامانه + فیلتر خوانده/نخوانده */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen() {
    val container = appContainer()
    val notifications by container.db.notificationDao().observeAll().collectAsState(emptyList())
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("اعلان‌ها") },
                actions = {
                    TextButton(onClick = { scope.launch { container.db.notificationDao().markAllRead() } }) {
                        Text("خواندن همه")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        if (notifications.isEmpty()) {
            Column(
                modifier = Modifier.padding(padding).fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                EmptyState("اعلانی وجود ندارد", icon = Icons.Rounded.Notifications)
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { n ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (n.read) MaterialTheme.colorScheme.surface
                            else HseColors.LightBlue
                        ),
                        modifier = Modifier.fillMaxWidth().clickable {
                            scope.launch { container.db.notificationDao().markRead(n.id) }
                        }
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            val (icon, color) = when (n.type) {
                                "HSE" -> Icons.Rounded.ReportProblem to HseColors.DangerRed
                                "CHECKLIST" -> Icons.Rounded.FactCheck to HseColors.Purple
                                "INSTRUCTION" -> Icons.Rounded.Description to HseColors.SafetyGreen
                                else -> Icons.Rounded.Info to HseColors.OrgBlue
                            }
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
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = HseColors.OrgBlue,
                                    modifier = Modifier.size(8.dp)
                                ) {}
                            }
                        }
                    }
                }
            }
        }
    }
}
