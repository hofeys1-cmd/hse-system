package ir.hse.system.ui.insurance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.InsurancePolicyEntity
import ir.hse.system.core.data.model.InsuranceOwnerType
import ir.hse.system.core.data.model.InsurancePolicyType
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.insurance.InsurancePolicyInput
import ir.hse.system.core.insurance.InsuranceRules
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.InsuranceViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow

private enum class InsuranceFilter(val fa: String) {
    ALL("همه"),
    NEEDS_ACTION("نیازمند اقدام"),
    EXPIRING("در آستانه انقضا"),
    EXPIRED("منقضی‌شده"),
    ACTIVE("معتبر"),
    COMPLEX("مجتمع"),
    CONTRACTORS("پیمانکاران")
}

/** مدیریت بیمه‌نامه‌های پیمانکاران و مجتمع: ثبت، ویرایش، تمدید و پایش انقضا */
@Composable
fun InsuranceScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: InsuranceViewModel = viewModel(initializer = { InsuranceViewModel(container) })
    val policies by vm.policies.collectAsState()
    val canEdit by vm.canEditFlow.collectAsState()

    val now = System.currentTimeMillis()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(InsuranceFilter.ALL) }
    var detailTarget by remember { mutableStateOf<InsurancePolicyEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<InsurancePolicyEntity?>(null) }
    var renewTarget by remember { mutableStateOf<InsurancePolicyEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var formEditing by remember { mutableStateOf<InsurancePolicyEntity?>(null) }

    val daysOf = { p: InsurancePolicyEntity -> InsuranceRules.daysUntil(p.expiryDate, now) }
    val total = policies.size
    val expiringCount = policies.count { daysOf(it) in 0..InsuranceRules.REMINDER_DAYS }
    val expiredCount = policies.count { daysOf(it) < 0 }

    val filtered = policies.filter { p ->
        val days = daysOf(p)
        val owner = InsuranceOwnerType.from(p.ownerType)
        val filterOk = when (filter) {
            InsuranceFilter.ALL -> true
            InsuranceFilter.NEEDS_ACTION -> days != Int.MIN_VALUE && days <= InsuranceRules.REMINDER_DAYS
            InsuranceFilter.EXPIRING -> days in 0..InsuranceRules.REMINDER_DAYS
            InsuranceFilter.EXPIRED -> days < 0
            InsuranceFilter.ACTIVE -> days > InsuranceRules.REMINDER_DAYS
            InsuranceFilter.COMPLEX -> owner == InsuranceOwnerType.COMPLEX
            InsuranceFilter.CONTRACTORS -> owner == InsuranceOwnerType.CONTRACTOR
        }
        val q = query.trim()
        val queryOk = q.isBlank() || listOf(p.companyName, p.policyNumber, p.insurerName, p.subject)
            .any { it.contains(q, ignoreCase = true) }
        filterOk && queryOk
    }.sortedWith(
        compareBy(
            { urgencyRank(InsuranceRules.statusFor(daysOf(it))) },
            { it.expiryDate },
            { it.companyName }
        )
    )

    SectionScaffold(
        title = "بیمه‌نامه‌ها",
        subtitle = "پیمانکاران و مجتمع — ثبت، تمدید و پایش انقضا",
        onBack = onBack,
        actions = {
            if (canEdit) {
                IconButton(onClick = {
                    formEditing = null
                    showForm = true
                }) {
                    Icon(Icons.Rounded.Add, "ثبت بیمه‌نامه")
                }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryBox("کل بیمه‌نامه‌ها", total, HseColors.OrgBlue, Modifier.weight(1f))
                    SummaryBox("در آستانه انقضا", expiringCount, HseColors.WarningOrange, Modifier.weight(1f))
                    SummaryBox("منقضی‌شده", expiredCount, HseColors.DangerRed, Modifier.weight(1f))
                }
            }
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = HseColors.SkyBlue.copy(alpha = 0.10f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HseColors.SkyBlue.copy(alpha = 0.35f))
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = HseColors.OrgBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "یادآوری خودکار انقضا فعال است: ۷ روز پیش از پایان اعتبار، در روز انقضا و ۷ روز پس از انقضا (اگر تمدید نشده باشد) اعلان ثبت می‌شود. با ثبت یا تمدید بیمه‌نامه، بررسی همان لحظه انجام می‌گیرد و سپس روزانه تکرار می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HseColors.DarkBlue
                        )
                    }
                }
            }
            item {
                HseTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "جستجو: نام شرکت، شماره بیمه‌نامه، بیمه‌گر یا موضوع",
                    leading = Icons.Rounded.Search
                )
            }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InsuranceFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.fa) }
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        if (total == 0) "بیمه‌نامه‌ای ثبت نشده است. با دکمه + اولین بیمه‌نامه را ثبت کنید."
                        else "موردی با این جستجو یا فیلتر یافت نشد.",
                        icon = Icons.Rounded.HealthAndSafety
                    )
                }
            } else {
                items(filtered, key = { it.id }) { policy ->
                    InsuranceCard(
                        policy = policy,
                        daysLeft = daysOf(policy),
                        onClick = { detailTarget = policy }
                    )
                }
            }
        }
    }

    if (showForm) {
        PolicyFormDialog(
            existing = formEditing,
            onDismiss = { showForm = false },
            onSubmit = { input ->
                val editing = formEditing
                if (editing == null) vm.add(input) { showForm = false }
                else vm.update(editing, input) { showForm = false }
            }
        )
    }

    renewTarget?.let { policy ->
        RenewPolicyDialog(
            policy = policy,
            onDismiss = { renewTarget = null },
            onSubmit = { start, expiry, premium, notes ->
                vm.renew(policy, start, expiry, premium, notes) { renewTarget = null }
            }
        )
    }

    deleteTarget?.let { policy ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف بیمه‌نامه") },
            text = {
                Text("بیمه‌نامه «${policy.companyName} — ${policy.policyNumber}» حذف شود؟ رکورد به سطل بازیافت منتقل می‌شود.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.delete(policy)
                        deleteTarget = null
                        detailTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HseColors.DangerRed)
                ) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("انصراف") } }
        )
    }

    detailTarget?.let { policy ->
        val days = InsuranceRules.daysUntil(policy.expiryDate, System.currentTimeMillis())
        val status = InsuranceRules.statusFor(days)
        AlertDialog(
            onDismissRequest = { detailTarget = null },
            title = {
                Column {
                    Text(policy.companyName.ifBlank { "بیمه‌نامه" })
                    Text(
                        "بیمه‌نامه ${policy.policyNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusChip("${status.fa} — ${InsuranceRules.statusPhrase(days)}", insuranceStatusColor(status))
                    InfoRow("مالک", InsuranceOwnerType.from(policy.ownerType).fa)
                    InfoRow("نوع بیمه", InsurancePolicyType.from(policy.policyType).fa)
                    InfoRow("شرکت بیمه‌گر", policy.insurerName.ifBlank { "—" })
                    if (policy.subject.isNotBlank()) InfoRow("موضوع / شرح پوشش", policy.subject)
                    InfoRow("مبلغ پوشش (ریال)", policy.coverageAmount.ifBlank { "—" })
                    InfoRow("حق بیمه (ریال)", policy.premiumAmount.ifBlank { "—" })
                    InfoRow("شروع اعتبار", if (policy.startDate > 0) JalaliDate.short(policy.startDate) else "—")
                    InfoRow("پایان اعتبار", JalaliDate.short(policy.expiryDate))
                    if (policy.contactPerson.isNotBlank() || policy.contactPhone.isNotBlank()) {
                        InfoRow("رابط", listOf(policy.contactPerson, policy.contactPhone).filter { it.isNotBlank() }.joinToString(" — "))
                    }
                    if (policy.notes.isNotBlank()) InfoRow("یادداشت", policy.notes)
                    if (policy.renewalCount > 0) {
                        val last = buildString {
                            append("${JalaliDate.toFa(policy.renewalCount)} بار")
                            if (policy.lastRenewedAt > 0) append(" — آخرین تمدید: ${JalaliDate.short(policy.lastRenewedAt)}")
                            if (policy.lastRenewedBy.isNotBlank()) append(" توسط ${policy.lastRenewedBy}")
                            if (policy.previousExpiryDate > 0) append(" (انقضای قبلی: ${JalaliDate.short(policy.previousExpiryDate)})")
                        }
                        InfoRow("سابقه تمدید", last)
                    }
                }
            },
            confirmButton = {
                if (canEdit) {
                    Row {
                        TextButton(
                            onClick = {
                                detailTarget = null
                                deleteTarget = policy
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = HseColors.DangerRed)
                        ) { Text("حذف") }
                        TextButton(onClick = {
                            detailTarget = null
                            renewTarget = policy
                        }) { Text("تمدید") }
                        Button(onClick = {
                            formEditing = policy
                            detailTarget = null
                            showForm = true
                        }) { Text("ویرایش") }
                    }
                } else {
                    Button(onClick = { detailTarget = null }) { Text("بستن") }
                }
            },
            dismissButton = {
                if (canEdit) TextButton(onClick = { detailTarget = null }) { Text("بستن") }
            }
        )
    }
}

@Composable
private fun SummaryBox(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.10f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(JalaliDate.toFa(value), color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label, color = HseColors.DarkBlue, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun InsuranceCard(policy: InsurancePolicyEntity, daysLeft: Int, onClick: () -> Unit) {
    val status = InsuranceRules.statusFor(daysLeft)
    val color = insuranceStatusColor(status)
    Card(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.HealthAndSafety, null, tint = color, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        policy.companyName.ifBlank { "بدون نام" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        "${InsuranceOwnerType.from(policy.ownerType).fa} • ${InsurancePolicyType.from(policy.policyType).fa}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                StatusChip(status.fa, color)
            }
            HorizontalDivider(color = Color(0xFFEDF2F7))
            Text(
                "شماره بیمه‌نامه: ${policy.policyNumber.ifBlank { "—" }} | بیمه‌گر: ${policy.insurerName.ifBlank { "—" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "پایان اعتبار: ${JalaliDate.short(policy.expiryDate)} — ${InsuranceRules.statusPhrase(daysLeft)}",
                style = MaterialTheme.typography.bodySmall,
                color = color,
                fontWeight = FontWeight.Medium
            )
            if (policy.renewalCount > 0) {
                Text(
                    "تمدیدشده: ${JalaliDate.toFa(policy.renewalCount)} بار" +
                        if (policy.lastRenewedAt > 0) " — آخرین تمدید: ${JalaliDate.short(policy.lastRenewedAt)}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PolicyFormDialog(
    existing: InsurancePolicyEntity?,
    onDismiss: () -> Unit,
    onSubmit: (InsurancePolicyInput) -> Unit
) {
    var ownerType by remember(existing?.id) {
        mutableStateOf(existing?.let { InsuranceOwnerType.from(it.ownerType) } ?: InsuranceOwnerType.CONTRACTOR)
    }
    var companyName by remember(existing?.id) { mutableStateOf(existing?.companyName ?: "") }
    var policyNumber by remember(existing?.id) { mutableStateOf(existing?.policyNumber ?: "") }
    var insurerName by remember(existing?.id) { mutableStateOf(existing?.insurerName ?: "") }
    var policyType by remember(existing?.id) {
        mutableStateOf(existing?.let { InsurancePolicyType.from(it.policyType) } ?: InsurancePolicyType.LIABILITY)
    }
    var subject by remember(existing?.id) { mutableStateOf(existing?.subject ?: "") }
    var coverageAmount by remember(existing?.id) { mutableStateOf(existing?.coverageAmount ?: "") }
    var premiumAmount by remember(existing?.id) { mutableStateOf(existing?.premiumAmount ?: "") }
    var startDate by remember(existing?.id) { mutableStateOf(existing?.startDate ?: 0L) }
    var expiryDate by remember(existing?.id) { mutableStateOf(existing?.expiryDate ?: 0L) }
    var contactPerson by remember(existing?.id) { mutableStateOf(existing?.contactPerson ?: "") }
    var contactPhone by remember(existing?.id) { mutableStateOf(existing?.contactPhone ?: "") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "ثبت بیمه‌نامه جدید" else "ویرایش بیمه‌نامه") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DropdownField(
                    label = "مالک بیمه‌نامه", options = InsuranceOwnerType.entries.toList(),
                    selected = ownerType, display = { it.fa },
                    onSelect = {
                        ownerType = it
                        if (it == InsuranceOwnerType.COMPLEX && companyName.isBlank()) {
                            companyName = InsuranceRules.DEFAULT_COMPLEX_NAME
                        }
                    },
                    leading = Icons.Rounded.Business
                )
                HseTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = if (ownerType == InsuranceOwnerType.COMPLEX) "نام مجتمع / شرکت" else "نام شرکت پیمانکار"
                )
                HseTextField(value = policyNumber, onValueChange = { policyNumber = it }, label = "شماره بیمه‌نامه")
                HseTextField(value = insurerName, onValueChange = { insurerName = it }, label = "شرکت بیمه‌گر")
                DropdownField(
                    label = "نوع بیمه‌نامه", options = InsurancePolicyType.entries.toList(),
                    selected = policyType, display = { it.fa }, onSelect = { policyType = it },
                    leading = Icons.Rounded.HealthAndSafety
                )
                HseTextField(value = subject, onValueChange = { subject = it }, label = "موضوع / شرح پوشش (اختیاری)")
                HseTextField(value = coverageAmount, onValueChange = { coverageAmount = it }, label = "مبلغ پوشش به ریال (اختیاری)")
                HseTextField(value = premiumAmount, onValueChange = { premiumAmount = it }, label = "حق بیمه به ریال (اختیاری)")
                JalaliDateField(value = startDate, onChange = { startDate = it }, label = "تاریخ شروع اعتبار (اختیاری)")
                JalaliDateField(value = expiryDate, onChange = { expiryDate = it }, label = "تاریخ پایان اعتبار (الزامی)")
                HseTextField(value = contactPerson, onValueChange = { contactPerson = it }, label = "رابط بیمه‌نامه (اختیاری)")
                HseTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = "تلفن رابط (اختیاری)")
                HseTextField(
                    value = notes, onValueChange = { notes = it },
                    label = "یادداشت (اختیاری)", singleLine = false, minLines = 2
                )
                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                error = when {
                    companyName.isBlank() -> "نام شرکت / مجتمع الزامی است."
                    policyNumber.isBlank() -> "شماره بیمه‌نامه الزامی است."
                    insurerName.isBlank() -> "نام شرکت بیمه‌گر الزامی است."
                    expiryDate <= 0 -> "تاریخ پایان اعتبار الزامی است."
                    startDate > 0 && expiryDate <= startDate -> "تاریخ پایان اعتبار باید پس از تاریخ شروع باشد."
                    else -> ""
                }
                if (error.isNotBlank()) return@Button
                onSubmit(
                    InsurancePolicyInput(
                        ownerType = ownerType,
                        companyName = companyName,
                        policyNumber = policyNumber,
                        insurerName = insurerName,
                        policyType = policyType,
                        subject = subject,
                        coverageAmount = coverageAmount,
                        premiumAmount = premiumAmount,
                        startDate = startDate,
                        expiryDate = expiryDate,
                        contactPerson = contactPerson,
                        contactPhone = contactPhone,
                        notes = notes
                    )
                )
            }) { Text(if (existing == null) "ثبت" else "ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun RenewPolicyDialog(
    policy: InsurancePolicyEntity,
    onDismiss: () -> Unit,
    onSubmit: (newStartDate: Long, newExpiryDate: Long, newPremiumAmount: String, newNotes: String) -> Unit
) {
    var newStartDate by remember(policy.id) { mutableStateOf(policy.expiryDate) }
    var newExpiryDate by remember(policy.id) { mutableStateOf(0L) }
    var newPremium by remember(policy.id) { mutableStateOf(policy.premiumAmount) }
    var newNotes by remember(policy.id) { mutableStateOf(policy.notes) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تمدید بیمه‌نامه") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "${policy.companyName} — بیمه‌نامه ${policy.policyNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "پایان اعتبار فعلی: ${JalaliDate.short(policy.expiryDate)}" +
                        if (policy.renewalCount > 0) " | تمدیدهای قبلی: ${JalaliDate.toFa(policy.renewalCount)}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                JalaliDateField(value = newStartDate, onChange = { newStartDate = it }, label = "شروع دوره جدید")
                JalaliDateField(value = newExpiryDate, onChange = { newExpiryDate = it }, label = "پایان اعتبار جدید (الزامی)")
                HseTextField(value = newPremium, onValueChange = { newPremium = it }, label = "حق بیمه دوره جدید به ریال")
                HseTextField(
                    value = newNotes, onValueChange = { newNotes = it },
                    label = "یادداشت تمدید", singleLine = false, minLines = 2
                )
                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                error = when {
                    newExpiryDate <= 0 -> "تاریخ پایان اعتبار جدید الزامی است."
                    newExpiryDate <= policy.expiryDate ->
                        "تاریخ پایان اعتبار جدید باید پس از تاریخ انقضای فعلی (${JalaliDate.short(policy.expiryDate)}) باشد."
                    newStartDate > 0 && newExpiryDate <= newStartDate ->
                        "تاریخ پایان اعتبار جدید باید پس از تاریخ شروع دوره جدید باشد."
                    else -> ""
                }
                if (error.isNotBlank()) return@Button
                onSubmit(newStartDate, newExpiryDate, newPremium, newNotes)
            }) { Text("ثبت تمدید") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

private fun urgencyRank(status: InsuranceRules.Status): Int = when (status) {
    InsuranceRules.Status.EXPIRES_TODAY -> 0
    InsuranceRules.Status.EXPIRING_SOON -> 1
    InsuranceRules.Status.EXPIRED -> 2
    InsuranceRules.Status.ACTIVE -> 3
}

private fun insuranceStatusColor(status: InsuranceRules.Status): Color = when (status) {
    InsuranceRules.Status.ACTIVE -> HseColors.SafetyGreen
    InsuranceRules.Status.EXPIRING_SOON -> HseColors.Amber
    InsuranceRules.Status.EXPIRES_TODAY -> HseColors.WarningOrange
    InsuranceRules.Status.EXPIRED -> HseColors.DangerRed
}
