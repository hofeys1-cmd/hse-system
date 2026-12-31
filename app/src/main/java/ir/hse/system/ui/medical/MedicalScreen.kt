package ir.hse.system.ui.medical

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
import ir.hse.system.core.data.db.MedicalRecordEntity
import ir.hse.system.core.data.model.MedicalType
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.MedicalViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow

/**
 * بخش بهداری — اطلاعات پزشکی محرمانه:
 * دسترسی فقط برای مدیر بهداری و مدیر کل سیستم (در سمت کلاینت و طبق قوانین Firestore در سرور)
 */
@Composable
fun MedicalScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: MedicalViewModel = viewModel(initializer = { MedicalViewModel(container) })
    val records by vm.records.collectAsState()
    val canEdit by vm.canEditFlow.collectAsState()

    var showAdd by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<MedicalRecordEntity?>(null) }

    SectionScaffold(
        title = "بهداری",
        onBack = onBack,
        actions = {
            StatusChip("محرمانه", HseColors.DangerRed)
            Spacer(Modifier.width(4.dp))
            if (canEdit) {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Rounded.Add, "ثبت رکورد")
                }
            }
        }
    ) {
        if (!canEdit) {
            // دروازه محرمانگی: کاربران بدون مجوز فقط پیام دسترسی می‌بینند
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Rounded.Lock, null,
                    tint = HseColors.DangerRed, modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "اطلاعات پزشکی محرمانه است",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "دسترسی به این بخش فقط برای مدیر بهداری و مدیر کل سیستم مجاز است. دسترسی شما در سرور نیز کنترل می‌شود.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@SectionScaffold
        }

        if (records.isEmpty()) {
            EmptyState("رکوردی ثبت نشده است", icon = Icons.Rounded.MedicalServices)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(records, key = { it.id }) { rec ->
                    ListItemCard(
                        title = rec.personName,
                        subtitle = "${MedicalType.from(rec.type).fa} • ${JalaliDate.dateTime(rec.createdAt)}",
                        icon = if (rec.type == "MEDICAL_INCIDENT") Icons.Rounded.Emergency else Icons.Rounded.MedicalServices,
                        iconColor = if (rec.type == "MEDICAL_INCIDENT") HseColors.DangerRed else HseColors.SafetyGreen,
                        onClick = { detail = rec }
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddMedicalDialog(
            onDismiss = { showAdd = false },
            onSubmit = { type, person, desc, treatment, items, followUp ->
                vm.add(type, person, desc, treatment, items, followUp)
                showAdd = false
            }
        )
    }

    detail?.let { rec ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(rec.personName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(MedicalType.from(rec.type).fa, MaterialTheme.colorScheme.primary)
                    InfoRow("شرح", rec.description)
                    InfoRow("اقدام درمانی", rec.treatment)
                    InfoRow("اقلام مصرفی", rec.itemsUsed)
                    if (rec.followUpDate > 0) InfoRow("مراجعه بعدی", JalaliDate.short(rec.followUpDate))
                    InfoRow("ثبت", JalaliDate.dateTime(rec.createdAt))
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = { vm.delete(rec); detail = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("حذف") }
                    Button(onClick = { detail = null }) { Text("بستن") }
                }
            },
            dismissButton = {}
        )
    }
}

@Composable
private fun AddMedicalDialog(
    onDismiss: () -> Unit,
    onSubmit: (MedicalType, String, String, String, String, Long) -> Unit
) {
    var type by remember { mutableStateOf(MedicalType.VISIT) }
    var person by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var treatment by remember { mutableStateOf("") }
    var items by remember { mutableStateOf("") }
    var followUp by remember { mutableStateOf(0L) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت رکورد بهداری") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DropdownField(
                    label = "نوع", options = MedicalType.entries.toList(),
                    selected = type, display = { it.fa }, onSelect = { type = it },
                    leading = Icons.Rounded.MedicalServices
                )
                HseTextField(value = person, onValueChange = { person = it }, label = "نام مراجع/مصدوم")
                HseTextField(value = description, onValueChange = { description = it }, label = "شرح", minLines = 2, singleLine = false)
                HseTextField(value = treatment, onValueChange = { treatment = it }, label = "اقدام درمانی", minLines = 2, singleLine = false)
                HseTextField(value = items, onValueChange = { items = it }, label = "اقلام مصرفی")
                JalaliDateField(value = followUp, onChange = { followUp = it }, label = "مراجعه بعدی (اختیاری)")
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (person.isBlank()) { error = "نام مراجع الزامی است"; return@Button }
                onSubmit(type, person.trim(), description.trim(), treatment.trim(), items.trim(), followUp)
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
