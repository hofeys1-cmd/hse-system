package ir.hse.system.ui.auth

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ir.hse.system.R
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.designsystem.*
import kotlinx.coroutines.launch

/**
 * صفحه ورود به سامانه — مطابق طرح سازمانی:
 * هدر تصویری مجتمع فولاد بافق، کارت ورود، ورود بیومتریک، درخواست حساب و دسترسی سریع
 */
@Composable
fun LoginScreen(vm: LoginViewModel) {
    val username by vm.username.collectAsState()
    val password by vm.password.collectAsState()
    val remember by vm.remember.collectAsState()
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()
    var showPassword by remember { mutableStateOf(false) }
    var showForgot by remember { mutableStateOf(false) }
    var showRegister by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf("") }
    var lockedModule by remember { mutableStateOf("") }

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(HseColors.NavyDeep, HseColors.DarkBlue, HseColors.NavyDeep)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            LoginHero()

            // بخش پایین (کارت + دسترسی سریع + فوتر) روی لبه پایین هدر کشیده می‌شود
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-44).dp)
                    .padding(bottom = 44.dp)
            ) {
                // ---------- کارت ورود ----------
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 30.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.height(26.dp))
                            Text(
                                "ورود به سامانه",
                                color = HseColors.DarkBlue, fontSize = 21.sp,
                                fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "لطفاً اطلاعات کاربری خود را وارد کنید",
                                color = HseColors.TextSecondary, fontSize = 12.5.sp, fontFamily = Vazirmatn
                            )
                            Spacer(Modifier.height(18.dp))

                            LoginField(
                                value = username,
                                onValueChange = { vm.username.value = it; vm.clearError(); infoMessage = "" },
                                placeholder = "نام کاربری یا کد پرسنلی",
                                icon = Icons.Rounded.Person
                            )
                            Spacer(Modifier.height(12.dp))
                            LoginField(
                                value = password,
                                onValueChange = { vm.password.value = it; vm.clearError(); infoMessage = "" },
                                placeholder = "رمز عبور",
                                icon = Icons.Rounded.Lock,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailing = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            if (showPassword) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            contentDescription = "نمایش رمز عبور",
                                            tint = HseColors.TextSecondary, modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            )

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = remember,
                                    onCheckedChange = { vm.remember.value = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = HseColors.DarkBlue, uncheckedColor = HseColors.FieldBorder
                                    ),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    "مرا به خاطر بسپار",
                                    color = HseColors.DarkBlue, fontSize = 12.5.sp,
                                    fontFamily = Vazirmatn, fontWeight = FontWeight.Medium
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    "❖ فراموشی رمز عبور",
                                    color = HseColors.SkyBlue, fontSize = 12.sp,
                                    fontFamily = Vazirmatn, fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showForgot = true }
                                        .padding(vertical = 8.dp, horizontal = 2.dp)
                                )
                            }

                            if (error.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    error, color = HseColors.DangerRed, fontSize = 12.5.sp,
                                    fontFamily = Vazirmatn, textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (infoMessage.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    infoMessage, color = HseColors.OrgBlue, fontSize = 12.sp,
                                    fontFamily = Vazirmatn, textAlign = TextAlign.Center,
                                    lineHeight = 19.sp, modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Spacer(Modifier.height(12.dp))

                            Button(
                                onClick = { vm.login() },
                                enabled = !loading,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HseColors.DarkBlue, contentColor = Color.White,
                                    disabledContainerColor = HseColors.DarkBlue.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.fillMaxWidth().height(54.dp)
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(
                                        color = Color.White, strokeWidth = 2.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Icon(Icons.AutoMirrored.Rounded.Login, null, modifier = Modifier.size(21.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("ورود به سامانه", fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn)
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HorizontalDivider(Modifier.weight(1f), color = HseColors.FieldBorder)
                                Text(
                                    "یا ورود با", color = HseColors.TextSecondary, fontSize = 12.sp,
                                    fontFamily = Vazirmatn, modifier = Modifier.padding(horizontal = 12.dp)
                                )
                                HorizontalDivider(Modifier.weight(1f), color = HseColors.FieldBorder)
                            }

                            Spacer(Modifier.height(14.dp))

                            OutlinedButton(
                                onClick = {
                                    if (activity == null) {
                                        infoMessage = "ورود بیومتریک در این دستگاه پشتیبانی نمی‌شود"
                                        return@OutlinedButton
                                    }
                                    scope.launch {
                                        val uid = vm.biometricUserId()
                                        if (uid.isBlank()) {
                                            infoMessage = "برای فعال‌سازی ورود با اثر انگشت، ابتدا با نام کاربری و رمز وارد شوید و از «تنظیمات» آن را فعال کنید."
                                            return@launch
                                        }
                                        val can = BiometricManager.from(context).canAuthenticate(
                                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                        )
                                        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
                                            infoMessage = "دستگاه شما از اثر انگشت یا قفل امنیتی پشتیبانی نمی‌کند"
                                            return@launch
                                        }
                                        val prompt = BiometricPrompt(
                                            activity, ContextCompat.getMainExecutor(activity),
                                            object : BiometricPrompt.AuthenticationCallback() {
                                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                                    vm.loginWithBiometric(uid)
                                                }

                                                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                                    infoMessage = "احراز هویت بیومتریک لغو شد"
                                                }
                                            }
                                        )
                                        prompt.authenticate(
                                            BiometricPrompt.PromptInfo.Builder()
                                                .setTitle("ورود به سامانه HSE")
                                                .setSubtitle("برای ورود سریع، هویت خود را تأیید کنید")
                                                .setAllowedAuthenticators(
                                                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                                )
                                                .build()
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, HseColors.FieldBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White, contentColor = HseColors.DarkBlue
                                ),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("ورود با اثر انگشت", fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = Vazirmatn)
                            }

                            Spacer(Modifier.height(14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PersonAdd, null, tint = HseColors.DarkBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("کاربر جدید هستید؟ ", color = HseColors.DarkBlue, fontSize = 12.5.sp, fontFamily = Vazirmatn)
                                Text(
                                    "ثبت‌نام کنید",
                                    color = HseColors.SafetyGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    fontFamily = Vazirmatn,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showRegister = true }
                                        .padding(vertical = 6.dp, horizontal = 2.dp)
                                )
                            }
                        }
                    }

                    // نشان دایره‌ای بالای کارت
                    Surface(
                        shape = CircleShape,
                        color = HseColors.DarkBlue,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(60.dp).align(Alignment.TopCenter)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.People, null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ---------- دسترسی سریع (پیش از ورود صرفاً راهنمایی است) ----------
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf(
                        "تنظیمات" to Icons.Rounded.Settings,
                        "گزارش‌ها" to Icons.Rounded.BarChart,
                        "اسناد" to Icons.Rounded.Folder,
                        "چک‌لیست‌ها" to Icons.Rounded.FactCheck,
                        "دستورالعمل‌ها" to Icons.Rounded.Description
                    ).forEach { (label, icon) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                                .clickable { lockedModule = label }
                                .padding(vertical = 10.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.height(5.dp))
                            Text(
                                label, color = Color.White, fontSize = 9.5.sp, fontFamily = Vazirmatn,
                                fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Eco, null, tint = HseColors.BrightGreenSoft, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "HSE Management System",
                        color = Color.White.copy(alpha = 0.85f), fontSize = 12.5.sp, fontFamily = Vazirmatn
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "مجتمع فولاد بافق (MISCO)",
                    color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontFamily = Vazirmatn
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showForgot) ForgotPasswordDialog(vm) { showForgot = false }
    if (showRegister) RegisterDialog(vm) { showRegister = false }
    if (lockedModule.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { lockedModule = "" },
            containerColor = Color.White,
            shape = RoundedCornerShape(22.dp),
            title = { Text("ورود به سامانه", fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, color = HseColors.DarkBlue) },
            text = {
                Text(
                    "برای دسترسی به بخش «$lockedModule» ابتدا باید با نام کاربری و رمز عبور وارد سامانه شوید.",
                    fontFamily = Vazirmatn, fontSize = 13.sp, color = HseColors.TextSecondary, lineHeight = 21.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { lockedModule = "" },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HseColors.DarkBlue)
                ) { Text("متوجه شدم", fontFamily = Vazirmatn) }
            }
        )
    }
}

// ---------------------------------------------------------------- هدر تصویری

@Composable
private fun LoginHero() {
    Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
        Image(
            painter = painterResource(R.drawable.hero_login),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        )
        // سایه‌گذاری برای خوانایی متن در سمت چپ
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    listOf(
                        HseColors.NavyDeep.copy(alpha = 0.88f),
                        HseColors.NavyDeep.copy(alpha = 0.55f),
                        HseColors.NavyDeep.copy(alpha = 0.05f)
                    )
                )
            )
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        HseColors.NavyDeep.copy(alpha = 0.30f),
                        Color.Transparent,
                        HseColors.NavyDeep.copy(alpha = 0.92f)
                    )
                )
            )
        )

        // بلوک برند در سمت چپ فیزیکی صفحه (در چیدمان RTL: TopEnd)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 16.dp, end = 12.dp)
                .width(204.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MiscoLogoBadge(logoHeight = 38.dp, corner = 12.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                "مجتمع فولاد بافق",
                color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
            )
            Text(
                "MISCO · Bafgh Steel Complex",
                color = Color.White.copy(alpha = 0.8f), fontSize = 9.sp, fontFamily = Vazirmatn, maxLines = 1
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HseColors.BrightGreen)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "سامانه جامع مدیریت ایمنی، بهداشت و محیط زیست",
                color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold,
                fontFamily = Vazirmatn, textAlign = TextAlign.Center, lineHeight = 22.sp
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "HSE", color = HseColors.BrightGreenSoft, fontSize = 13.sp,
                        fontWeight = FontWeight.Bold, fontFamily = Vazirmatn, letterSpacing = 1.sp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "ایمنی امروز، آینده‌ای پایدار",
                        color = Color.White, fontSize = 10.5.sp, fontFamily = Vazirmatn, maxLines = 1
                    )
                }
            }
        }

        // موج سبز تزئینی پایین هدر
        Canvas(modifier = Modifier.fillMaxWidth().height(74.dp).align(Alignment.BottomCenter)) {
            val w = size.width
            val h = size.height
            val blue = Path().apply {
                moveTo(0f, h * 0.68f)
                cubicTo(w * 0.28f, h * 0.18f, w * 0.64f, h * 0.22f, w, h * 0.58f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(blue, Color(0xFF0E4C8A).copy(alpha = 0.55f))

            val green = Path().apply {
                moveTo(0f, h * 0.56f)
                cubicTo(w * 0.30f, h * 0.06f, w * 0.64f, h * 0.28f, w, h * 0.44f)
            }
            drawPath(green, HseColors.BrightGreen, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))

            val greenSoft = Path().apply {
                moveTo(0f, h * 0.76f)
                cubicTo(w * 0.34f, h * 0.36f, w * 0.66f, h * 0.56f, w, h * 0.72f)
            }
            drawPath(greenSoft, HseColors.BrightGreenSoft.copy(alpha = 0.55f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

// ---------------------------------------------------------------- فیلد ورود

@Composable
private fun LoginField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                placeholder, color = HseColors.TextSecondary.copy(alpha = 0.9f),
                fontSize = 13.5.sp, fontFamily = Vazirmatn
            )
        },
        leadingIcon = {
            Icon(icon, null, tint = HseColors.DarkBlue, modifier = Modifier.size(22.dp))
        },
        trailingIcon = trailing,
        singleLine = true,
        visualTransformation = visualTransformation,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        textStyle = TextStyle(fontFamily = Vazirmatn, fontSize = 14.sp, color = HseColors.DarkBlue, fontWeight = FontWeight.Medium),
        modifier = modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = HseColors.OrgBlue,
            unfocusedBorderColor = HseColors.FieldBorder,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = HseColors.SurfaceSoft,
            cursorColor = HseColors.OrgBlue
        )
    )
}

// ---------------------------------------------------------------- بازیابی رمز

@Composable
private fun ForgotPasswordDialog(vm: LoginViewModel, onDismiss: () -> Unit) {
    var id by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(22.dp),
        title = { Text("بازیابی رمز عبور", fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, color = HseColors.DarkBlue) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!sent) {
                    Text(
                        "نام کاربری یا شماره موبایل خود را وارد کنید تا درخواست بازیابی رمز برای مدیر کل سیستم ثبت شود. پس از تأیید، رمز موقت از طریق مدیر کل به شما اعلام می‌شود.",
                        fontFamily = Vazirmatn, fontSize = 12.5.sp, color = HseColors.TextSecondary, lineHeight = 20.sp
                    )
                    LoginField(
                        value = id, onValueChange = { id = it; localError = "" },
                        placeholder = "نام کاربری یا شماره موبایل", icon = Icons.Rounded.Person
                    )
                    if (localError.isNotBlank()) {
                        Text(localError, fontFamily = Vazirmatn, fontSize = 12.sp, color = HseColors.DangerRed)
                    }
                } else {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = HseColors.SafetyGreen, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(result, fontFamily = Vazirmatn, fontSize = 13.sp, color = HseColors.TextPrimary, lineHeight = 21.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (!sent) {
                Button(
                    onClick = {
                        if (id.isBlank()) localError = "نام کاربری یا شماره موبایل را وارد کنید"
                        else vm.requestPasswordReset(id) { msg -> result = msg; sent = true }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HseColors.DarkBlue)
                ) { Text("ثبت درخواست", fontFamily = Vazirmatn) }
            } else {
                Button(
                    onClick = onDismiss, shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HseColors.DarkBlue)
                ) { Text("بستن", fontFamily = Vazirmatn) }
            }
        },
        dismissButton = {
            if (!sent) TextButton(onClick = onDismiss) { Text("انصراف", fontFamily = Vazirmatn) }
        }
    )
}

// ---------------------------------------------------------------- درخواست حساب کاربری

@Composable
private fun RegisterDialog(vm: LoginViewModel, onDismiss: () -> Unit) {
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(Role.USER) }
    var result by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(22.dp),
        title = { Text("درخواست حساب کاربری", fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, color = HseColors.DarkBlue) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!done) {
                    Text(
                        "حساب‌های کاربری پس از تأیید مدیر کل سیستم ایجاد می‌شوند. فرم زیر را تکمیل کنید تا درخواست شما در صف بررسی مدیر کل قرار گیرد؛ پس از تأیید، نام کاربری و رمز موقت به شما اعلام می‌شود.",
                        fontFamily = Vazirmatn, fontSize = 12.sp, color = HseColors.TextSecondary, lineHeight = 19.sp
                    )
                    LoginField(
                        value = fullName, onValueChange = { fullName = it; localError = "" },
                        placeholder = "نام و نام خانوادگی", icon = Icons.Rounded.Person
                    )
                    LoginField(
                        value = username, onValueChange = { username = it; localError = "" },
                        placeholder = "نام کاربری (حروف لاتین)", icon = Icons.Rounded.AlternateEmail,
                        keyboardType = KeyboardType.Ascii
                    )
                    LoginField(
                        value = phone, onValueChange = { phone = it; localError = "" },
                        placeholder = "شماره موبایل", icon = Icons.Rounded.Phone, keyboardType = KeyboardType.Phone
                    )
                    DropdownField(
                        label = "نقش درخواستی",
                        options = Role.entries.filter { it != Role.SUPER_ADMIN },
                        selected = role, display = { it.fa }, onSelect = { role = it },
                        leading = Icons.Rounded.Badge
                    )
                    LoginField(
                        value = note, onValueChange = { note = it },
                        placeholder = "واحد یا سمت (اختیاری)", icon = Icons.Rounded.Notes
                    )
                    if (localError.isNotBlank()) {
                        Text(localError, fontFamily = Vazirmatn, fontSize = 12.sp, color = HseColors.DangerRed)
                    }
                } else {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = HseColors.SafetyGreen, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(result, fontFamily = Vazirmatn, fontSize = 13.sp, color = HseColors.TextPrimary, lineHeight = 21.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (!done) {
                Button(
                    onClick = {
                        if (fullName.isBlank() || username.isBlank()) {
                            localError = "نام و نام کاربری الزامی است"
                        } else {
                            vm.requestAccount(fullName, username, phone, role, note) { ok, msg ->
                                if (ok) { result = msg; done = true } else localError = msg
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HseColors.DarkBlue)
                ) { Text("ثبت درخواست", fontFamily = Vazirmatn) }
            } else {
                Button(
                    onClick = onDismiss, shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HseColors.DarkBlue)
                ) { Text("بستن", fontFamily = Vazirmatn) }
            }
        },
        dismissButton = {
            if (!done) TextButton(onClick = onDismiss) { Text("انصراف", fontFamily = Vazirmatn) }
        }
    )
}
