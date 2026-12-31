package ir.hse.system.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import ir.hse.system.core.bale.BaleBotBrain
import ir.hse.system.core.bale.BaleBotConfig
import ir.hse.system.core.bale.isPlausibleBaleToken
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.RolePermissions
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.fmea.FmeaAiConfig
import ir.hse.system.core.fmea.FmeaAiMode
import ir.hse.system.core.fmea.FmeaAssistant
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.core.util.PersianText
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** تنظیمات: پروفایل، تغییر رمز، ورود بیومتریک، پشتیبان‌گیری/بازیابی، وضعیت ابر */
@Composable
fun SettingsScreen(onLogout: () -> Unit, onNavigate: (String) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val sessionUserId by produceState(initialValue = "") { value = container.session.currentUserId() ?: "" }
    val user by container.db.userDao().observeById(sessionUserId).collectAsState(null)
    val biometricEnabled by container.session.biometricEnabled.collectAsState(false)
    val lastBackup by container.session.lastBackupAt.collectAsState(0L)
    val sync by container.syncEngine.state.collectAsState()
    val db = container.db

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrentPassword by remember { mutableStateOf(false) }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var passwordMessage by remember { mutableStateOf("") }
    var profileMessage by remember { mutableStateOf("") }
    var backupMessage by remember { mutableStateOf("") }
    var aiMessage by remember { mutableStateOf("") }
    var showAiKey by remember { mutableStateOf(false) }
    val aiConfig by container.session.aiConfig.collectAsState(initial = FmeaAiConfig())
    var aiEndpoint by remember(aiConfig.endpoint) { mutableStateOf(aiConfig.endpoint) }
    var aiModel by remember(aiConfig.model) { mutableStateOf(aiConfig.model) }
    var aiKey by remember(aiConfig.apiKey) { mutableStateOf(aiConfig.apiKey) }
    var backups by remember { mutableStateOf<List<File>>(emptyList()) }
    val canManageBot = user?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_INSURANCE) } == true
    val baleConfig by container.session.baleConfig.collectAsState(initial = BaleBotConfig())
    val baleState by container.baleBot.state.collectAsState()
    var baleToken by remember(baleConfig.token) { mutableStateOf(baleConfig.token) }
    var showBaleToken by remember { mutableStateOf(false) }
    var baleMessage by remember { mutableStateOf("") }
    var baleBusy by remember { mutableStateOf(false) }
    val appVersion = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)
            "${info.versionName ?: ""} (${PersianText.fa(code.toInt())})"
        }.getOrDefault("")
    }

    LaunchedEffect(lastBackup) { backups = container.backup.listBackups() }

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val temp = File(context.cacheDir, "restore_${System.currentTimeMillis()}.zip")
                context.contentResolver.openInputStream(uri)?.use { input -> temp.outputStream().use { input.copyTo(it) } }
                val r = if (temp.exists()) container.backup.restoreFromBackup(temp.absolutePath) else false to "فایل خوانده نشد"
                temp.delete()
                r
            }
            backupMessage = result.second
        }
    }

    fun exportLatestBackup() {
        val latest = backups.firstOrNull() ?: return
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", latest)
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(android.content.Intent.EXTRA_STREAM, shareUri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "ارسال فایل پشتیبان"))
    }

    SectionScaffold(title = "تنظیمات", onBack = null) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---------- پروفایل ----------
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("پروفایل کاربری", style = MaterialTheme.typography.titleMedium, color = HseColors.OrgBlue)
                    Text(
                        user?.fullName ?: "—",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${user?.username ?: ""} • ${user?.let { Role.from(it.role).fa } ?: ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (user != null && user!!.lastLoginAt > 0) {
                        InfoRow("آخرین ورود", JalaliDate.dateTime(user!!.lastLoginAt))
                    }
                    user?.phone?.takeIf { it.isNotBlank() }?.let { InfoRow("موبایل", it) }
                    if (appVersion.isNotBlank()) InfoRow("نسخه برنامه", PersianText.digits(appVersion))
                    user?.let { u ->
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { profileMessage = ""; showProfileDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ویرایش مشخصات")
                        }
                        if (showProfileDialog) {
                            ProfileEditDialog(
                                initialName = u.fullName,
                                initialPhone = u.phone,
                                onDismiss = { showProfileDialog = false },
                                onSave = { name, phone ->
                                    scope.launch {
                                        val ok = container.auth.updateProfile(u, name, phone)
                                        profileMessage = if (ok) "مشخصات با موفقیت به‌روزرسانی شد" else "نام و نام خانوادگی نمی‌تواند خالی باشد"
                                        if (ok) showProfileDialog = false
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // ---------- تغییر رمز ----------
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تغییر رمز عبور", style = MaterialTheme.typography.titleMedium, color = HseColors.OrgBlue)
                    PasswordField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it; passwordMessage = "" },
                        label = "رمز فعلی",
                        show = showCurrentPassword,
                        onToggle = { showCurrentPassword = !showCurrentPassword }
                    )
                    PasswordField(
                        value = newPassword,
                        onValueChange = { newPassword = it; passwordMessage = "" },
                        label = "رمز جدید (حداقل ۶ کاراکتر)",
                        show = showNewPassword,
                        onToggle = { showNewPassword = !showNewPassword }
                    )
                    val mismatch = confirmPassword.isNotEmpty() && confirmPassword != newPassword
                    PasswordField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; passwordMessage = "" },
                        label = "تکرار رمز جدید",
                        show = showConfirmPassword,
                        onToggle = { showConfirmPassword = !showConfirmPassword },
                        isError = mismatch,
                        supportingText = if (mismatch) "رمز جدید و تکرار آن یکسان نیستند" else null
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val (ok, msg) = container.auth.changePassword(
                                        sessionUserId, currentPassword, newPassword
                                    )
                                    passwordMessage = msg
                                    if (ok) {
                                        currentPassword = ""; newPassword = ""; confirmPassword = ""
                                        showCurrentPassword = false; showNewPassword = false; showConfirmPassword = false
                                    }
                                }
                            },
                            enabled = currentPassword.length >= 4 && newPassword.length >= 6 && confirmPassword == newPassword
                        ) { Text("تغییر رمز") }
                        Text(
                            passwordMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (passwordMessage.contains("موفق")) HseColors.SafetyGreen else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // ---------- ورود بیومتریک ----------
            val activity = context as? FragmentActivity
            Card(shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Fingerprint, null, tint = HseColors.OrgBlue)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("ورود با اثر انگشت", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "ورود سریع به سامانه با داده بیومتریک این دستگاه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = biometricEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                scope.launch { container.session.setBiometric(false, "") }
                                return@Switch
                            }
                            if (activity == null) return@Switch
                            val can = BiometricManager.from(context).canAuthenticate(
                                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                            )
                            if (can != BiometricManager.BIOMETRIC_SUCCESS) {
                                profileMessage = "دستگاه شما از قفل بیومتریک یا رمز دستگاه پشتیبانی نمی‌کند"
                                return@Switch
                            }
                            val prompt = BiometricPrompt(
                                activity, ContextCompat.getMainExecutor(activity),
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                        scope.launch { container.session.setBiometric(true, sessionUserId) }
                                    }
                                }
                            )
                            prompt.authenticate(
                                BiometricPrompt.PromptInfo.Builder()
                                    .setTitle("فعال‌سازی ورود با اثر انگشت")
                                    .setSubtitle("برای تأیید، هویت خود را احراز کنید")
                                    .setAllowedAuthenticators(
                                        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                    )
                                    .build()
                            )
                        }
                    )
                }
            }

            // ---------- وضعیت ابر و همگام‌سازی ----------
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.clickableRow { onNavigate(ir.hse.system.ui.navigation.HseDestination.SYNC) }
            ) {
                Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (sync.cloudMode) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        null,
                        tint = if (sync.cloudMode) HseColors.SafetyGreen else HseColors.WarningOrange
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (sync.cloudMode) "حالت ابری فعال است" else "حالت محلی",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            if (sync.cloudMode)
                                "در صف ارسال: ${JalaliDate.toFa(sync.pendingOps)} • خطا: ${JalaliDate.toFa(sync.failedOps)}"
                            else "برای همگام‌سازی بین گوشی‌ها، اپ را در حالت ابری بیلد کنید",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Rounded.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // ---------- پشتیبان‌گیری ----------
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("پشتیبان‌گیری و بازیابی", style = MaterialTheme.typography.titleMedium, color = HseColors.OrgBlue)
                    Text(
                        if (lastBackup > 0) "آخرین پشتیبان‌گیری: ${JalaliDate.dateTime(lastBackup)}"
                        else "هنوز پشتیبان‌گیری نشده است (به‌صورت خودکار روزانه انجام می‌شود)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val path = withContext(Dispatchers.IO) { container.backup.createLocalBackup() }
                                    container.session.setLastBackup(System.currentTimeMillis())
                                    backupMessage = "پشتیبان ساخته شد: ${File(path).name}"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("پشتیبان‌گیری")
                        }
                        OutlinedButton(
                            onClick = { restorePicker.launch(arrayOf("application/zip", "application/octet-stream")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("بازیابی")
                        }
                    }
                    if (backups.isNotEmpty()) {
                        OutlinedButton(onClick = { exportLatestBackup() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ارسال آخرین پشتیبان (${backups.first().name})")
                        }
                    }
                    if (backupMessage.isNotBlank()) {
                        Text(backupMessage, style = MaterialTheme.typography.bodySmall, color = HseColors.OrgBlue)
                    }
                    Text(
                        "بازیابی رکوردهای موجود در فایل پشتیبان را با داده‌های فعلی ادغام می‌کند (نسخه جدیدتر حفظ می‌شود).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ---------- همیار هوشمند FMEA ----------
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = HseColors.SafetyGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("همیار هوشمند ارزیابی ریسک FMEA", style = MaterialTheme.typography.titleMedium, color = HseColors.OrgBlue)
                    }
                    Text(
                        "حالت همیار را انتخاب کنید. پیشنهادهای هوش مصنوعی فقط پس از تأیید شما در فرم FMEA اعمال می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FmeaAiMode.entries.forEach { m ->
                            FilterChip(
                                selected = aiConfig.modeEnum == m,
                                onClick = {
                                    val updated = when (m) {
                                        FmeaAiMode.OFFLINE -> aiConfig.copy(mode = m.name)
                                        FmeaAiMode.FREE_ONLINE -> aiConfig.copy(
                                            mode = m.name,
                                            endpoint = FmeaAssistant.FREE_ENDPOINT,
                                            model = FmeaAssistant.FREE_MODEL
                                        )
                                        FmeaAiMode.CUSTOM -> if (aiConfig.endpoint == FmeaAssistant.FREE_ENDPOINT) {
                                            FmeaAssistant.defaultConfig(FmeaAiMode.CUSTOM)
                                        } else aiConfig.copy(mode = m.name)
                                    }
                                    aiMessage = ""
                                    scope.launch {
                                        container.session.setAiConfig(updated)
                                        aiMessage = "حالت همیار روی «${updated.modeEnum.fa}» تنظیم شد."
                                    }
                                },
                                label = { Text(m.fa) }
                            )
                        }
                    }
                    Surface(color = HseColors.LightBlue, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            when (aiConfig.modeEnum) {
                                FmeaAiMode.OFFLINE ->
                                    "بدون اینترنت کار می‌کند و هیچ متنی از دستگاه خارج نمی‌شود؛ پیشنهادها بر پایه دانشنامه تخصصی صنعت فولاد و چارچوب AIAG-VDA تولید می‌شوند."
                                FmeaAiMode.FREE_ONLINE ->
                                    "رایگان و بدون کلید: متن فرم برای تحلیل به سرویس شخص ثالث Pollinations ارسال می‌شود. در صورت خطا یا قطعی اینترنت، همیار آفلاین به‌صورت خودکار پاسخ می‌دهد."
                                FmeaAiMode.CUSTOM ->
                                    "متن فرم به سرویس دلخواه شما (سازگار با OpenAI) ارسال می‌شود. آدرس، نام مدل و کلید را در ادامه وارد کنید."
                            },
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = HseColors.DarkBlue
                        )
                    }
                    if (aiConfig.modeEnum == FmeaAiMode.CUSTOM) {
                        HseTextField(
                            value = aiEndpoint,
                            onValueChange = { aiEndpoint = it; aiMessage = "" },
                            label = "آدرس سرویس (Endpoint)",
                            leading = Icons.Rounded.Link
                        )
                        HseTextField(
                            value = aiModel,
                            onValueChange = { aiModel = it; aiMessage = "" },
                            label = "نام مدل (Model)",
                            leading = Icons.Rounded.Memory
                        )
                        OutlinedTextField(
                            value = aiKey,
                            onValueChange = { aiKey = it; aiMessage = "" },
                            label = { Text("کلید API (اختیاری)") },
                            leadingIcon = { Icon(Icons.Rounded.Key, null) },
                            trailingIcon = {
                                IconButton(onClick = { showAiKey = !showAiKey }) {
                                    Icon(
                                        if (showAiKey) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        "نمایش کلید",
                                        tint = HseColors.TextSecondary
                                    )
                                }
                            },
                            singleLine = true,
                            visualTransformation = if (showAiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                val ep = aiEndpoint.trim()
                                if (ep.isBlank() || (!ep.startsWith("https://") && !ep.startsWith("http://"))) {
                                    aiMessage = "آدرس سرویس باید با https:// یا http:// شروع شود."
                                    return@Button
                                }
                                scope.launch {
                                    container.session.setAiConfig(
                                        FmeaAiConfig(
                                            mode = FmeaAiMode.CUSTOM.name,
                                            endpoint = ep,
                                            model = aiModel.trim().ifBlank { FmeaAssistant.CUSTOM_DEFAULT_MODEL },
                                            apiKey = aiKey.trim()
                                        )
                                    )
                                    aiMessage = "تنظیمات سرویس دلخواه ذخیره شد (فقط روی همین دستگاه)."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ذخیره تنظیمات سرویس دلخواه") }
                    }
                    if (aiMessage.isNotBlank()) {
                        Text(aiMessage, style = MaterialTheme.typography.bodySmall, color = HseColors.OrgBlue)
                    }
                    Text(
                        "این تنظیمات (حالت، آدرس، مدل و کلید) فقط روی حافظه همین دستگاه ذخیره می‌شود و هرگز به سرور یا فضای ابری ارسال نمی‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ---------- ربات پیام‌رسان بله ----------
            if (canManageBot) {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SmartToy, null, tint = HseColors.TealBright)
                            Spacer(Modifier.width(8.dp))
                            Text("ربات همیار بیمه در پیام‌رسان بله", style = MaterialTheme.typography.titleMedium, color = HseColors.OrgBlue)
                        }
                        Text(
                            "ربات را در گروه مجتمع یا پیمانکاران عضو کنید. ربات هوشمند فقط به پیام‌هایی پاسخ می‌دهد که شامل «همیار بیمه ...» یا «همیار وضعیت بیمه ...» باشند و به سایر پیام‌های گروه هیچ واکنشی نشان نمی‌دهد. پاسخ‌ها از داده‌های واقعی ثبت‌شده در همین برنامه ساخته می‌شوند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(color = HseColors.LightBlue, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("نمونه دستورهای قابل پاسخ:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = HseColors.DarkBlue)
                                Text("«همیار وضعیت بیمه شرکت آریا سازه»", style = MaterialTheme.typography.bodySmall, color = HseColors.DarkBlue)
                                Text("«همیار بیمه ${BaleBotBrain.COMPLEX_HINT}»", style = MaterialTheme.typography.bodySmall, color = HseColors.DarkBlue)
                                Text("سایر پیام‌ها (گفتگوی عادی اعضا) نادیده گرفته می‌شوند.", style = MaterialTheme.typography.labelSmall, color = HseColors.TextSecondary)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusChip(
                                when {
                                    baleState.running -> "ربات فعال و در حال دریافت پیام"
                                    baleConfig.enabled -> "ربات فعال است (در انتظار اتصال)"
                                    else -> "ربات غیرفعال است"
                                },
                                when {
                                    baleState.running -> HseColors.SafetyGreen
                                    baleConfig.enabled -> HseColors.WarningOrange
                                    else -> HseColors.TextSecondary
                                }
                            )
                            if (baleState.connected && baleState.botUsername.isNotBlank()) {
                                Text(
                                    "@${baleState.botUsername}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HseColors.OrgBlue
                                )
                            }
                        }
                        if (baleState.lastPollAt > 0) {
                            Text(
                                "آخرین بررسی پیام‌ها: ${JalaliDate.dateTime(baleState.lastPollAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (baleState.lastRepliedAt > 0) {
                            Text(
                                "آخرین پاسخ ارسالی: ${JalaliDate.dateTime(baleState.lastRepliedAt)} • ${JalaliDate.toFa(baleState.repliedCount)} پاسخ در این نشست",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (baleState.lastError.isNotBlank()) {
                            Text(
                                "آخرین خطا: ${baleState.lastError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        OutlinedTextField(
                            value = baleToken,
                            onValueChange = { baleToken = it; baleMessage = "" },
                            label = { Text("توکن ربات بله (از BotFather)") },
                            leadingIcon = { Icon(Icons.Rounded.Key, null) },
                            trailingIcon = {
                                IconButton(onClick = { showBaleToken = !showBaleToken }) {
                                    Icon(
                                        if (showBaleToken) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        "نمایش توکن",
                                        tint = HseColors.TextSecondary
                                    )
                                }
                            },
                            singleLine = true,
                            visualTransformation = if (showBaleToken) VisualTransformation.None else PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        baleBusy = true
                                        baleMessage = container.baleBot.configure(baleToken, true)
                                        baleBusy = false
                                    }
                                },
                                enabled = !baleBusy && baleToken.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (baleConfig.enabled) "اتصال مجدد ربات" else "ذخیره و فعال‌سازی ربات") }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        baleBusy = true
                                        baleMessage = container.baleBot.configure(baleToken, false)
                                        baleBusy = false
                                    }
                                },
                                enabled = !baleBusy && baleConfig.enabled,
                                modifier = Modifier.weight(1f)
                            ) { Text("غیرفعال‌سازی") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        baleBusy = true
                                        baleMessage = if (!isPlausibleBaleToken(baleToken)) {
                                            "قالب توکن ربات معتبر نیست. توکن کامل را از BotFather بله کپی کنید."
                                        } else {
                                            container.baleBot.testConnection(baleToken).fold(
                                                onSuccess = { "اتصال به بله برقرار شد؛ ربات: @${it.username.ifBlank { it.name }}" },
                                                onFailure = { "اتصال ناموفق بود: ${it.message ?: "خطای ناشناخته"}" }
                                            )
                                        }
                                        baleBusy = false
                                    }
                                },
                                enabled = !baleBusy && baleToken.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("تست اتصال توکن") }
                        }
                        if (baleMessage.isNotBlank()) {
                            Text(baleMessage, style = MaterialTheme.typography.bodySmall, color = HseColors.OrgBlue)
                        }
                        Text(
                            "نکات امنیتی و اجرایی: توکن ربات فقط روی حافظه همین دستگاه ذخیره می‌شود و هرگز به فضای ابری همگام‌سازی، پشتیبان‌گیری یا لاگ ارسال نمی‌شود. برای ساخت ربات در بله به BotFather (ble.ir/botfather) مراجعه کنید. پاسخ‌گویی بدون تأخیر تا زمانی که برنامه باز است انجام می‌شود؛ در پس‌زمینه بررسی دوره‌ای هر ۱۵ دقیقه (در صورت اتصال اینترنت) اجرا می‌شود.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (profileMessage.isNotBlank()) {
                Text(
                    profileMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (profileMessage.contains("موفق")) HseColors.SafetyGreen else MaterialTheme.colorScheme.error
                )
            }

            // ---------- خروج ----------
            Button(
                onClick = {
                    scope.launch {
                        container.auth.logout()
                        onLogout()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = HseColors.DangerRed.copy(alpha = 0.12f),
                    contentColor = HseColors.DangerRed
                ),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("خروج از حساب کاربری")
            }
            Text(
                "سامانه جامع مدیریت HSE — مجتمع فولاد بافق • نسخه ${PersianText.digits(appVersion.ifBlank { "1.7.0 (10)" })}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    show: Boolean,
    onToggle: () -> Unit,
    isError: Boolean = false,
    supportingText: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
        trailingIcon = {
            IconButton(onClick = onToggle) {
                Icon(
                    if (show) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    "نمایش یا مخفی‌سازی رمز",
                    tint = HseColors.TextSecondary
                )
            }
        },
        singleLine = true,
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun ProfileEditDialog(
    initialName: String,
    initialPhone: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ویرایش مشخصات") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HseTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "نام و نام خانوادگی",
                    leading = Icons.Rounded.Person
                )
                HseTextField(
                    value = phone,
                    onValueChange = { input -> phone = input.filter { it.isDigit() || it == '+' } },
                    label = "شماره موبایل",
                    leading = Icons.Rounded.Phone
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), phone.trim()) },
                enabled = name.isNotBlank()
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

/** کارت قابل کلیک بدون استفاده از overload آزمایشی Card */
private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
