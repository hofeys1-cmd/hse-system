package ir.hse.system.ui.instructions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.InstructionEntity
import ir.hse.system.core.data.model.Categories
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.InstructionsViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow

/** دستورالعمل‌های کاری: انتشار، نسخه، اعتبار و ثبت مطالعه کاربران */
@Composable
fun InstructionsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: InstructionsViewModel = viewModel(initializer = { InstructionsViewModel(container) })
    val instructions by vm.instructions.collectAsState()
    val canEdit = vm.canEdit

    var showAdd by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<InstructionEntity?>(null) }

    val published = instructions.filter { it.published }
    val drafts = instructions.filterNot { it.published }

    SectionScaffold(
        title = "دستورالعمل‌ها",
        onBack = onBack,
        actions = {
            if (canEdit) {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Rounded.Add, "دستورالعمل جدید")
                }
            }
        }
    ) {
        if (instructions.isEmpty()) {
            EmptyState("دستورالعملی ثبت نشده است", icon = Icons.Rounded.Description)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { SectionTitle("منتشر شده") }
                items(published, key = { it.id }) { ins ->
                    ListItemCard(
                        title = "${ins.code} — ${ins.title}",
                        subtitle = "${ins.category} • نسخه ${ins.docVersion}" + if (ins.validUntil > 0) " • اعتبار تا ${JalaliDate.short(ins.validUntil)}" else "",
                        icon = Icons.Rounded.Description,
                        iconColor = HseColors.SafetyGreen,
                        trailing = { StatusChip("منتشر شده", HseColors.SafetyGreen) },
                        onClick = { detail = ins }
                    )
                }
                if (canEdit && drafts.isNotEmpty()) {
                    item { SectionTitle("پیش‌نویس", modifier = Modifier.padding(top = 8.dp)) }
                    items(drafts, key = { "d-" + it.id }) { ins ->
                        ListItemCard(
                            title = "${ins.code} — ${ins.title}",
                            subtitle = "${ins.category} • نسخه ${ins.docVersion}",
                            icon = Icons.Rounded.EditNote,
                            iconColor = HseColors.WarningOrange,
                            trailing = { StatusChip("پیش‌نویس", HseColors.WarningOrange) },
                            onClick = { detail = ins }
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddInstructionDialog(
            onDismiss = { showAdd = false },
            onSubmit = { code, title, category, version, validUntil, summary, body, publish ->
                vm.add(code, title, category, version, validUntil, summary, body, publish)
                showAdd = false
            }
        )
    }

    detail?.let { ins ->
        InstructionDetailDialog(
            instruction = ins,
            canEdit = canEdit,
            onDismiss = { detail = null },
            onMarkRead = { vm.markRead(ins); detail = null },
            onDelete = { vm.delete(ins); detail = null }
        )
    }
}

@Composable
private fun AddInstructionDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, Long, String, String, Boolean) -> Unit
) {
    var code by remember { mutableStateOf("INS-") }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Categories.instruction.first()) }
    var version by remember { mutableStateOf("1.0") }
    var validUntil by remember { mutableStateOf(0L) }
    var summary by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var publish by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("دستورالعمل جدید") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HseTextField(value = code, onValueChange = { code = it }, label = "کد دستورالعمل")
                HseTextField(value = title, onValueChange = { title = it }, label = "عنوان")
                DropdownField(
                    label = "دسته‌بندی", options = Categories.instruction,
                    selected = category, display = { it }, onSelect = { category = it },
                    leading = Icons.Rounded.Category
                )
                HseTextField(value = version, onValueChange = { version = it }, label = "نسخه")
                JalaliDateField(value = validUntil, onChange = { validUntil = it }, label = "تاریخ اعتبار تا (اختیاری)")
                HseTextField(value = summary, onValueChange = { summary = it }, label = "خلاصه", minLines = 2, singleLine = false)
                HseTextField(value = body, onValueChange = { body = it }, label = "متن کامل دستورالعمل", minLines = 4, singleLine = false)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Switch(checked = publish, onCheckedChange = { publish = it })
                    Spacer(Modifier.width(10.dp))
                    Text("انتشار برای کاربران (با اعلان)")
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank() || code.isBlank()) { error = "کد و عنوان الزامی است"; return@Button }
                onSubmit(code.trim(), title.trim(), category, version.trim(), validUntil, summary.trim(), body.trim(), publish)
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** جزئیات دستورالعمل + دکمه ثبت مطالعه */
@Composable
private fun InstructionDetailDialog(
    instruction: InstructionEntity,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${instruction.code} — ${instruction.title}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (instruction.published) {
                    StatusChip("منتشر شده", HseColors.SafetyGreen)
                } else {
                    StatusChip("پیش‌نویس", HseColors.WarningOrange)
                }
                InfoRow("دسته‌بندی", instruction.category)
                InfoRow("نسخه", instruction.docVersion)
                if (instruction.validUntil > 0) InfoRow("اعتبار تا", JalaliDate.short(instruction.validUntil))
                if (instruction.summary.isNotBlank()) InfoRow("خلاصه", instruction.summary)
                if (instruction.body.isNotBlank()) {
                    Text(instruction.body, style = MaterialTheme.typography.bodyMedium)
                }
                InfoRow("آخرین تغییر", JalaliDate.dateTime(instruction.updatedAt))
            }
        },
        confirmButton = {
            Row {
                if (canEdit) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("حذف") }
                }
                Button(onClick = onMarkRead) { Text("مطالعه کردم") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
