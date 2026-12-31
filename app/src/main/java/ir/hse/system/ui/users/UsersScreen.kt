package ir.hse.system.ui.users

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.AccountRequestEntity
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.data.model.*
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.core.util.PersianText
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.UsersViewModel
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow

/**
 * پنل مدیر کل سیستم:
 * ۱) کاربران (آمار، جستجو، ایجاد، نقش، فعال/غیرفعال، بازیابی رمز)
 * ۲) درخواست‌های حساب کاربری و بازیابی رمز (تأیید/رد با ثبت نتیجه)
 * ۳) تاریخچه فعالیت
 */
@Composable
fun UsersScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: UsersViewModel = viewModel(initializer = { UsersViewModel(container) })
    val users by vm.users.collectAsState()
    val logs by vm.logs.collectAsState()
    val requests by vm.requests.collectAsState()
    val pendingCount by vm.pendingRequests.collectAsState()
    val currentUser by vm.user.collectAsState()
    val canManage = currentUser?.let {
        RolePermissions.of(Role.from(it.role)).contains(Permission.MANAGE_USERS)
    } == true

    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var roleTarget by remember { mutableStateOf<UserEntity?>(null) }
    var resetTarget by remember { mutableStateOf<UserEntity?>(null) }
    var tempPassword by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var requestFilter by remember { mutableStateOf<RequestStatus?>(RequestStatus.PENDING) }
    var approveTarget by remember { mutableStateOf<AccountRequestEntity?>(null) }
    var rejectTarget by remember { mutableStateOf<AccountRequestEntity?>(null) }

    SectionScaffold(title = "مدیریت کاربران", onBack = onBack) {
        if (currentUser == null) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@SectionScaffold
        }
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("کاربران") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("درخواست‌ها")
                    if (pendingCount > 0) {
                        Badge { Text(JalaliDate.toFa(pendingCount)) }
                    }
                }
            })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("تاریخچه فعالیت") })
        }

        when (tab) {
            0 -> UsersTab(
                users = users,
                pendingCount = pendingCount,
                canManage = canManage,
                query = query,
                onQuery = { query = it },
                onAdd = { showAdd = true },
                onOpenRequests = { tab = 1; requestFilter = RequestStatus.PENDING },
                onRole = { roleTarget = it },
                onToggle = { vm.setEnabled(it, !it.enabled) },
                onReset = { resetTarget = it }
            )

            1 -> {
                if (!canManage) {
                    EmptyState("فقط مدیر کل سیستم به این بخش دسترسی دارد", icon = Icons.Rounded.Lock)
                } else {
                    RequestsTab(
                        requests = requests,
                        filter = requestFilter,
                        onFilter = { requestFilter = it },
                        onApprove = { approveTarget = it },
                        onReject = { rejectTarget = it }
                    )
                }
            }

            2 -> {
                if (logs.isEmpty()) {
                    EmptyState("فعالیتی ثبت نشده است", icon = Icons.Rounded.History)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(logs, key = { it.id }) { log ->
                            Card(shape = RoundedCornerShape(12.dp)) {
                                Column(Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(log.action, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        Text(
                                            JalaliDate.relative(log.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (log.detail.isNotBlank()) {
                                        Text(log.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        log.userName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HseColors.OrgBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd && canManage) {
        AddUserDialog(
            onDismiss = { showAdd = false },
            onSubmit = { username, fullName, phone, role, password, mustChange ->
                vm.create(username, fullName, phone, role, password, mustChange) { ok, _ ->
                    if (ok) showAdd = false
                }
            }
        )
    }

    roleTarget?.let { user ->
        var role by remember(user.id) { mutableStateOf(Role.from(user.role)) }
        AlertDialog(
            onDismissRequest = { roleTarget = null },
            title = { Text("تغییر نقش: ${user.fullName}") },
            text = {
                DropdownField(
                    label = "نقش", options = Role.entries.toList(),
                    selected = role, display = { it.fa }, onSelect = { role = it },
                    leading = Icons.Rounded.AdminPanelSettings
                )
            },
            confirmButton = {
                Button(onClick = { vm.setRole(user, role); roleTarget = null }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { roleTarget = null }) { Text("انصراف") } }
        )
    }

    resetTarget?.let { user ->
        AlertDialog(
            onDismissRequest = { resetTarget = null; tempPassword = "" },
            title = { Text("بازیابی رمز عبور") },
            text = {
                Column {
                    Text("رمز موقت جدید برای «${user.fullName}» صادر شد. آن را به کاربر اعلام کنید:")
                    Spacer(Modifier.height(12.dp))
                    if (tempPassword.isBlank()) {
                        Button(onClick = {
                            vm.resetPassword(user) { tempPassword = it }
                        }) { Text("صدور رمز موقت") }
                    } else if (tempPassword.length == 6 && tempPassword.all { it.isDigit() }) {
                        Surface(
                            color = HseColors.LightBlue,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                PersianText.digits(tempPassword),
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.headlineMedium,
                                color = HseColors.DarkBlue
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "کاربر در ورود بعدی ملزم به تغییر رمز خواهد بود",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            tempPassword,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { tempPassword = "" }) { Text("تلاش مجدد") }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { resetTarget = null; tempPassword = "" }) { Text("بستن") }
            },
            dismissButton = {}
        )
    }

    approveTarget?.let { req ->
        ApproveRequestDialog(
            request = req,
            onDismiss = { approveTarget = null },
            onApproveAccount = { role, callback -> vm.approveAccountRequest(req, role, callback) },
            onApproveReset = { callback -> vm.approvePasswordResetRequest(req, callback) }
        )
    }

    rejectTarget?.let { req ->
        RejectRequestDialog(
            request = req,
            onDismiss = { rejectTarget = null },
            onReject = { reason, callback -> vm.rejectRequest(req, reason, callback) }
        )
    }
}

// ---------------------------------------------------------------- تب کاربران

@Composable
private fun ColumnScope.UsersTab(
    users: List<UserEntity>,
    pendingCount: Int,
    canManage: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onAdd: () -> Unit,
    onOpenRequests: () -> Unit,
    onRole: (UserEntity) -> Unit,
    onToggle: (UserEntity) -> Unit,
    onReset: (UserEntity) -> Unit
) {
    if (!canManage) {
        EmptyState("فقط مدیر کل سیستم به این بخش دسترسی دارد", icon = Icons.Rounded.Lock)
        return
    }
    val managerRoles = remember {
        setOf(
            Role.SUPER_ADMIN, Role.HSE_MANAGER, Role.FIRE_MANAGER, Role.MEDICAL_MANAGER,
            Role.DEFENSE_MANAGER, Role.ENV_MANAGER, Role.DOC_CONTROL
        )
    }
    val filteredUsers = remember(users, query) {
        val q = query.trim()
        if (q.isBlank()) users else users.filter {
            it.fullName.contains(q, ignoreCase = true) ||
                it.username.contains(q, ignoreCase = true) ||
                it.phone.contains(q, ignoreCase = true)
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AdminStats(
                total = users.size,
                active = users.count { it.enabled },
                pending = pendingCount,
                managers = users.count { Role.from(it.role) in managerRoles }
            )
        }
        if (pendingCount > 0) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = HseColors.WarningOrange.copy(alpha = 0.14f))
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PendingActions, null, tint = HseColors.WarningOrange)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${JalaliDate.toFa(pendingCount)} درخواست در انتظار تأیید مدیر کل سیستم است",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenRequests) { Text("بررسی") }
                    }
                }
            }
        }
        item {
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ایجاد کاربر جدید")
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                placeholder = { Text("جستجو: نام، نام کاربری یا موبایل") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = if (query.isNotBlank()) {
                    { IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "پاک کردن جستجو") } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (filteredUsers.isEmpty()) {
            item {
                EmptyState(
                    if (query.isBlank()) "کاربری ثبت نشده است" else "کاربری با این مشخصات یافت نشد",
                    icon = Icons.Rounded.Search
                )
            }
        } else {
            items(filteredUsers, key = { it.id }) { user ->
                UserCard(
                    user = user,
                    canManage = canManage,
                    onRole = { onRole(user) },
                    onToggle = { onToggle(user) },
                    onReset = { onReset(user) }
                )
            }
        }
    }
}

@Composable
private fun AdminStats(total: Int, active: Int, pending: Int, managers: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdminStat("کل کاربران", total, Icons.Rounded.Groups, HseColors.OrgBlue, Modifier.weight(1f))
            AdminStat("کاربران فعال", active, Icons.Rounded.HowToReg, HseColors.SafetyGreen, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdminStat(
                "در انتظار تأیید", pending, Icons.Rounded.PendingActions,
                if (pending > 0) HseColors.WarningOrange else HseColors.TextSecondary, Modifier.weight(1f)
            )
            AdminStat("نقش‌های مدیریتی", managers, Icons.Rounded.AdminPanelSettings, HseColors.Purple, Modifier.weight(1f))
        }
    }
}

@Composable
private fun AdminStat(label: String, value: Int, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = color, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    JalaliDate.toFa(value), color = HseColors.DarkBlue, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                )
                Text(
                    label, color = HseColors.TextSecondary, fontSize = 10.5.sp,
                    fontFamily = Vazirmatn, maxLines = 1, softWrap = false
                )
            }
        }
    }
}

@Composable
private fun UserCard(
    user: UserEntity,
    canManage: Boolean,
    onRole: () -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit
) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            (if (user.enabled) HseColors.SafetyGreen else HseColors.TextSecondary).copy(alpha = 0.15f),
                            androidx.compose.foundation.shape.CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        user.fullName.take(1),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (user.enabled) HseColors.SafetyGreen else HseColors.TextSecondary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(user.fullName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${user.username} • ${Role.from(user.role).fa}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusChip(if (user.enabled) "فعال" else "غیرفعال", if (user.enabled) HseColors.SafetyGreen else HseColors.TextSecondary)
            }
            if (user.phone.isNotBlank() || user.mustChangePassword) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (user.phone.isNotBlank()) {
                        Text(
                            "موبایل: ${PersianText.digits(user.phone)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (user.mustChangePassword) {
                        StatusChip("الزام تغییر رمز", HseColors.WarningOrange)
                    }
                }
            }
            if (user.lastLoginAt > 0) {
                Text(
                    "آخرین ورود: ${JalaliDate.dateTime(user.lastLoginAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canManage) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onRole) {
                        Icon(Icons.Rounded.AdminPanelSettings, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("نقش")
                    }
                    TextButton(onClick = onReset) {
                        Icon(Icons.Rounded.Key, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("بازیابی رمز")
                    }
                    Spacer(Modifier.weight(1f))
                    Switch(checked = user.enabled, onCheckedChange = { onToggle() })
                }
            }
        }
    }
}

// ---------------------------------------------------------------- تب درخواست‌ها

@Composable
private fun ColumnScope.RequestsTab(
    requests: List<AccountRequestEntity>,
    filter: RequestStatus?,
    onFilter: (RequestStatus?) -> Unit,
    onApprove: (AccountRequestEntity) -> Unit,
    onReject: (AccountRequestEntity) -> Unit
) {
    val filtered = remember(requests, filter) {
        if (filter == null) requests else requests.filter { RequestStatus.from(it.status) == filter }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf<RequestStatus?>(RequestStatus.PENDING, RequestStatus.APPROVED, RequestStatus.REJECTED, null).forEach { status ->
            FilterChip(
                selected = filter == status,
                onClick = { onFilter(status) },
                label = { Text(status?.fa ?: "همه") }
            )
        }
    }
    if (filtered.isEmpty()) {
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            item {
                EmptyState(
                    when (filter) {
                        RequestStatus.PENDING -> "درخواست در انتظار بررسی وجود ندارد"
                        RequestStatus.APPROVED -> "درخواست تأییدشده‌ای وجود ندارد"
                        RequestStatus.REJECTED -> "درخواست ردشده‌ای وجود ندارد"
                        null -> "هنوز درخواستی ثبت نشده است"
                    },
                    icon = Icons.Rounded.AssignmentInd
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { request ->
                RequestCard(
                    request = request,
                    onApprove = { onApprove(request) },
                    onReject = { onReject(request) }
                )
            }
        }
    }
}

@Composable
private fun RequestCard(request: AccountRequestEntity, onApprove: () -> Unit, onReject: () -> Unit) {
    val kind = RequestKind.from(request.kind)
    val status = RequestStatus.from(request.status)
    val (accent, icon) = when (kind) {
        RequestKind.ACCOUNT -> HseColors.OrgBlue to Icons.Rounded.PersonAdd
        RequestKind.PASSWORD_RESET -> HseColors.Purple to Icons.Rounded.LockReset
    }
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) { Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (kind == RequestKind.ACCOUNT) request.fullName else "بازیابی رمز عبور",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "${kind.fa} • ${request.username}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusChip(status.fa, requestStatusColor(status))
            }
            if (kind == RequestKind.ACCOUNT) InfoRow("نقش درخواستی", Role.from(request.requestedRole).fa)
            if (request.phone.isNotBlank()) InfoRow("موبایل", PersianText.digits(request.phone))
            if (request.note.isNotBlank()) InfoRow("توضیح", request.note)
            InfoRow("تاریخ ثبت", JalaliDate.dateTime(request.createdAt))
            if (status != RequestStatus.PENDING) {
                InfoRow("بررسی‌کننده", request.reviewedByName)
                InfoRow("تاریخ بررسی", if (request.reviewedAt > 0) JalaliDate.dateTime(request.reviewedAt) else "")
                InfoRow("دلیل رد", if (status == RequestStatus.REJECTED) request.reviewNote else "")
            }
            if (status == RequestStatus.PENDING) {
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = HseColors.SafetyGreen),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (kind == RequestKind.ACCOUNT) "تأیید و ایجاد حساب" else "تأیید و صدور رمز",
                            fontSize = 12.5.sp, textAlign = TextAlign.Center
                        )
                    }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Close, null, tint = HseColors.DangerRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("رد درخواست", color = HseColors.DangerRed, fontSize = 12.5.sp)
                    }
                }
            }
        }
    }
}

private fun requestStatusColor(status: RequestStatus): Color = when (status) {
    RequestStatus.PENDING -> HseColors.WarningOrange
    RequestStatus.APPROVED -> HseColors.SafetyGreen
    RequestStatus.REJECTED -> HseColors.DangerRed
}

@Composable
private fun ApproveRequestDialog(
    request: AccountRequestEntity,
    onDismiss: () -> Unit,
    onApproveAccount: (Role, (String, String) -> Unit) -> Unit,
    onApproveReset: ((String, String) -> Unit) -> Unit
) {
    val kind = RequestKind.from(request.kind)
    var role by remember(request.id) {
        mutableStateOf(Role.from(request.requestedRole).let { if (it == Role.SUPER_ADMIN) Role.USER else it })
    }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var issued by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("تأیید درخواست") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (issued.isBlank()) {
                    Text(
                        if (kind == RequestKind.ACCOUNT)
                            "با تأیید درخواست، حساب کاربری «${request.fullName}» با نقش انتخابی ساخته می‌شود و رمز موقت ۶ رقمی صادر می‌گردد."
                        else
                            "با تأیید درخواست، برای «${request.fullName}» رمز موقت ۶ رقمی صادر و رمز فعلی باطل می‌شود.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    InfoRow("نام کاربری", request.username)
                    if (kind == RequestKind.ACCOUNT) {
                        DropdownField(
                            label = "نقش کاربر",
                            options = Role.entries.toList(),
                            selected = role,
                            display = { it.fa },
                            onSelect = { role = it; error = "" },
                            leading = Icons.Rounded.AdminPanelSettings
                        )
                    }
                    Text(
                        "رمز موقت فقط همین یک‌بار نمایش داده می‌شود؛ آن را به کاربر اعلام کنید. کاربر در ورود اول ملزم به تغییر رمز است.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (error.isNotBlank()) {
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = HseColors.SafetyGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (kind == RequestKind.ACCOUNT) "حساب کاربری ایجاد شد" else "رمز موقت صادر شد",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    InfoRow("نام کاربری", request.username)
                    Surface(color = HseColors.LightBlue, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            PersianText.digits(issued),
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            style = MaterialTheme.typography.headlineMedium,
                            color = HseColors.DarkBlue,
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        "رمز موقت را به کاربر اعلام کنید. در ورود اول، تغییر رمز اجباری است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (issued.isBlank()) {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        error = ""
                        val callback: (String, String) -> Unit = { temp, err ->
                            busy = false
                            if (temp.isNotBlank()) issued = temp else error = err.ifBlank { "عملیات انجام نشد" }
                        }
                        if (kind == RequestKind.ACCOUNT) onApproveAccount(role, callback) else onApproveReset(callback)
                    }
                ) { Text(if (kind == RequestKind.ACCOUNT) "تأیید و ایجاد حساب" else "تأیید و صدور رمز") }
            } else {
                Button(onClick = onDismiss) { Text("بستن") }
            }
        },
        dismissButton = {
            if (issued.isBlank()) TextButton(onClick = onDismiss, enabled = !busy) { Text("انصراف") }
        }
    )
}

@Composable
private fun RejectRequestDialog(
    request: AccountRequestEntity,
    onDismiss: () -> Unit,
    onReject: (String, (Boolean) -> Unit) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("رد درخواست") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "درخواست «${request.fullName}» (${request.username}) رد می‌شود. در صورت تمایل دلیل رد را بنویسید:",
                    style = MaterialTheme.typography.bodySmall
                )
                HseTextField(value = reason, onValueChange = { reason = it }, label = "دلیل رد (اختیاری)")
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = HseColors.DangerRed),
                onClick = {
                    busy = true
                    onReject(reason) { busy = false; onDismiss() }
                }
            ) { Text("رد درخواست") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("انصراف") } }
    )
}

// ---------------------------------------------------------------- ایجاد کاربر

@Composable
private fun AddUserDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, Role, String, Boolean) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(Role.USER) }
    var password by remember { mutableStateOf("") }
    var mustChange by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ایجاد کاربر جدید") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HseTextField(value = username, onValueChange = { username = it }, label = "نام کاربری", leading = Icons.Rounded.Person)
                HseTextField(value = fullName, onValueChange = { fullName = it }, label = "نام و نام خانوادگی")
                HseTextField(value = phone, onValueChange = { phone = it }, label = "شماره موبایل (اختیاری)")
                DropdownField(
                    label = "نقش", options = Role.entries.toList(),
                    selected = role, display = { it.fa }, onSelect = { role = it },
                    leading = Icons.Rounded.AdminPanelSettings
                )
                HseTextField(value = password, onValueChange = { password = it }, label = "رمز عبور", leading = Icons.Rounded.Lock)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = mustChange, onCheckedChange = { mustChange = it })
                    Text("الزام تغییر رمز در ورود اول", style = MaterialTheme.typography.bodySmall)
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (username.isBlank() || fullName.isBlank() || password.length < 6) {
                    error = "نام کاربری، نام کامل و رمز (حداقل ۶ کاراکتر) الزامی است"
                    return@Button
                }
                onSubmit(username.trim(), fullName.trim(), phone.trim(), role, password, mustChange)
            }) { Text("ایجاد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
