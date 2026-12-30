package ir.hse.system.ui.sync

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hse.system.core.data.db.RecycleBinEntity
import ir.hse.system.core.data.db.SyncOpEntity
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.sync.collectionLabel
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import kotlinx.coroutines.launch

/** وضعیت همگام‌سازی: حالت ابری/محلی، صف عملیات، رفع تعارض، سطل بازیافت و تلاش مجدد */
@Composable
fun SyncStatusScreen(onBack: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val sync by container.syncEngine.state.collectAsState()
    val finishedOps by container.db.syncOpDao().observeFinished().collectAsState(emptyList())
    val pendingOps by container.db.syncOpDao().observePendingCount().collectAsState(0)
    val recycleBin by container.db.recycleBinDao().observeAll().collectAsState(emptyList())
    val lastBackup by container.session.lastBackupAt.collectAsState(0)

    var actionMessage by remember { mutableStateOf("") }
    var busyKey by remember { mutableStateOf("") }

    val conflicts = finishedOps.filter { it.lastError.startsWith("CONFLICT") }
    val failures = finishedOps.filter { !it.lastError.startsWith("CONFLICT") }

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
                        SyncRow("عملیات ناموفق", JalaliDate.toFa(failures.size), if (failures.isEmpty()) HseColors.SafetyGreen else HseColors.DangerRed)
                        SyncRow("تعارض‌های نیازمند تصمیم", JalaliDate.toFa(conflicts.size), if (conflicts.isEmpty()) HseColors.SafetyGreen else HseColors.WarningOrange)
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
                        onClick = {
                            actionMessage = ""
                            scope.launch { container.syncEngine.syncNow() }
                        },
                        enabled = sync.cloudMode && !sync.syncing && sync.online,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("همگام‌سازی اکنون")
                    }
                    if (failures.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    container.syncEngine.retryFailed()
                                    actionMessage = "عملیات ناموفق دوباره در صف ارسال قرار گرفت"
                                }
                            },
                            enabled = sync.cloudMode && sync.online && !sync.syncing,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تلاش مجدد")
                        }
                    }
                }
            }

            if (actionMessage.isNotBlank()) {
                item {
                    Text(
                        actionMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = HseColors.OrgBlue,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            if (conflicts.isNotEmpty()) {
                item {
                    Text(
                        "تعارض‌های همگام‌سازی",
                        style = MaterialTheme.typography.titleMedium,
                        color = HseColors.WarningOrange
                    )
                }
                items(conflicts, key = { "conflict-" + it.id }) { op ->
                    ConflictCard(
                        op = op,
                        busy = busyKey == op.id,
                        onKeepMine = {
                            busyKey = op.id
                            scope.launch {
                                val ok = runCatching {
                                    container.syncEngine.resolveKeepMine(op.collection, op.entityId)
                                }.getOrDefault(false)
                                actionMessage = if (ok)
                                    "نسخه این دستگاه برای «${collectionLabel(op.collection)}» برای ارسال به سرور ثبت شد"
                                else
                                    "رکورد محلی برای «${collectionLabel(op.collection)}» یافت نشد"
                                busyKey = ""
                            }
                        },
                        onTakeServer = {
                            busyKey = op.id
                            scope.launch {
                                val ok = runCatching {
                                    container.syncEngine.resolveTakeServer(op.collection, op.entityId)
                                }.getOrDefault(false)
                                actionMessage = if (ok)
                                    "نسخه سرور جایگزین نسخه محلی «${collectionLabel(op.collection)}» شد"
                                else
                                    "دریافت نسخه سرور ناموفق بود؛ اتصال اینترنت را بررسی کنید"
                                busyKey = ""
                            }
                        }
                    )
                }
            }

            if (failures.isNotEmpty()) {
                item {
                    Text(
                        "عملیات ناموفق",
                        style = MaterialTheme.typography.titleMedium,
                        color = HseColors.DangerRed
                    )
                }
                items(failures, key = { "fail-" + it.id }) { op ->
                    ListItemCard(
                        title = "${collectionLabel(op.collection)} — ${if (op.opType == "UPSERT") "ذخیره" else "حذف"}",
                        subtitle = op.lastError.ifBlank { "خطای نامشخص در ارسال به سرور" },
                        icon = Icons.Rounded.Error,
                        iconColor = HseColors.DangerRed,
                        trailing = { StatusChip("ناموفق", HseColors.DangerRed) }
                    )
                }
            }

            if (recycleBin.isNotEmpty()) {
                item {
                    Text("سطل بازیافت", style = MaterialTheme.typography.titleMedium, color = HseColors.OrgBlue)
                }
                item {
                    Text(
                        "رکوردهای حذف‌شده تا ۳۰ روز قابل بازیابی هستند و پس از بازیابی دوباره با سرور همگام می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(recycleBin, key = { "bin-" + it.id }) { item ->
                    RecycleBinCard(
                        item = item,
                        busy = busyKey == item.id,
                        onRestore = {
                            busyKey = item.id
                            scope.launch {
                                val ok = runCatching {
                                    container.syncEngine.restoreFromRecycleBin(item.id)
                                }.getOrDefault(false)
                                actionMessage = if (ok)
                                    "«${item.title}» با موفقیت بازیابی شد"
                                else
                                    "بازیابی «${item.title}» ناموفق بود"
                                busyKey = ""
                            }
                        }
                    )
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = HseColors.LightBlue), shape = RoundedCornerShape(14.dp)) {
                    Text(
                        "راهنما: هر تغییر در گوشی‌های دیگر پس از اتصال اینترنت به‌صورت خودکار دریافت و نمایش داده می‌شود. در صورت ویرایش هم‌زمان یک رکورد توسط دو کاربر، سیستم تعارض را ثبت می‌کند و نسخه این دستگاه به‌طور موقت حفظ می‌شود؛ در بخش «تعارض‌های همگام‌سازی» می‌توانید نسخه نهایی را انتخاب کنید.",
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
private fun ConflictCard(
    op: SyncOpEntity,
    busy: Boolean,
    onKeepMine: () -> Unit,
    onTakeServer: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WarningAmber, null, tint = HseColors.WarningOrange, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${collectionLabel(op.collection)} — ${if (op.opType == "UPSERT") "ذخیره" else "حذف"}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "زمان ثبت: ${JalaliDate.dateTime(op.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusChip("تعارض", HseColors.WarningOrange)
            }
            Text(
                "این رکورد هم‌زمان روی دستگاه دیگری نیز تغییر کرده است. مشخص کنید کدام نسخه نهایی باشد:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onKeepMine,
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("نگه‌داشتن نسخه من", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onTakeServer,
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("دریافت نسخه سرور", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RecycleBinCard(
    item: RecycleBinEntity,
    busy: Boolean,
    onRestore: () -> Unit
) {
    ListItemCard(
        title = item.title.ifBlank { item.entityId },
        subtitle = "${collectionLabel(item.collection)} • حذف توسط ${item.deletedByName.ifBlank { "کاربر" }} • ${JalaliDate.dateTime(item.deletedAt)}",
        icon = Icons.Rounded.DeleteOutline,
        iconColor = HseColors.WarningOrange,
        trailing = {
            TextButton(onClick = onRestore, enabled = !busy) {
                Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("بازیابی")
            }
        }
    )
}

@Composable
private fun SyncRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall, color = color)
    }
}
