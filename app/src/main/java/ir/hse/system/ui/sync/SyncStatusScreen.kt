package ir.hse.system.ui.sync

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.sync.collectionLabel
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer

/** وضعیت همگام‌سازی: حالت ابری/محلی، صف عملیات، خطاها و تعارض‌ها */
@Composable
fun SyncStatusScreen(onBack: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val sync by container.syncEngine.state.collectAsState()
    val finishedOps by container.db.syncOpDao().observeFinished().collectAsState(emptyList())
    val pendingOps by container.db.syncOpDao().observePendingCount().collectAsState(0)
    val lastBackup by container.session.lastBackupAt.collectAsState(0)

    SectionScaffold(title = "وضعیت همگام‌سازی", onBack = onBack) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (sync.cloudMode) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                null,
                                tint = if (sync.cloudMode) HseColors.SafetyGreen else HseColors.WarningOrange
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    if (sync.cloudMode) "حالت ابری (همگام‌سازی فعال)" else "حالت محلی",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    if (sync.cloudMode)
                                        "اطلاعات بین همه دستگاه‌های نصب‌شده همگام می‌شود"
                                    else
                                        "برای فعال‌سازی همگام‌سازی، فایل google-services.json را اضافه و اپ را مجدد بیلد کنید",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider()
                        SyncRow("اتصال اینترنت", if (sync.online) "آنلاین" else "آفلاین", if (sync.online) HseColors.SafetyGreen else HseColors.DangerRed)
                        SyncRow("وضعیت همگام‌سازی", if (sync.syncing) "در حال اجرا…" else "آماده", if (sync.syncing) HseColors.WarningOrange else HseColors.SafetyGreen)
                        SyncRow("عملیات در صف ارسال", JalaliDate.toFa(pendingOps), if (pendingOps > 0) HseColors.WarningOrange else HseColors.SafetyGreen)
                        if (sync.lastSyncAt > 0)
                            SyncRow("آخرین همگام‌سازی", JalaliDate.dateTime(sync.lastSyncAt), HseColors.OrgBlue)
                        if (lastBackup > 0)
                            SyncRow("آخرین پشتیبان‌گیری", JalaliDate.dateTime(lastBackup), HseColors.OrgBlue)
                        if (sync.lastError.isNotBlank()) {
                            SyncRow("آخرین خطا", sync.lastError, HseColors.DangerRed)
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { scope.launch { container.syncEngine.syncNow() } },
                        enabled = sync.cloudMode && !sync.syncing && sync.online,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("همگام‌سازی اکنون")
                    }
                }
            }

            if (finishedOps.isNotEmpty()) {
                item { SectionTitle("آخرین عملیات همگام‌سازی") }
                items(finishedOps, key = { it.id }) { op ->
                    val isConflict = op.lastError.startsWith("CONFLICT")
                    ListItemCard(
                        title = "${collectionLabel(op.collection)} — ${if (op.opType == "UPSERT") "ذخیره" else "حذف"}",
                        subtitle = op.lastError.ifBlank { "با موفقیت انجام شد" },
                        icon = when {
                            isConflict -> Icons.Rounded.WarningAmber
                            op.state == "FAILED" -> Icons.Rounded.Error
                            else -> Icons.Rounded.CheckCircle
                        },
                        iconColor = when {
                            isConflict -> HseColors.WarningOrange
                            op.state == "FAILED" -> HseColors.DangerRed
                            else -> HseColors.SafetyGreen
                        },
                        trailing = {
                            StatusChip(
                                when {
                                    isConflict -> "تعارض"
                                    op.state == "FAILED" -> "ناموفق"
                                    else -> "موفق"
                                },
                                when {
                                    isConflict -> HseColors.WarningOrange
                                    op.state == "FAILED" -> HseColors.DangerRed
                                    else -> HseColors.SafetyGreen
                                }
                            )
                        }
                    )
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = HseColors.LightBlue), shape = RoundedCornerShape(14.dp)) {
                    Text(
                        "راهنما: هر تغییر در گوشی‌های دیگر پس از اتصال اینترنت به‌صورت خودکار دریافت و نمایش داده می‌شود. در صورت ویرایش هم‌زمان یک رکورد توسط دو کاربر، سیستم تعارض را ثبت می‌کند و نسخه این دستگاه حفظ می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = HseColors.TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall, color = color)
    }
}
