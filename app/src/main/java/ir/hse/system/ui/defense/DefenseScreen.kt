package ir.hse.system.ui.defense

import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.DefenseRecordEntity
import ir.hse.system.core.data.model.DefenseType
import ir.hse.system.core.data.model.HseStatus
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.DefenseViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow

/** صفحه پدافند غیرعامل: بازدیدها، آسیب‌پذیری‌ها، اقدامات حفاظتی و آمادگی */
@Composable
fun DefenseScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: DefenseViewModel = viewModel(initializer = { DefenseViewModel(container) })
    val records by vm.records.collectAsState()
    val canEdit by vm.canEditFlow.collectAsState()

    var showAdd by remember { mutableStateOf(false) }
    var filterType by remember { mutableStateOf<DefenseType?>(null) }
    var detailTarget by remember { mutableStateOf<DefenseRecordEntity?>(null) }

    val filtered = records.filter { filterType == null || DefenseType.from(it.type) == filterType }

    SectionScaffold(
        title = "پدافند غیرعامل",
        onBack = onBack,
        actions = {
            if (canEdit) {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Rounded.Add, "ثبت رکورد")
                }
            }
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterType == null, onClick = { filterType = null },
                label = { Text("همه") }
            )
            FilterChip(
                selected = filterType == DefenseType.INSPECTION,
                onClick = { filterType = if (filterType == DefenseType.INSPECTION) null else DefenseType.INSPECTION },
                label = { Text("بازدید") }
            )
            FilterChip(
                selected = filterType == DefenseType.VULNERABILITY,
                onClick = { filterType = if (filterType == DefenseType.VULNERABILITY) null else DefenseType.VULNERABILITY },
                label = { Text("آسیب‌پذیری") }
            )
            FilterChip(
                selected = filterType == DefenseType.PROTECTION_ACTION,
                onClick = { filterType = if (filterType == DefenseType.PROTECTION_ACTION) null else DefenseType.PROTECTION_ACTION },
                label = { Text("اقدام حفاظتی") }
            )
        }

        if (filtered.isEmpty()) {
            EmptyState("رکوردی ثبت نشده است", icon = Icons.Rounded.GppGood)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { rec ->
                    ListItemCard(
                        title = rec.title,
                        subtitle = "${DefenseType.from(rec.type).fa} • ${JalaliDate.relative(rec.createdAt)}",
                        icon = Icons.Rounded.GppGood,
                        iconColor = statusColor(rec.status),
                        trailing = { StatusChip(HseStatus.from(rec.status).fa, statusColor(rec.status)) },
                        onClick = { detailTarget = rec }
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddDefenseDialog(
            onDismiss = { showAdd = false },
            onSubmit = { type, title, desc, status, due ->
                vm.add(type, title, desc, status, due)
                showAdd = false
            }
        )
    }

    detailTarget?.let { rec ->
        var newStatus by remember(rec.id) { mutableStateOf(HseStatus.from(rec.status)) }
        AlertDialog(
            onDismissRequest = { detailTarget = null },
            title = { Text(rec.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(DefenseType.from(rec.type).fa, MaterialTheme.colorScheme.primary)
                    InfoRow("شرح", rec.description.ifBlank { "—" })
                    InfoRow("ثبت", JalaliDate.dateTime(rec.createdAt))
                    if (rec.dueDate > 0) InfoRow("مهلت", JalaliDate.short(rec.dueDate))
                    if (canEdit) {
                        DropdownField(
                            label = "وضعیت", options = HseStatus.entries.toList(),
                            selected = newStatus, display = { it.fa }, onSelect = { newStatus = it }
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("وضعیت", style = MaterialTheme.typography.bodyMedium)
                            StatusChip(HseStatus.from(rec.status).fa, statusColor(rec.status))
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    if (canEdit) {
                        TextButton(
                            onClick = { vm.delete(rec); detailTarget = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) { Text("حذف") }
                        Button(onClick = {
                            vm.updateStatus(rec, newStatus)
                            detailTarget = null
                        }) { Text("ذخیره") }
                    } else {
                        Button(onClick = { detailTarget = null }) { Text("بستن") }
                    }
                }
            },
            dismissButton = {}
        )
    }
}

@Composable
private fun AddDefenseDialog(
    onDismiss: () -> Unit,
    onSubmit: (DefenseType, String, String, HseStatus, Long) -> Unit
) {
    var type by remember { mutableStateOf(DefenseType.INSPECTION) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(HseStatus.OPEN) }
    var due by remember { mutableStateOf(0L) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت رکورد پدافند غیرعامل") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DropdownField(
                    label = "نوع", options = DefenseType.entries.toList(),
                    selected = type, display = { it.fa }, onSelect = { type = it },
                    leading = Icons.Rounded.GppGood
                )
                HseTextField(value = title, onValueChange = { title = it }, label = "عنوان")
                HseTextField(value = description, onValueChange = { description = it }, label = "شرح", minLines = 3, singleLine = false)
                DropdownField(
                    label = "وضعیت", options = HseStatus.entries.toList(),
                    selected = status, display = { it.fa }, onSelect = { status = it }
                )
                JalaliDateField(value = due, onChange = { due = it }, label = "مهلت انجام (اختیاری)")
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) { error = "عنوان الزامی است"; return@Button }
                onSubmit(type, title.trim(), description.trim(), status, due)
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
