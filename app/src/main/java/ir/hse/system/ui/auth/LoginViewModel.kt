package ir.hse.system.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hse.system.core.auth.AuthManager
import ir.hse.system.core.auth.LoginResult
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.data.model.Role
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class LoginViewModel(private val auth: AuthManager) : ViewModel() {

    val username = MutableStateFlow("")
    val password = MutableStateFlow("")
    val remember = MutableStateFlow(true)

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    private val _error = MutableStateFlow("")
    val error: StateFlow<String> = _error

    private val _loggedIn = MutableStateFlow<UserEntity?>(null)
    val loggedIn: StateFlow<UserEntity?> = _loggedIn

    init {
        // پیش‌پرکردن نام کاربری به‌خاطر سپرده‌شده
        viewModelScope.launch {
            val saved = auth.rememberedUsername()
            if (saved.isNotBlank() && username.value.isBlank()) username.value = saved
        }
    }

    fun login() {
        if (_loading.value) return
        val u = username.value.trim()
        val p = password.value
        if (u.isBlank() || p.isBlank()) {
            _error.value = "نام کاربری و رمز عبور را وارد کنید"
            return
        }
        _loading.value = true
        _error.value = ""
        viewModelScope.launch {
            when (val result = auth.login(u, p, remember.value)) {
                is LoginResult.Success -> _loggedIn.value = result.user
                is LoginResult.Failure -> _error.value = result.message
            }
            _loading.value = false
        }
    }

    /** ورود سریع با اثر انگشت برای کاربری که روی این دستگاه فعال شده است */
    fun loginWithBiometric(userId: String) {
        if (_loading.value) return
        _loading.value = true
        _error.value = ""
        viewModelScope.launch {
            when (val result = auth.loginWithBiometric(userId)) {
                is LoginResult.Success -> _loggedIn.value = result.user
                is LoginResult.Failure -> _error.value = result.message
            }
            _loading.value = false
        }
    }

    suspend fun biometricUserId(): String = auth.biometricUserId()

    fun requestPasswordReset(identifier: String, onResult: (String) -> Unit) {
        val id = identifier.trim()
        if (id.isBlank()) {
            onResult("نام کاربری یا شماره موبایل خود را وارد کنید")
            return
        }
        viewModelScope.launch { onResult(auth.requestPasswordReset(id)) }
    }

    fun requestAccount(
        fullName: String, username: String, phone: String, role: Role, note: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val (ok, msg) = auth.requestAccount(fullName, username, phone, role, note)
            onResult(ok, msg)
        }
    }

    fun clearError() { _error.value = "" }
}
