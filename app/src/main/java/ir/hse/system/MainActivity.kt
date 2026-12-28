package ir.hse.system

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.designsystem.HseTheme
import ir.hse.system.ui.MainScreen
import ir.hse.system.ui.auth.BiometricGate
import ir.hse.system.ui.auth.LoginScreen
import ir.hse.system.ui.auth.LoginViewModel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first

/** فعالیت اصلی: مدیریت نشست، ورود بیومتریک و میزبانی رابط کاربری */
class MainActivity : androidx.fragment.app.FragmentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        val container = (application as HseApp).container

        setContent {
            HseTheme {
                var sessionUserId by remember { mutableStateOf<String?>(null) }
                var biometricEnabled by remember { mutableStateOf(false) }
                var biometricVerified by remember { mutableStateOf(false) }
                var loaded by remember { mutableStateOf(false) }
                var logoutRequested by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    // رصد پیوسته نشست: پس از ورود موفق یا خروج، صفحه به‌طور خودکار عوض می‌شود
                    container.session.sessionUserId.collect { uid ->
                        sessionUserId = uid
                        biometricEnabled = container.session.biometricEnabled.first()
                        loaded = true
                    }
                }

                LaunchedEffect(logoutRequested) {
                    if (logoutRequested) {
                        sessionUserId = null
                        biometricVerified = false
                    }
                }

                when {
                    !loaded -> Unit
                    sessionUserId == null -> {
                        val vm: LoginViewModel = viewModel(initializer = { LoginViewModel(container.auth) })
                        LoginScreen(vm)
                    }
                    biometricEnabled && !biometricVerified -> {
                        BiometricGate(
                            activity = this,
                            onVerified = { biometricVerified = true },
                            onFallback = { logoutRequested = true }
                        )
                    }
                    else -> MainScreen(onLogout = { logoutRequested = true })
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
