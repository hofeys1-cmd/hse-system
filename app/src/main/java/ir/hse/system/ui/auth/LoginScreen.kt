package ir.hse.system.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hse.system.core.designsystem.HseColors
import ir.hse.system.core.designsystem.HseLogo
import ir.hse.system.core.designsystem.Vazirmatn
import ir.hse.system.core.sync.Cloud

@Composable
fun LoginScreen(vm: LoginViewModel, onForgotPassword: () -> Unit = {}) {
    val username by vm.username.collectAsState()
    val password by vm.password.collectAsState()
    val remember by vm.remember.collectAsState()
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()
    val loggedIn by vm.loggedIn.collectAsState()
    var showPassword by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(loggedIn) { if (loggedIn != null) vm.clearError() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(MaterialTheme.colorScheme.background)
    ) {
        // هدر گرادیان با لوگو (مطابق طرح سازمانی)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(HseColors.DarkBlue, HseColors.OrgBlue)),
                    RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
                )
                .padding(top = 40.dp, bottom = 44.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HseLogo(size = 76)
            Spacer(Modifier.height(14.dp))
            Text(
                "سامانه جامع مدیریت HSE",
                color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                fontFamily = Vazirmatn
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "ایمنی، بهداشت و محیط زیست",
                color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp,
                fontFamily = Vazirmatn
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "ایمنی امروز، آینده‌ای پایدار",
                color = HseColors.SafetyGreen.copy(alpha = 0.95f), fontSize = 12.sp,
                fontFamily = Vazirmatn
            )
        }

        Spacer(Modifier.height(18.dp))

        // کارت فرم ورود
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "ورود به سامانه",
                    style = MaterialTheme.typography.headlineSmall,
                    color = HseColors.DarkBlue
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "لطفاً اطلاعات کاری خود را وارد کنید",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(20.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { vm.username.value = it; vm.clearError() },
                    label = { Text("نام کاربری") },
                    leadingIcon = { Icon(Icons.Rounded.Person, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { vm.password.value = it; vm.clearError() },
                    label = { Text("رمز عبور") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                null
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = remember, onCheckedChange = { vm.remember.value = it })
                    Text("مرا به خاطر بسپار", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "فراموشی رمز عبور؟",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onForgotPassword() }
                    )
                }

                if (error.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = { vm.login() },
                    enabled = !loading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HseColors.DarkBlue, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            color = Color.White, strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.Login, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ورود به سامانه", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (!Cloud.configured) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "حالت محلی: همه اطلاعات روی این دستگاه ذخیره می‌شود",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(26.dp))

        // دسترسی سریع (مطابق طرح)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(
                Icons.Rounded.Description to "دستورالعمل‌ها",
                Icons.Rounded.FactCheck to "چک‌لیست‌ها",
                Icons.Rounded.Folder to "اسناد",
                Icons.Rounded.BarChart to "گزارش‌ها",
                Icons.Rounded.Settings to "تنظیمات"
            ).forEach { (icon, label) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = HseColors.LightBlue,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, null, tint = HseColors.DarkBlue, modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Spacer(Modifier.weight(1f))

        Text(
            "HSE Management System",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 20.dp).align(Alignment.CenterHorizontally)
        )
    }
}
