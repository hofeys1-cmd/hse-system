package ir.hse.system.ui.hse

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.HseReportEntity
import ir.hse.system.core.data.model.*
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.HseViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import coil.compose.AsyncImage
import java.io.File

/** صفحه گزارش‌های HSE: شرایط/رفتار ناایمن، حوادث، شبه‌حوادث و اقدامات اصلاحی */
@Composable
fun HseScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: HseViewModel = viewModel(initializer = { HseViewModel(container) })
    val reports by vm.reports.collectAsState()
    val users by vm.users.collectAsState()
    val user by vm.user.collectAsState()
    val canEdit by vm.canEditFlow.collectAsState()

    var filterType by remember { mutableStateOf<HseReportType?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<HseReportEntity?>(null) }

    val filtered = reports.filter { filterType == null || HseReportType.from(it.type) == filterType }

    SectionScaffold(
        title = "گزارش‌های HSE",
        onBack = onBack,
        actions = {
            if (canEdit) {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Rounded.Add, "ثبت گزارش جدید")
                }
            }
        }
    ) {
        // فیلترها
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterType == null,
                onClick = { filterType = null },
                label = { Text("همه") }
            )
            FilterChip(
                selected = filterType == HseReportType.INCIDENT,
                onClick = { filterType = if (filterType == HseReportType.INCIDENT) null else HseReportType.INCIDENT },
                label = { Text("حوادث") }
            )
            FilterChip(
                selected = filterType == HseReportType.NEAR_MISS,
                onClick = { filterType = if (filterType == HseReportType.NEAR_MISS) null else HseReportType.NEAR_MISS },
                label = { Text("شبه‌حادثه") }
            )
            FilterChip(
                selected = filterType == HseReportType.UNSAFE_CONDITION,
                onClick = { filterType = if (filterType == HseReportType.UNSAFE_CONDITION) null else HseReportType.UNSAFE_CONDITION },
                label = { Text("شرایط ناایمن") }
            )
            FilterChip(
                selected = filterType == HseReportType.UNSAFE_BEHAVIOR,
                onClick = { filterType = if (filterType == HseReportType.UNSAFE_BEHAVIOR) null else HseReportType.UNSAFE_BEHAVIOR },
                label = { Text("رفتار ناایمن") }
            )
            FilterChip(
                selected = filterType == HseReportType.CORRECTIVE_ACTION,
                onClick = { filterType = if (filterType == HseReportType.CORRECTIVE_ACTION) null else HseReportType.CORRECTIVE_ACTION },
                label = { Text("اقدام اصلاحی") }
            )
        }

        if (filtered.isEmpty()) {
            EmptyState("هنوز گزارشی ثبت نشده است")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { report ->
                    ListItemCard(
                        title = report.title,
                        subtitle = "${HseReportType.from(report.type).fa} • ${report.location} • ${JalaliDate.relative(report.createdAt)}",
                        icon = Icons.Rounded.ReportProblem,
                        iconColor = severityColor(report.severity),
                        trailing = {
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusChip(HseStatus.from(report.status).fa, statusColor(report.status))
                                if (report.dueDate > 0 && report.status != "CLOSED") {
                                    Text(
                                        "مهلت: ${JalaliDate.short(report.dueDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        onClick = { detail = report }
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddReportDialog(
            users = users,
            onDismiss = { showAdd = false },
            onSubmit = { type, title, desc, location, severity, assignee, due, image ->
                vm.add(type, title, desc, location, severity, assignee, due, image)
                showAdd = false
            }
        )
    }

    detail?.let { report ->
        ReportDetailDialog(
            report = report,
            canEdit = canEdit,
            onDismiss = { detail = null },
            onStatusChange = { status, action ->
                vm.updateStatus(report, status, action)
                detail = null
            },
            onDelete = {
                vm.delete(report)
                detail = null
            }
        )
    }
}

/** دیالوگ ثبت گزارش جدید با تصویر پیوست */
@Composable
private fun AddReportDialog(
    users: List<ir.hse.system.core.data.db.UserEntity>,
    onDismiss: () -> Unit,
    onSubmit: (HseReportType, String, String, String, Severity, ir.hse.system.core.data.db.UserEntity?, Long, Uri?) -> Unit
) {
    var type by remember { mutableStateOf(HseReportType.UNSAFE_CONDITION) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(Severity.MEDIUM) }
    var assignee by remember { mutableStateOf<ir.hse.system.core.data.db.UserEntity?>(null) }
    var dueText by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(0L) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        imageUri = it
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت گزارش جدید") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DropdownField(
                    label = "نوع گزارش",
                    options = HseReportType.entries.toList(),
                    selected = type,
                    display = { it.fa },
                    onSelect = { type = it },
                    leading = Icons.Rounded.Category
                )
                HseTextField(value = title, onValueChange = { title = it }, label = "عنوان گزارش")
                HseTextField(
                    value = description, onValueChange = { description = it },
                    label = "شرح", minLines = 3, singleLine = false
                )
                HseTextField(value = location, onValueChange = { location = it }, label = "محل")
                DropdownField(
                    label = "شدت",
                    options = Severity.entries.toList(),
                    selected = severity,
                    display = { it.fa },
                    onSelect = { severity = it },
                    leading = Icons.Rounded.Warning
                )
                DropdownField(
                    label = "مسئول پیگیری (اختیاری)",
                    options = users,
                    selected = assignee,
                    display = { it.fullName },
                    onSelect = { assignee = it },
                    leading = Icons.Rounded.Person
                )
                JalaliDateField(value = dueDate, onChange = { dueDate = it }, label = "مهلت انجام (اختیاری)")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.Image, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تصویر")
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (imageUri != null) "تصویر انتخاب شد" else "بدون تصویر",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) {
                    error = "عنوان گزارش الزامی است"
                    return@Button
                }
                onSubmit(type, title.trim(), description.trim(), location.trim(), severity, assignee, dueDate, imageUri)
            }) { Text("ثبت") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

/** دیالوگ جزئیات گزارش با تغییر وضعیت و اقدام اصلاحی */
@Composable
private fun ReportDetailDialog(
    report: HseReportEntity,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onStatusChange: (HseStatus, String) -> Unit,
    onDelete: () -> Unit
) {
    var actionTaken by remember(report.id) { mutableStateOf(report.actionTaken) }
    var newStatus by remember(report.id) { mutableStateOf(HseStatus.from(report.status)) }
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(report.title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(HseReportType.from(report.type).fa, MaterialTheme.colorScheme.primary)
                    StatusChip(severitySeverityText(report.severity), severityColor(report.severity))
                    StatusChip(HseStatus.from(report.status).fa, statusColor(report.status))
                }
                if (report.description.isNotBlank())
                    Text(report.description, style = MaterialTheme.typography.bodyMedium)
                InfoRow("محل", report.location)
                InfoRow("ثبت‌کننده", report.createdBy)
                InfoRow("تاریخ ثبت", JalaliDate.dateTime(report.createdAt))
                if (report.assigneeName.isNotBlank()) InfoRow("مسئول پیگیری", report.assigneeName)
                if (report.dueDate > 0) InfoRow("مهلت انجام", JalaliDate.short(report.dueDate))

                if (report.imagePath.isNotBlank() && File(report.imagePath).exists()) {
                    AsyncImage(
                        model = File(report.imagePath),
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp))
                    )
                }

                if (canEdit) {
                    DropdownField(
                        label = "وضعیت",
                        options = HseStatus.entries.toList(),
                        selected = newStatus,
                        display = { it.fa },
                        onSelect = { newStatus = it }
                    )
                    HseTextField(
                        value = actionTaken, onValueChange = { actionTaken = it },
                        label = "اقدام اصلاحی/پیشگیرانه", minLines = 2, singleLine = false
                    )
                }
            }
        },
        confirmButton = {
            Row {
                if (canEdit) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("حذف") }
                    Button(onClick = { onStatusChange(newStatus, actionTaken.trim()) }) { Text("ذخیره تغییرات") }
                } else {
                    Button(onClick = onDismiss) { Text("بستن") }
                }
            }
        },
        dismissButton = {}
    )

    if (confirmDelete) {
        ConfirmDialog(
            title = "حذف گزارش",
            message = "گزارش «${report.title}» به سطل بازیافت منتقل می‌شود و تا ۳۰ روز قابل بازیابی است.",
            confirmText = "حذف",
            danger = true,
            onConfirm = onDelete,
            onDismiss = { confirmDelete = false }
        )
    }
}

private fun severitySeverityText(severity: String): String = Severity.from(severity).fa

@Composable
fun InfoRow(label: String, value: String) {
    if (value.isBlank()) return
    Row {
        Text(
            "$label: ",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}
