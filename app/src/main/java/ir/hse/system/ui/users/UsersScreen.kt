package ir.hse.system.ui.users

import androidx.compose.foundation.background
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
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.UsersViewModel
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow

/** پنل مدیریت کاربران: ایجاد، نقش، فعال/غیرفعال، بازیابی رمز + لاگ فعالیت‌ها */
@Composable
fun UsersScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: UsersViewModel = viewModel(initializer = { UsersViewModel(container) })
    val users by vm.users.collectAsState()
    val logs by vm.logs.collectAsState()
    val canManage = vm.canEdit

    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var roleTarget by remember { mutableStateOf<UserEntity?>(null) }
    var resetTarget by remember { mutableStateOf<UserEntity?>(null) }
    var tempPassword by remember { mutableStateOf("") }

    SectionScaffold(title = "مدیریت کاربران", onBack = onBack) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("کاربران") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("تاریخچه فعالیت") })
        }

        when (tab) {
            0 -> {
                if (!canManage) {
                    EmptyState("فقط مدیر کل سیستم به این بخش دسترسی دارد", icon = Icons.Rounded.Lock)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("ایجاد کاربر جدید")
                            }
                        }
                        items(users, key = { it.id }) { user ->
                            UserCard(
                                user = user,
                                canManage = canManage,
                                onRole = { roleTarget = user },
                                onToggle = { vm.setEnabled(user, !user.enabled) },
                                onReset = { resetTarget = user }
                            )
                        }
                    }
                }
            }
            1 -> {
                if (logs.isEmpty()) {
                    EmptyState("فعالیتی ثبت نشده است", icon = Icons.Rounded.History)
                } else {
                    LazyColumn(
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
                vm.create(username, fullName, phone, role, password, mustChange) { ok, msg ->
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
                    } else {
                        Surface(
                            color = HseColors.LightBlue,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                tempPassword,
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
                    }
                }
            },
            confirmButton = {
                Button(onClick = { resetTarget = null; tempPassword = "" }) { Text("بستن") }
            },
            dismissButton = {}
        )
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
            if (user.lastLoginAt > 0) {
                Text(
                    "آخرین ورود: ${JalaliDate.dateTime(user.lastLoginAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canManage) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
