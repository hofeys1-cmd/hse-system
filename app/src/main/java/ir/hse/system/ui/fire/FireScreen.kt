package ir.hse.system.ui.fire

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.FireEquipmentEntity
import ir.hse.system.core.data.db.FireInspectionEntity
import ir.hse.system.core.data.model.FireEquipmentType
import ir.hse.system.core.data.model.FireStatus
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.FireViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow
import kotlinx.coroutines.launch

/** صفحه مدیریت تجهیزات آتش‌نشانی و بازدیدهای دوره‌ای */
@Composable
fun FireScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: FireViewModel = viewModel(initializer = { FireViewModel(container) })
    val equipment by vm.equipment.collectAsState()
    val inspections by vm.inspections.collectAsState()
    val canEdit by vm.canEditFlow.collectAsState()

    var showAdd by remember { mutableStateOf(false) }
    var inspectTarget by remember { mutableStateOf<FireEquipmentEntity?>(null) }
    var detail by remember { mutableStateOf<FireEquipmentEntity?>(null) }
    var dueList by remember { mutableStateOf<List<FireEquipmentEntity>>(emptyList()) }

    LaunchedEffect(Unit) { dueList = vm.dueForService() }

    SectionScaffold(
        title = "آتش‌نشانی",
        onBack = onBack,
        actions = {
            if (canEdit) {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Rounded.Add, "افزودن تجهیز")
                }
            }
        }
    ) {
        if (dueList.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = HseColors.WarningOrange.copy(alpha = 0.14f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AlarmOn, null, tint = HseColors.WarningOrange)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "${JalaliDate.toFa(dueList.size)} تجهیز تا ۳۰ روز آینده نیاز به سرویس دارد",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HseColors.WarningOrange
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (equipment.isEmpty()) {
            EmptyState("تجهیزی ثبت نشده است")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(equipment, key = { it.id }) { eq ->
                    ListItemCard(
                        title = "${FireEquipmentType.from(eq.type).fa}: ${eq.name}",
                        subtitle = "${eq.location} • سرویس بعدی: ${JalaliDate.short(eq.nextServiceDate)}",
                        icon = Icons.Rounded.LocalFireDepartment,
                        iconColor = fireStatusColor(eq.status),
                        trailing = { StatusChip(FireStatus.from(eq.status).fa, fireStatusColor(eq.status)) },
                        onClick = { detail = eq }
                    )
                }
                if (inspections.isNotEmpty()) {
                    item {
                        SectionTitle("آخرین بازدیدها", modifier = Modifier.padding(top = 8.dp))
                    }
                    items(inspections.take(10), key = { "ins-" + it.id }) { ins ->
                        ListItemCard(
                            title = ins.equipmentName,
                            subtitle = "${JalaliDate.short(ins.date)} • بازرس: ${ins.inspectorName}",
                            icon = if (ins.result == "PASS") Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                            iconColor = if (ins.result == "PASS") HseColors.SafetyGreen else HseColors.DangerRed,
                            trailing = {
                                StatusChip(
                                    if (ins.result == "PASS") "سالم" else "نقص",
                                    if (ins.result == "PASS") HseColors.SafetyGreen else HseColors.DangerRed
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddEquipmentDialog(
            onDismiss = { showAdd = false },
            onSubmit = { name, type, location, status, last, next, notes ->
                vm.add(name, type, location, status, last, next, notes)
                showAdd = false
            }
        )
    }

    inspectTarget?.let { eq ->
        InspectionDialog(
            equipment = eq,
            onDismiss = { inspectTarget = null },
            onSubmit = { ok, def, status, next ->
                vm.addInspection(eq, ok, def, status, next)
                inspectTarget = null
            }
        )
    }

    detail?.let { eq ->
        EquipmentDetailDialog(
            equipment = eq,
            inspections = vm.inspectionsOf(eq.id).collectAsState(emptyList()).value,
            canEdit = canEdit,
            onDismiss = { detail = null },
            onInspect = { inspectTarget = eq },
            onDelete = {
                vm.delete(eq)
                detail = null
            }
        )
    }
}

private fun fireStatusColor(status: String): Color = when (FireStatus.from(status)) {
    FireStatus.OK -> HseColors.SafetyGreen
    FireStatus.NEEDS_SERVICE -> HseColors.WarningOrange
    FireStatus.FAULTY -> HseColors.DangerRed
}

/** دیالوگ افزودن تجهیز */
@Composable
private fun AddEquipmentDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, FireEquipmentType, String, FireStatus, Long, Long, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(FireEquipmentType.EXTINGUISHER) }
    var location by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(FireStatus.OK) }
    var lastService by remember { mutableStateOf(0L) }
    var nextService by remember { mutableStateOf(0L) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افزودن تجهیز آتش‌نشانی") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DropdownField(
                    label = "نوع تجهیز", options = FireEquipmentType.entries.toList(),
                    selected = type, display = { it.fa }, onSelect = { type = it },
                    leading = Icons.Rounded.LocalFireDepartment
                )
                HseTextField(value = name, onValueChange = { name = it }, label = "نام/شناسه تجهیز")
                HseTextField(value = location, onValueChange = { location = it }, label = "محل استقرار")
                DropdownField(
                    label = "وضعیت", options = FireStatus.entries.toList(),
                    selected = status, display = { it.fa }, onSelect = { status = it },
                    leading = Icons.Rounded.HealthAndSafety
                )
                JalaliDateField(value = lastService, onChange = { lastService = it }, label = "آخرین سرویس")
                JalaliDateField(value = nextService, onChange = { nextService = it }, label = "سرویس بعدی")
                HseTextField(value = notes, onValueChange = { notes = it }, label = "توضیحات", minLines = 2, singleLine = false)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) { error = "نام تجهیز الزامی است"; return@Button }
                onSubmit(name.trim(), type, location.trim(), status, lastService, nextService, notes.trim())
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** دیالوگ ثبت بازدید تجهیز */
@Composable
private fun InspectionDialog(
    equipment: FireEquipmentEntity,
    onDismiss: () -> Unit,
    onSubmit: (Boolean, String, FireStatus, Long) -> Unit
) {
    var result by remember { mutableStateOf(true) }
    var deficiencies by remember { mutableStateOf("") }
    var newStatus by remember { mutableStateOf(FireStatus.OK) }
    var nextService by remember { mutableStateOf(0L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("بازدید ${equipment.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = result, onClick = { result = true; newStatus = FireStatus.OK },
                        label = { Text("سالم") }
                    )
                    FilterChip(
                        selected = !result, onClick = { result = false; newStatus = FireStatus.FAULTY },
                        label = { Text("دارای نقص") }
                    )
                }
                DropdownField(
                    label = "وضعیت پس از بازدید", options = FireStatus.entries.toList(),
                    selected = newStatus, display = { it.fa }, onSelect = { newStatus = it }
                )
                HseTextField(
                    value = deficiencies, onValueChange = { deficiencies = it },
                    label = "نقص‌های مشاهده‌شده", minLines = 2, singleLine = false
                )
                JalaliDateField(value = nextService, onChange = { nextService = it }, label = "تاریخ سرویس بعدی")
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(result, deficiencies.trim(), newStatus, nextService) }) { Text("ثبت بازدید") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** دیالوگ جزئیات تجهیز + تاریخچه بازدیدها */
@Composable
private fun EquipmentDetailDialog(
    equipment: FireEquipmentEntity,
    inspections: List<FireInspectionEntity>,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onInspect: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(equipment.name) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("نوع", FireEquipmentType.from(equipment.type).fa)
                InfoRow("محل", equipment.location)
                InfoRow("وضعیت", FireStatus.from(equipment.status).fa)
                InfoRow("آخرین سرویس", JalaliDate.short(equipment.lastServiceDate))
                InfoRow("سرویس بعدی", JalaliDate.short(equipment.nextServiceDate))
                if (equipment.notes.isNotBlank()) InfoRow("توضیحات", equipment.notes)

                SectionTitle("تاریخچه بازدیدها")
                if (inspections.isEmpty()) {
                    Text("بازدیدی ثبت نشده", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    inspections.take(5).forEach { ins ->
                        ListItemCard(
                            title = if (ins.result == "PASS") "سالم" else "دارای نقص",
                            subtitle = "${JalaliDate.short(ins.date)} • ${if (ins.deficiencies.isNotBlank()) ins.deficiencies else "بدون نقص"}",
                            icon = if (ins.result == "PASS") Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                            iconColor = if (ins.result == "PASS") HseColors.SafetyGreen else HseColors.DangerRed
                        )
                    }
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
                    Button(onClick = onInspect) { Text("ثبت بازدید") }
                } else {
                    Button(onClick = onDismiss) { Text("بستن") }
                }
            }
        },
        dismissButton = {}
    )

    if (confirmDelete) {
        ConfirmDialog(
            title = "حذف تجهیز",
            message = "تجهیز «${equipment.name}» به سطل بازیافت منتقل می‌شود.",
            danger = true, confirmText = "حذف",
            onConfirm = onDelete, onDismiss = { confirmDelete = false }
        )
    }
}
