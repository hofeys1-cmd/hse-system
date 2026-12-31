package ir.hse.system.ui.auth

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ir.hse.system.core.designsystem.MiscoLogoBadge

/**
 * ورود سریع با اثر انگشت / داده بیومتریک دستگاه برای نشست‌های به‌خاطرسپاری‌شده
 */
@Composable
fun BiometricGate(
    activity: FragmentActivity,
    onVerified: () -> Unit,
    onFallback: () -> Unit
) {
    LaunchedEffect(Unit) {
        val manager = BiometricManager.from(activity)
        val can = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            onFallback()
            return@LaunchedEffect
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onVerified()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFallback()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("ورود به سامانه HSE")
            .setSubtitle("برای ورود سریع، اثر انگشت خود را تأیید کنید")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            MiscoLogoBadge(logoHeight = 46.dp)
            Spacer(Modifier.height(24.dp))
            Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text("در انتظار تأیید اثر انگشت…", fontSize = 16.sp)
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onFallback) { Text("استفاده از ورود با رمز عبور") }
        }
    }
}
