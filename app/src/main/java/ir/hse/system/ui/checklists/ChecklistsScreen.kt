package ir.hse.system.ui.checklists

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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.checklists.ChecklistLibrary
import ir.hse.system.core.checklists.StandardChecklist
import ir.hse.system.core.data.db.ChecklistAnswer
import ir.hse.system.core.data.db.ChecklistEntryEntity
import ir.hse.system.core.data.db.ChecklistTemplateEntity
import ir.hse.system.core.data.model.ApprovalStatus
import ir.hse.system.core.data.model.Categories
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.ChecklistViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** صفحه چک‌لیست‌ها: قالب‌ها (برای مدیران) و تکمیل/بررسی برای کاربران */
@Composable
fun ChecklistsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: ChecklistViewModel = viewModel(initializer = { ChecklistViewModel(container) })
    val templates by vm.templates.collectAsState()
    val entries by vm.entries.collectAsState()
    val canManage by vm.canEditFlow.collectAsState()
    val canFill by vm.canFillFlow.collectAsState()

    var tab by remember { mutableIntStateOf(0) }
    var showAddTemplate by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    var fillTarget by remember { mutableStateOf<ChecklistTemplateEntity?>(null) }
    var entryDetail by remember { mutableStateOf<ChecklistEntryEntity?>(null) }

    SectionScaffold(
        title = "چک‌لیست‌ها",
        onBack = onBack,
        actions = {
            if (canManage) {
                IconButton(onClick = { showAddTemplate = true }) {
                    Icon(Icons.Rounded.Add, "تعریف چک‌لیست")
                }
            }
        }
    ) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("تکمیل چک‌لیست") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("نتایج ثبت‌شده") })
            if (canManage) Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("قالب‌ها") })
        }

        when (tab) {
            0 -> {
                if (!canFill) {
                    EmptyState("مجوز تکمیل چک‌لیست را ندارید", icon = Icons.Rounded.Lock)
                } else if (templates.isEmpty()) {
                    EmptyState("چک‌لیستی تعریف نشده است", icon = Icons.Rounded.FactCheck)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(templates, key = { it.id }) { tpl ->
                            val itemCount = Json.decodeFromString(ListSerializer(String.serializer()), tpl.itemsJson).size
                            ListItemCard(
                                title = tpl.title,
                                subtitle = "${tpl.category} • $itemCount مورد",
                                icon = Icons.Rounded.FactCheck,
                                iconColor = HseColors.Purple,
                                trailing = {
                                    Button(onClick = { fillTarget = tpl }) { Text("تکمیل") }
                                }
                            )
                        }
                    }
                }
            }
            1 -> {
                if (entries.isEmpty()) {
                    EmptyState("چک‌لیستی تکمیل نشده است")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(entries, key = { it.id }) { entry ->
                            ListItemCard(
                                title = entry.templateTitle,
                                subtitle = "${entry.completedByName} • ${JalaliDate.dateTime(entry.submittedAt)}",
                                icon = Icons.Rounded.FactCheck,
                                iconColor = approvalColor(entry.approvalStatus),
                                trailing = { StatusChip(ApprovalStatus.from(entry.approvalStatus).fa, approvalColor(entry.approvalStatus)) },
                                onClick = { entryDetail = entry }
                            )
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(onClick = { showLibrary = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.ListAlt, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("افزودن از کتابخانه چک‌لیست‌های استاندارد")
                        }
                    }
                    if (templates.isEmpty()) {
                        item { EmptyState("قالبی تعریف نشده است", icon = Icons.Rounded.ListAlt) }
                    } else {
                        items(templates, key = { "tpl-" + it.id }) { tpl ->
                            val itemCount = Json.decodeFromString(ListSerializer(String.serializer()), tpl.itemsJson).size
                            ListItemCard(
                                title = tpl.title,
                                subtitle = "${tpl.category} • $itemCount مورد",
                                icon = Icons.Rounded.ListAlt,
                                iconColor = HseColors.OrgBlue,
                                trailing = {
                                    TextButton(
                                        onClick = { vm.deleteTemplate(tpl) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) { Text("حذف") }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddTemplate) {
        AddTemplateDialog(
            onDismiss = { showAddTemplate = false },
            onSubmit = { title, category, items ->
                vm.addTemplate(title, category, items)
                showAddTemplate = false
            }
        )
    }

    if (showLibrary) {
        ChecklistLibraryDialog(
            existingTitles = templates.map { it.title }.toSet(),
            onDismiss = { showLibrary = false },
            onAdd = { tpl -> vm.addStandardTemplates(listOf(tpl)) },
            onAddAll = { list -> vm.addStandardTemplates(list) }
        )
    }

    fillTarget?.let { tpl ->
        FillChecklistDialog(
            template = tpl,
            onDismiss = { fillTarget = null },
            onSubmit = { answers, note ->
                vm.submit(tpl, answers, note, emptyList())
                fillTarget = null
            }
        )
    }

    entryDetail?.let { entry ->
        EntryDetailDialog(
            entry = entry,
            canManage = canManage,
            onDismiss = { entryDetail = null },
            onApproval = { st ->
                vm.setApproval(entry, st)
                entryDetail = null
            }
        )
    }
}

/** دیالوگ کتابخانه چک‌لیست‌های استاندارد: افزودن تک‌تک یا همه قالب‌های آماده */
@Composable
private fun ChecklistLibraryDialog(
    existingTitles: Set<String>,
    onDismiss: () -> Unit,
    onAdd: (StandardChecklist) -> Unit,
    onAddAll: (List<StandardChecklist>) -> Unit
) {
    val remaining = ChecklistLibrary.templates.filter { it.title !in existingTitles }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("کتابخانه چک‌لیست‌های استاندارد") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (remaining.isEmpty()) {
                    Text(
                        "همه قالب‌های کتابخانه قبلاً به فهرست قالب‌ها اضافه شده‌اند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "${JalaliDate.toFa(remaining.size)} قالب آماده وجود دارد؛ با افزودن، قالب با همان موارد در بخش قالب‌ها ایجاد می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    remaining.forEach { tpl ->
                        Card(shape = RoundedCornerShape(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(tpl.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${tpl.category} • ${JalaliDate.toFa(tpl.items.size)} مورد",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onAdd(tpl) }) { Text("افزودن") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (remaining.isNotEmpty()) {
                Button(onClick = { onAddAll(remaining) }) { Text("افزودن همه") }
            } else {
                Button(onClick = onDismiss) { Text("بستن") }
            }
        },
        dismissButton = {
            if (remaining.isNotEmpty()) {
                TextButton(onClick = onDismiss) { Text("بستن") }
            }
        }
    )
}

/** دیالوگ تعریف قالب چک‌لیست با افزودن پویای آیتم‌ها */
@Composable
private fun AddTemplateDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Categories.checklist.first()) }
    var items by remember { mutableStateOf(listOf("")) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعریف چک‌لیست") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HseTextField(value = title, onValueChange = { title = it }, label = "عنوان چک‌لیست")
                DropdownField(
                    label = "دسته‌بندی", options = Categories.checklist,
                    selected = category, display = { it }, onSelect = { category = it },
                    leading = Icons.Rounded.Category
                )
                SectionTitle("مورد بررسی")
                items.forEachIndexed { index, value ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HseTextField(
                            value = value,
                            onValueChange = { newValue ->
                                items = items.mapIndexed { i, old -> if (i == index) newValue else old }
                            },
                            label = "مورد ${index + 1}",
                            modifier = Modifier.weight(1f)
                        )
                        if (items.size > 1) {
                            IconButton(onClick = { items = items.filterIndexed { i, _ -> i != index } }) {
                                Icon(Icons.Rounded.RemoveCircleOutline, null, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                TextButton(onClick = { items = items + "" }) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("افزودن مورد")
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val clean = items.map { it.trim() }.filter { it.isNotBlank() }
                if (title.isBlank()) { error = "عنوان الزامی است"; return@Button }
                if (clean.isEmpty()) { error = "حداقل یک مورد بررسی الزامی است"; return@Button }
                onSubmit(title.trim(), category, clean)
            }) { Text("ثبت قالب") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** دیالوگ تکمیل چک‌لیست: بله/خیر/موردتوجه برای هر مورد + توضیحات */
@Composable
private fun FillChecklistDialog(
    template: ChecklistTemplateEntity,
    onDismiss: () -> Unit,
    onSubmit: (List<ChecklistAnswer>, String) -> Unit
) {
    val items = remember(template.id) {
        Json.decodeFromString(ListSerializer(String.serializer()), template.itemsJson)
    }
    var answers by remember(template.id) { mutableStateOf(items.map { ChecklistAnswer(it, null) }) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تکمیل: ${template.title}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEachIndexed { index, item ->
                    Column {
                        Text(item, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = answers[index].ok == true,
                                onClick = {
                                    answers = answers.mapIndexed { i, a -> if (i == index) a.copy(ok = true) else a }
                                },
                                label = { Text("بله") },
                                leadingIcon = { Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp)) }
                            )
                            FilterChip(
                                selected = answers[index].ok == false,
                                onClick = {
                                    answers = answers.mapIndexed { i, a -> if (i == index) a.copy(ok = false) else a }
                                },
                                label = { Text("خیر") },
                                leadingIcon = { Icon(Icons.Rounded.Cancel, null, modifier = Modifier.size(16.dp)) }
                            )
                            FilterChip(
                                selected = answers[index].ok == null,
                                onClick = {
                                    answers = answers.mapIndexed { i, a -> if (i == index) a.copy(ok = null) else a }
                                },
                                label = { Text("نامشخص") }
                            )
                        }
                    }
                }
                HseTextField(value = note, onValueChange = { note = it }, label = "توضیحات", minLines = 2, singleLine = false)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (answers.all { it.ok == null }) {
                    error = "وضعیت حداقل یک مورد را مشخص کنید"
                    return@Button
                }
                onSubmit(answers, note.trim())
            }) { Text("ثبت نتایج") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** دیالوگ جزئیات نتایج چک‌لیست + تأیید/رد برای مدیران */
@Composable
private fun EntryDetailDialog(
    entry: ChecklistEntryEntity,
    canManage: Boolean,
    onDismiss: () -> Unit,
    onApproval: (ApprovalStatus) -> Unit
) {
    val answers = remember(entry.id) {
        Json.decodeFromString(ListSerializer(ChecklistAnswer.serializer()), entry.answersJson)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.templateTitle) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("تکمیل‌کننده", entry.completedByName)
                InfoRow("تاریخ", JalaliDate.dateTime(entry.submittedAt))
                StatusChip(ApprovalStatus.from(entry.approvalStatus).fa, approvalColor(entry.approvalStatus))

                answers.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            when (a.ok) {
                                true -> Icons.Rounded.CheckCircle
                                false -> Icons.Rounded.Cancel
                                null -> Icons.Rounded.RemoveCircleOutline
                            }, null,
                            tint = when (a.ok) {
                                true -> HseColors.SafetyGreen
                                false -> HseColors.DangerRed
                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(a.item, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                if (entry.note.isNotBlank()) InfoRow("توضیحات", entry.note)
                if (entry.approvedByName.isNotBlank()) InfoRow("بررسی‌کننده", entry.approvedByName)
            }
        },
        confirmButton = {
            Row {
                if (canManage) {
                    TextButton(
                        onClick = { onApproval(ApprovalStatus.REJECTED) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("رد") }
                    Button(onClick = { onApproval(ApprovalStatus.APPROVED) }) { Text("تأیید") }
                } else {
                    Button(onClick = onDismiss) { Text("بستن") }
                }
            }
        },
        dismissButton = {}
    )
}
