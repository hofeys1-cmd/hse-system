package ir.hse.system.ui.instructions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.InstructionEntity
import ir.hse.system.core.data.model.*
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.instructions.InstructionLibrary
import ir.hse.system.core.instructions.LibraryInstruction
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.core.util.PersianText
import ir.hse.system.ui.common.InstructionsViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer

/**
 * دستورالعمل‌ها: چرخه تدوین (پیش‌نویس) → ارسال برای تأیید → تأیید و انتشار مدیر
 * (درج مهر تأیید سبز روی صفحه اول PDF) و نمایش PDF بدون امکان دانلود.
 */
@Composable
fun InstructionsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: InstructionsViewModel = viewModel(initializer = { InstructionsViewModel(container) })
    val instructions by vm.instructions.collectAsState()
    val user by vm.user.collectAsState()

    val canEdit = remember(user) {
        user?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.MANAGE_INSTRUCTIONS) } == true
    }
    val canApprove = remember(user) {
        user?.let { Role.from(it.role) in InstructionsViewModel.APPROVER_ROLES } == true
    }

    var viewingId by remember { mutableStateOf<String?>(null) }
    var viewingRead by remember { mutableStateOf(false) }
    var showTemplate by remember { mutableStateOf(false) }
    var showChooser by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<InstructionEntity?>(null) }
    var confirmApprove by remember { mutableStateOf<InstructionEntity?>(null) }
    var confirmReturn by remember { mutableStateOf<InstructionEntity?>(null) }
    var confirmDelete by remember { mutableStateOf<InstructionEntity?>(null) }

    val viewing = viewingId?.let { id -> instructions.firstOrNull { it.id == id } }

    BackHandler(enabled = showTemplate || viewingId != null) {
        if (showTemplate) showTemplate = false else viewingId = null
    }

    LaunchedEffect(viewingId) {
        val ins = instructions.firstOrNull { it.id == viewingId }
        if (ins != null) vm.checkRead(ins) { viewingRead = it } else viewingRead = false
    }
    LaunchedEffect(instructions, viewingId) {
        if (viewingId != null && instructions.none { it.id == viewingId }) viewingId = null
    }

    if (showTemplate) {
        InstructionTemplateScreen(onBack = { showTemplate = false })
    } else if (viewing != null) {
        InstructionViewerScreen(
            instruction = viewing,
            canEdit = canEdit,
            canApprove = canApprove,
            read = viewingRead,
            onBack = { viewingId = null },
            onEdit = { editing = viewing; showForm = true },
            onDelete = { confirmDelete = viewing },
            onApprove = { confirmApprove = viewing },
            onSubmit = { vm.submitForApproval(viewing) },
            onReturnToDraft = { confirmReturn = viewing },
            onMarkRead = { vm.markRead(viewing); viewingRead = true }
        )
    } else {
        val approvedList = instructions.filter { it.isApproved || it.published }
        val pendingList = instructions.filter { !it.isApproved && !it.published && InstructionStatus.from(it.approvalStatus) == InstructionStatus.PENDING }
        val draftList = instructions.filter { !it.isApproved && !it.published && InstructionStatus.from(it.approvalStatus) == InstructionStatus.DRAFT }

        SectionScaffold(
            title = "دستورالعمل‌ها",
            onBack = onBack,
            actions = {
                if (canEdit) {
                    IconButton(onClick = { showChooser = true }) {
                        Icon(Icons.Rounded.Add, "دستورالعمل جدید")
                    }
                }
            }
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    ListItemCard(
                        title = "قالب رسمی دستورالعمل (PDF)",
                        subtitle = "مشاهده قالب مصوب سازمان با لوگوی MISCO • فقط مطالعه در برنامه",
                        icon = Icons.Rounded.PictureAsPdf,
                        iconColor = HseColors.OrgBlue,
                        trailing = { Icon(Icons.Rounded.ChevronLeft, null, tint = HseColors.TextSecondary, modifier = Modifier.size(20.dp)) },
                        onClick = { showTemplate = true }
                    )
                }
                if (instructions.isEmpty()) {
                    item {
                        EmptyState(
                            if (canEdit) "هنوز دستورالعمل‌ای ثبت نشده است.\nاز دکمه + برای ثبت دستورالعمل جدید یا افزودن از کتابخانه استاندارد استفاده کنید."
                            else "دستورالعملی منتشر نشده است.",
                            icon = Icons.Rounded.Description
                        )
                    }
                } else {
                    if (approvedList.isNotEmpty()) {
                        item {
                            SectionTitle(
                                "تأیید و منتشر شده", modifier = Modifier.padding(top = 4.dp),
                                trailing = { Icon(Icons.Rounded.Verified, null, tint = HseColors.SafetyGreen, modifier = Modifier.size(20.dp)) }
                            )
                        }
                        items(approvedList, key = { it.id }) { ins ->
                            InstructionCard(ins) { viewingId = ins.id; viewingRead = false }
                        }
                    }
                    if (canEdit && pendingList.isNotEmpty()) {
                        item {
                            SectionTitle(
                                "در انتظار تأیید مدیر", modifier = Modifier.padding(top = 8.dp),
                                trailing = { StatusChip(PersianText.fa(pendingList.size), HseColors.SkyBlue) }
                            )
                        }
                        items(pendingList, key = { it.id }) { ins ->
                            InstructionCard(ins) { viewingId = ins.id; viewingRead = false }
                        }
                    }
                    if (canEdit && draftList.isNotEmpty()) {
                        item { SectionTitle("پیش‌نویس‌ها", modifier = Modifier.padding(top = 8.dp)) }
                        items(draftList, key = { it.id }) { ins ->
                            InstructionCard(ins) { viewingId = ins.id; viewingRead = false }
                        }
                    }
                    if (!canEdit && approvedList.isEmpty()) {
                        item { EmptyState("دستورالعملی منتشر نشده است.", icon = Icons.Rounded.Description) }
                    }
                }
            }
        }
    }

    if (showChooser) {
        AlertDialog(
            onDismissRequest = { showChooser = false },
            title = { Text("افزودن دستورالعمل") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AddOptionCard(
                        icon = Icons.Rounded.EditNote, color = HseColors.SkyBlue,
                        title = "ثبت دستورالعمل جدید",
                        subtitle = "تکمیل دستی قالب هفت‌بخشی دستورالعمل"
                    ) {
                        showChooser = false; editing = null; showForm = true
                    }
                    AddOptionCard(
                        icon = Icons.Rounded.LibraryBooks, color = HseColors.SafetyGreen,
                        title = "کتابخانه دستورالعمل‌های استاندارد",
                        subtitle = "${PersianText.fa(InstructionLibrary.items.size)} دستورالعمل آماده مطابق قوانین ایران و استانداردهای بین‌المللی"
                    ) {
                        showChooser = false; showLibrary = true
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showChooser = false }) { Text("انصراف") } }
        )
    }

    if (showLibrary) {
        LibraryDialog(
            existingCodes = instructions.map { it.code }.toSet(),
            onDismiss = { showLibrary = false },
            onAdd = { item ->
                vm.addFromLibrary(item)
                showLibrary = false
            },
            onAddAll = { items ->
                items.forEach { vm.addFromLibrary(it) }
                showLibrary = false
            }
        )
    }

    if (showForm) {
        InstructionFormDialog(
            initial = editing,
            onDismiss = { showForm = false; editing = null },
            onSubmit = { input, submit ->
                vm.save(editing, input, submit)
                showForm = false
                editing = null
            }
        )
    }

    confirmApprove?.let { ins ->
        ConfirmDialog(
            title = "تأیید و انتشار دستورالعمل",
            message = "با تأیید «${ins.code} — ${ins.title}» به‌عنوان مدیر، نسخه PDF برای همه کاربران منتشر می‌شود و مهر تأیید سبز روی صفحه اول آن درج خواهد شد. ادامه می‌دهید؟",
            confirmText = "تأیید و انتشار",
            onConfirm = { vm.approve(ins); confirmApprove = null },
            onDismiss = { confirmApprove = null }
        )
    }

    confirmReturn?.let { ins ->
        ConfirmDialog(
            title = "بازگرداندن به پیش‌نویس",
            message = "با بازگرداندن «${ins.code} — ${ins.title}» به پیش‌نویس، مهر تأیید حذف می‌شود و دستورالعمل تا تأیید مجدد از دسترس کاربران خارج می‌شود.",
            confirmText = "بازگرداندن",
            danger = true,
            onConfirm = { vm.returnToDraft(ins); confirmReturn = null },
            onDismiss = { confirmReturn = null }
        )
    }

    confirmDelete?.let { ins ->
        ConfirmDialog(
            title = "حذف دستورالعمل",
            message = "دستورالعمل «${ins.code} — ${ins.title}» به سطل بازیافت منتقل می‌شود و تا ۳۰ روز قابل بازیابی است.",
            confirmText = "حذف",
            danger = true,
            onConfirm = { vm.delete(ins); confirmDelete = null; viewingId = null },
            onDismiss = { confirmDelete = null }
        )
    }
}

@Composable
private fun InstructionCard(ins: InstructionEntity, onOpen: () -> Unit) {
    val status = InstructionStatus.from(ins.approvalStatus)
    val approved = ins.isApproved
    val color = when {
        approved -> HseColors.SafetyGreen
        status == InstructionStatus.PENDING -> HseColors.SkyBlue
        else -> HseColors.WarningOrange
    }
    val subtitle = buildString {
        append(ins.category)
        append(" • نسخه ").append(PersianText.normalize(ins.docVersion))
        if (approved) {
            append(" • تأییدکننده: ").append(ins.approvedBy)
            append(" • ").append(JalaliDate.short(ins.approvedAt))
        } else if (ins.validUntil > 0) {
            append(" • اعتبار تا ").append(JalaliDate.short(ins.validUntil))
        }
    }
    ListItemCard(
        title = "${ins.code} — ${ins.title}",
        subtitle = subtitle,
        icon = when {
            approved -> Icons.Rounded.Verified
            status == InstructionStatus.PENDING -> Icons.Rounded.Schedule
            else -> Icons.Rounded.EditNote
        },
        iconColor = color,
        trailing = { StatusChip(if (approved) "تأیید شده" else status.fa, color) },
        titleMaxLines = 2,
        onClick = onOpen
    )
}

@Composable
private fun AddOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.08f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(40.dp).background(color.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = color, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = HseColors.TextPrimary, fontFamily = Vazirmatn)
                Text(subtitle, fontSize = 11.sp, color = HseColors.TextSecondary, fontFamily = Vazirmatn, lineHeight = 15.sp)
            }
            Icon(Icons.Rounded.ChevronLeft, null, tint = color, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun LibraryDialog(
    existingCodes: Set<String>,
    onDismiss: () -> Unit,
    onAdd: (LibraryInstruction) -> Unit,
    onAddAll: (List<LibraryInstruction>) -> Unit
) {
    val items = remember { InstructionLibrary.items }
    val unadded = items.filter { it.code !in existingCodes }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp).fillMaxHeight(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LibraryBooks, null, tint = HseColors.SafetyGreen, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("کتابخانه دستورالعمل‌های استاندارد", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (unadded.isNotEmpty()) {
                        TextButton(onClick = { onAddAll(unadded) }) {
                            Text("افزودن همه", fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "بستن") }
                }
                Text(
                    "این دستورالعمل‌ها مطابق قوانین و مقررات ایران و استانداردهای بین‌المللی و بر پایه قالب مستندات تدوین شده‌اند. هر مورد به‌صورت پیش‌نویس افزوده می‌شود و پس از بازبینی و تأیید مدیر، مهر تأیید سبز می‌گیرد.",
                    fontSize = 10.5.sp, color = HseColors.TextSecondary, fontFamily = Vazirmatn, lineHeight = 15.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(items, key = { it.code }) { item ->
                        val added = item.code in existingCodes
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = HseColors.SurfaceSoft),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${item.code} — ${item.title}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                                        color = HseColors.TextPrimary, fontFamily = Vazirmatn, maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${item.category} • ${item.keywords}",
                                        fontSize = 10.sp, color = HseColors.OrgBlue, fontFamily = Vazirmatn,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        item.summary, fontSize = 10.5.sp, color = HseColors.TextSecondary, fontFamily = Vazirmatn,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                if (added) {
                                    StatusChip("افزوده شده", HseColors.SafetyGreen)
                                } else {
                                    FilledTonalButton(
                                        onClick = { onAdd(item) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("افزودن", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormLabel(text: String) {
    Text(
        text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = HseColors.OrgBlue,
        fontFamily = Vazirmatn, modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun InstructionFormDialog(
    initial: InstructionEntity?,
    onDismiss: () -> Unit,
    onSubmit: (InstructionInput, Boolean) -> Unit
) {
    val categories = Categories.instruction
    var code by remember { mutableStateOf(initial?.code ?: "INS-") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var category by remember { mutableStateOf(initial?.category?.takeIf { it in categories } ?: categories.first()) }
    var version by remember { mutableStateOf(initial?.docVersion ?: "1.0") }
    var validUntil by remember { mutableStateOf(initial?.validUntil ?: 0L) }
    var keywords by remember { mutableStateOf(initial?.keywords ?: "") }
    var summary by remember { mutableStateOf(initial?.summary ?: "") }
    var purpose by remember { mutableStateOf(initial?.purpose ?: "") }
    var scope by remember { mutableStateOf(initial?.scope ?: "") }
    var referencesText by remember { mutableStateOf(initial?.referencesText ?: "") }
    var definitionsText by remember { mutableStateOf(initial?.definitionsText ?: "") }
    var responsibilitiesText by remember { mutableStateOf(initial?.responsibilitiesText ?: "") }
    var procedureText by remember { mutableStateOf(initial?.procedureText ?: "") }
    var attachmentsText by remember { mutableStateOf(initial?.attachmentsText ?: "") }
    var revisionNote by remember { mutableStateOf(initial?.revisionNote ?: "ایجاد مدرک") }
    var error by remember { mutableStateOf("") }

    fun submit(approval: Boolean) {
        if (code.isBlank() || title.isBlank()) {
            error = "کد و عنوان دستورالعمل الزامی است."
            return
        }
        error = ""
        onSubmit(
            InstructionInput(
                code = code.trim(), title = title.trim(), category = category,
                docVersion = version.trim().ifBlank { "1.0" }, validUntil = validUntil,
                keywords = keywords.trim(), summary = summary.trim(),
                purpose = purpose.trim(), scope = scope.trim(),
                referencesText = referencesText.trim(), definitionsText = definitionsText.trim(),
                responsibilitiesText = responsibilitiesText.trim(), procedureText = procedureText.trim(),
                attachmentsText = attachmentsText.trim(), revisionNote = revisionNote.trim().ifBlank { "ایجاد مدرک" }
            ),
            approval
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp).fillMaxHeight(0.93f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Description, null, tint = HseColors.OrgBlue, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (initial == null) "دستورالعمل جدید" else "ویرایش دستورالعمل",
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "بستن") }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FormLabel("مشخصات مدرک")
                    HseTextField(value = code, onValueChange = { code = it }, label = "کد دستورالعمل")
                    HseTextField(value = title, onValueChange = { title = it }, label = "عنوان دستورالعمل")
                    DropdownField(
                        label = "دسته‌بندی", options = categories,
                        selected = category, display = { it }, onSelect = { category = it },
                        leading = Icons.Rounded.Category
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.weight(1f)) {
                            HseTextField(value = version, onValueChange = { version = it }, label = "شماره ویرایش")
                        }
                    }
                    JalaliDateField(value = validUntil, onChange = { validUntil = it }, label = "تاریخ اعتبار تا (اختیاری)")
                    HseTextField(value = keywords, onValueChange = { keywords = it }, label = "کلمات کلیدی (با ویرگول جدا کنید)")
                    HseTextField(value = summary, onValueChange = { summary = it }, label = "خلاصه (چکیده)", singleLine = false, minLines = 2)

                    FormLabel("۱- هدف")
                    HseTextField(value = purpose, onValueChange = { purpose = it }, label = "هدف", singleLine = false, minLines = 2)
                    FormLabel("۲- دامنه کاربرد")
                    HseTextField(value = scope, onValueChange = { scope = it }, label = "دامنه کاربرد", singleLine = false, minLines = 2)
                    FormLabel("۳- منابع و مراجع")
                    HseTextField(value = referencesText, onValueChange = { referencesText = it }, label = "منابع و مراجع (هر مرجع در یک سطر)", singleLine = false, minLines = 3)
                    FormLabel("۴- تعاریف")
                    HseTextField(value = definitionsText, onValueChange = { definitionsText = it }, label = "تعاریف (هر مورد در یک سطر)", singleLine = false, minLines = 3)
                    FormLabel("۵- مسئولیت‌ها")
                    HseTextField(value = responsibilitiesText, onValueChange = { responsibilitiesText = it }, label = "مسئولیت‌ها (هر مورد در یک سطر)", singleLine = false, minLines = 3)
                    FormLabel("۶- شرح عملیات")
                    HseTextField(value = procedureText, onValueChange = { procedureText = it }, label = "مراحل اجرا (هر مرحله در یک سطر)", singleLine = false, minLines = 5)
                    FormLabel("۷- ضمائم و پیوست‌ها")
                    HseTextField(value = attachmentsText, onValueChange = { attachmentsText = it }, label = "ضمائم و پیوست‌ها (هر مورد در یک سطر)", singleLine = false, minLines = 2)
                    HseTextField(value = revisionNote, onValueChange = { revisionNote = it }, label = "شرح ویرایش (برای جدول تاریخچه بازنگری)")

                    Text(
                        "نکته: هر مورد را در یک سطر جداگانه بنویسید. برای فهرست‌ها از «•» در آغاز سطر و برای مراحل از شماره فارسی مانند «۱)» استفاده کنید. ارقام و نویسه‌ها هنگام ساخت PDF به‌صورت خودکار فارسی می‌شوند.",
                        fontSize = 10.5.sp, color = HseColors.TextSecondary, fontFamily = Vazirmatn, lineHeight = 15.sp
                    )
                    if (error.isNotBlank()) {
                        Text(error, color = HseColors.DangerRed, fontSize = 12.sp, fontFamily = Vazirmatn)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { submit(false) },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("ذخیره پیش‌نویس", fontSize = 12.sp) }
                    Button(
                        onClick = { submit(true) },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("ارسال برای تأیید", fontSize = 12.sp) }
                }
            }
        }
    }
}
