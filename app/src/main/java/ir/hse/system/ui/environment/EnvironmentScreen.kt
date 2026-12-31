package ir.hse.system.ui.environment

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.EnvironmentalRecordEntity
import ir.hse.system.core.data.model.*
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.EnvironmentViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow

/** صفحه محیط زیست: پایش، پسماند، پساب، هوا، مواد خطرناک و انطباق زیست‌محیطی */
@Composable
fun EnvironmentScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: EnvironmentViewModel = viewModel(initializer = { EnvironmentViewModel(container) })
    val records by vm.records.collectAsState()
    val canEdit by vm.canEditFlow.collectAsState()

    var showAdd by remember { mutableStateOf(false) }
    var filterType by remember { mutableStateOf<EnvironmentalType?>(null) }
    var detailTarget by remember { mutableStateOf<EnvironmentalRecordEntity?>(null) }

    val filtered = records.filter { filterType == null || EnvironmentalType.from(it.type) == filterType }
    val openCount = records.count { it.status != "CLOSED" }

    SectionScaffold(
        title = "محیط زیست",
        onBack = onBack,
        actions = {
            if (canEdit) {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Rounded.Add, "ثبت رکورد زیست‌محیطی")
                }
            }
        }
    ) {
        // خلاصه شاخص‌های زیست‌محیطی
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EnvKpi("کل رکوردها", records.size, Icons.Rounded.Eco, HseColors.SafetyGreen, Modifier.weight(1f))
            EnvKpi("در حال پیگیری", openCount, Icons.Rounded.PendingActions, HseColors.WarningOrange, Modifier.weight(1f))
            EnvKpi("بسته‌شده", records.size - openCount, Icons.Rounded.TaskAlt, HseColors.SkyBlue, Modifier.weight(1f))
        }

        // فیلتر نوع رکورد
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterType == null, onClick = { filterType = null },
                label = { Text("همه") }
            )
            EnvironmentalType.entries.forEach { type ->
                FilterChip(
                    selected = filterType == type,
                    onClick = { filterType = if (filterType == type) null else type },
                    label = { Text(type.fa) }
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyState(
                "هنوز رکورد زیست‌محیطی ثبت نشده است.\nپسماند، پساب، آلودگی هوا، مواد خطرناک و پایش‌ها را اینجا ثبت و پیگیری کنید.",
                icon = Icons.Rounded.Eco
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { rec ->
                    val type = EnvironmentalType.from(rec.type)
                    ListItemCard(
                        title = rec.title,
                        subtitle = buildString {
                            append(type.fa)
                            if (rec.location.isNotBlank()) append(" • ${rec.location}")
                            if (rec.parameter.isNotBlank()) append(" • ${rec.parameter}: ${rec.measuredValue.ifBlank { "—" }}")
                            append(" • ${JalaliDate.relative(rec.createdAt)}")
                        },
                        icon = envTypeIcon(type),
                        iconColor = envTypeColor(type),
                        trailing = { StatusChip(HseStatus.from(rec.status).fa, statusColor(rec.status)) },
                        onClick = { detailTarget = rec }
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddEnvironmentDialog(
            onDismiss = { showAdd = false },
            onSubmit = { type, title, desc, location, parameter, measured, limit, severity, status, due ->
                vm.add(type, title, desc, location, parameter, measured, limit, severity, status, due)
                showAdd = false
            }
        )
    }

    detailTarget?.let { rec ->
        EnvironmentDetailDialog(
            record = rec,
            canEdit = canEdit,
            onDismiss = { detailTarget = null },
            onUpdate = { status, action ->
                vm.updateStatus(rec, status, action)
                detailTarget = null
            },
            onDelete = {
                vm.delete(rec)
                detailTarget = null
            }
        )
    }
}

@Composable
private fun EnvKpi(label: String, value: Int, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = color, modifier = Modifier.size(19.dp)) }
            Spacer(Modifier.height(5.dp))
            Text(
                JalaliDate.toFa(value), color = HseColors.DarkBlue, fontSize = 17.sp,
                fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
            )
            Text(
                label, color = HseColors.TextSecondary, fontSize = 10.sp,
                fontFamily = Vazirmatn, maxLines = 1, softWrap = false
            )
        }
    }
}

private fun envTypeIcon(type: EnvironmentalType): ImageVector = when (type) {
    EnvironmentalType.WASTE -> Icons.Rounded.DeleteSweep
    EnvironmentalType.WASTEWATER -> Icons.Rounded.WaterDrop
    EnvironmentalType.AIR_EMISSION -> Icons.Rounded.Air
    EnvironmentalType.HAZARDOUS_MATERIAL -> Icons.Rounded.Science
    EnvironmentalType.WATER_ENERGY -> Icons.Rounded.Bolt
    EnvironmentalType.ENV_MONITORING -> Icons.Rounded.Biotech
    EnvironmentalType.ENV_INSPECTION -> Icons.Rounded.FactCheck
    EnvironmentalType.ENV_INCIDENT -> Icons.Rounded.ReportProblem
}

private fun envTypeColor(type: EnvironmentalType): Color = when (type) {
    EnvironmentalType.WASTE -> HseColors.Amber
    EnvironmentalType.WASTEWATER -> HseColors.SkyBlue
    EnvironmentalType.AIR_EMISSION -> HseColors.TextSecondary
    EnvironmentalType.HAZARDOUS_MATERIAL -> HseColors.Violet
    EnvironmentalType.WATER_ENERGY -> HseColors.TealBright
    EnvironmentalType.ENV_MONITORING -> HseColors.SafetyGreen
    EnvironmentalType.ENV_INSPECTION -> HseColors.WarningOrange
    EnvironmentalType.ENV_INCIDENT -> HseColors.DangerRed
}

@Composable
private fun AddEnvironmentDialog(
    onDismiss: () -> Unit,
    onSubmit: (EnvironmentalType, String, String, String, String, String, String, Severity, HseStatus, Long) -> Unit
) {
    var type by remember { mutableStateOf(EnvironmentalType.ENV_MONITORING) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var parameter by remember { mutableStateOf("") }
    var measured by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(Severity.MEDIUM) }
    var status by remember { mutableStateOf(HseStatus.OPEN) }
    var due by remember { mutableStateOf(0L) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت رکورد زیست‌محیطی") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DropdownField(
                    label = "نوع جنبه زیست‌محیطی", options = EnvironmentalType.entries.toList(),
                    selected = type, display = { it.fa }, onSelect = { type = it },
                    leading = Icons.Rounded.Eco
                )
                HseTextField(value = title, onValueChange = { title = it }, label = "عنوان")
                HseTextField(
                    value = description, onValueChange = { description = it },
                    label = "شرح", minLines = 3, singleLine = false
                )
                HseTextField(value = location, onValueChange = { location = it }, label = "محل / واحد (اختیاری)")
                HseTextField(
                    value = parameter, onValueChange = { parameter = it },
                    label = "پارامتر پایش (مثلاً COD، PM، NOx، صدا)", leading = Icons.Rounded.Science
                )
                HseTextField(
                    value = measured, onValueChange = { measured = it },
                    label = "مقدار اندازه‌گیری‌شده"
                )
                HseTextField(
                    value = limit, onValueChange = { limit = it },
                    label = "حد مجاز قانونی / استاندارد"
                )
                DropdownField(
                    label = "شدت", options = Severity.entries.toList(),
                    selected = severity, display = { it.fa }, onSelect = { severity = it },
                    leading = Icons.Rounded.Warning
                )
                DropdownField(
                    label = "وضعیت", options = HseStatus.entries.toList(),
                    selected = status, display = { it.fa }, onSelect = { status = it }
                )
                JalaliDateField(value = due, onChange = { due = it }, label = "مهلت اقدام (اختیاری)")
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) { error = "عنوان الزامی است"; return@Button }
                onSubmit(
                    type, title.trim(), description.trim(), location.trim(),
                    parameter.trim(), measured.trim(), limit.trim(), severity, status, due
                )
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun EnvironmentDetailDialog(
    record: EnvironmentalRecordEntity,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onUpdate: (HseStatus, String) -> Unit,
    onDelete: () -> Unit
) {
    var actionTaken by remember(record.id) { mutableStateOf(record.actionTaken) }
    var newStatus by remember(record.id) { mutableStateOf(HseStatus.from(record.status)) }
    val type = EnvironmentalType.from(record.type)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(record.title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(type.fa, envTypeColor(type))
                    StatusChip(Severity.from(record.severity).fa, severityColor(record.severity))
                    StatusChip(HseStatus.from(record.status).fa, statusColor(record.status))
                }
                if (record.description.isNotBlank()) {
                    Text(record.description, style = MaterialTheme.typography.bodyMedium)
                }
                InfoRow("محل / واحد", record.location)
                InfoRow("پارامتر پایش", record.parameter)
                InfoRow("مقدار اندازه‌گیری‌شده", record.measuredValue)
                InfoRow("حد مجاز", record.standardLimit)
                InfoRow("ثبت‌کننده", record.createdBy)
                InfoRow("تاریخ ثبت", JalaliDate.dateTime(record.createdAt))
                if (record.dueDate > 0) InfoRow("مهلت اقدام", JalaliDate.short(record.dueDate))
                if (record.actionTaken.isNotBlank()) InfoRow("اقدام انجام‌شده", record.actionTaken)

                if (canEdit) {
                    DropdownField(
                        label = "وضعیت", options = HseStatus.entries.toList(),
                        selected = newStatus, display = { it.fa }, onSelect = { newStatus = it }
                    )
                    HseTextField(
                        value = actionTaken, onValueChange = { actionTaken = it },
                        label = "اقدام اصلاحی زیست‌محیطی", minLines = 2, singleLine = false
                    )
                }
            }
        },
        confirmButton = {
            Row {
                if (canEdit) {
                    TextButton(
                        onClick = { onDelete() },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("حذف") }
                    Button(onClick = { onUpdate(newStatus, actionTaken.trim()) }) { Text("ذخیره") }
                } else {
                    Button(onClick = onDismiss) { Text("بستن") }
                }
            }
        },
        dismissButton = {}
    )
}
