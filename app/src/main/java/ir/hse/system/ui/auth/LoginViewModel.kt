package ir.hse.system.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hse.system.core.auth.AuthManager
import ir.hse.system.core.auth.LoginResult
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.di.AppContainer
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

    fun clearError() { _error.value = "" }
}
