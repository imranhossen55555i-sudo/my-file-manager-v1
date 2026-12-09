package com.example.ui.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.SettingsDataStore
import com.example.data.repository.AuthRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SplashState(
    val progress: Float = 0f,
    val statusLine: String = "INITIALIZING MATRIX KERNEL...",
    val targetRoute: SplashTarget = SplashTarget.LOADING
)

enum class SplashTarget { LOADING, LOGIN, HOME }

data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val rememberMe: Boolean = true,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val bannerMessage: String? = null,
    val serverTestStatus: String? = null,
    val isTestingServer: Boolean = false
)

data class RegisterUiState(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class ForgotPasswordUiState(
    val email: String = "",
    val resetToken: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val tokenSent: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    private val _splashState = MutableStateFlow(SplashState())
    val splashState: StateFlow<SplashState> = _splashState.asStateFlow()

    private val _loginState = MutableStateFlow(LoginUiState())
    val loginState: StateFlow<LoginUiState> = _loginState.asStateFlow()

    private val _registerState = MutableStateFlow(RegisterUiState())
    val registerState: StateFlow<RegisterUiState> = _registerState.asStateFlow()

    private val _forgotState = MutableStateFlow(ForgotPasswordUiState())
    val forgotState: StateFlow<ForgotPasswordUiState> = _forgotState.asStateFlow()

    fun runSplashSequence() {
        if (_splashState.value.targetRoute != SplashTarget.LOADING) return
        viewModelScope.launch {
            val steps = listOf(
                0.25f to "MOUNTING ENCRYPTED LOCAL VAULT...",
                0.55f to "LOADING ARCHIVE CODECS & INDEX...",
                0.85f to "VERIFYING SECURE SESSION TOKEN..."
            )
            for ((pct, msg) in steps) {
                _splashState.update { it.copy(progress = pct, statusLine = msg) }
                delay(320L)
            }
            val valid = authRepository.validateExistingSession()
            _splashState.update {
                it.copy(
                    progress = 1f,
                    statusLine = if (valid) "ACCESS GRANTED" else "AUTHENTICATION REQUIRED",
                    targetRoute = if (valid) SplashTarget.HOME else SplashTarget.LOGIN
                )
            }
        }
    }

    fun setLoginBanner(message: String?) {
        _loginState.update { it.copy(bannerMessage = message, errorMessage = null) }
    }

    fun onLoginIdentifierChange(value: String) {
        _loginState.update { it.copy(identifier = value, errorMessage = null) }
    }

    fun onLoginPasswordChange(value: String) {
        _loginState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onRememberMeChange(checked: Boolean) {
        _loginState.update { it.copy(rememberMe = checked) }
    }

    fun submitLogin(onSuccess: () -> Unit) {
        val state = _loginState.value
        if (state.identifier.isBlank()) {
            _loginState.update { it.copy(errorMessage = "Username or Email is required.") }
            return
        }
        if (state.password.isEmpty()) {
            _loginState.update { it.copy(errorMessage = "Password is required.") }
            return
        }
        viewModelScope.launch {
            _loginState.update { it.copy(isLoading = true, errorMessage = null, bannerMessage = null) }
            val result = authRepository.login(state.identifier, state.password, state.rememberMe)
            result.fold(
                onSuccess = {
                    _loginState.update { it.copy(isLoading = false, password = "") }
                    onSuccess()
                },
                onFailure = { err ->
                    _loginState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Invalid credentials")
                    }
                }
            )
        }
    }

    fun onRegisterUsernameChange(v: String) = _registerState.update { it.copy(username = v, errorMessage = null) }
    fun onRegisterEmailChange(v: String) = _registerState.update { it.copy(email = v, errorMessage = null) }
    fun onRegisterPasswordChange(v: String) = _registerState.update { it.copy(password = v, errorMessage = null) }
    fun onRegisterConfirmChange(v: String) = _registerState.update { it.copy(confirmPassword = v, errorMessage = null) }

    fun submitRegistration(onSuccess: (String) -> Unit) {
        val s = _registerState.value
        val username = s.username.trim()
        val email = s.email.trim()
        when {
            username.length < 3 -> {
                _registerState.update { it.copy(errorMessage = "Username must be at least 3 characters.") }
                return
            }
            !username.matches(Regex("^[a-zA-Z0-9_.-]+$")) -> {
                _registerState.update { it.copy(errorMessage = "Username may only contain letters, numbers, _, ., -") }
                return
            }
            email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                _registerState.update { it.copy(errorMessage = "Please enter a valid Email Address.") }
                return
            }
            s.password.length < 8 -> {
                _registerState.update { it.copy(errorMessage = "Password must be at least 8 characters.") }
                return
            }
            s.password != s.confirmPassword -> {
                _registerState.update { it.copy(errorMessage = "Password and Confirm Password do not match.") }
                return
            }
        }
        viewModelScope.launch {
            _registerState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.register(username, email, s.password, s.confirmPassword)
            result.fold(
                onSuccess = {
                    _registerState.value = RegisterUiState()
                    onSuccess("ACCOUNT CREATED SUCCESSFULLY")
                },
                onFailure = { err ->
                    _registerState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Registration failed")
                    }
                }
            )
        }
    }

    fun onForgotEmailChange(v: String) = _forgotState.update { it.copy(email = v, errorMessage = null) }
    fun onResetTokenChange(v: String) = _forgotState.update { it.copy(resetToken = v, errorMessage = null) }
    fun onResetNewPasswordChange(v: String) = _forgotState.update { it.copy(newPassword = v, errorMessage = null) }
    fun onResetConfirmChange(v: String) = _forgotState.update { it.copy(confirmPassword = v, errorMessage = null) }

    fun requestPasswordReset() {
        val email = _forgotState.value.email.trim()
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _forgotState.update { it.copy(errorMessage = "Enter a valid Email Address.") }
            return
        }
        viewModelScope.launch {
            _forgotState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            authRepository.forgotPassword(email).fold(
                onSuccess = { msg ->
                    _forgotState.update { it.copy(isLoading = false, tokenSent = true, successMessage = msg) }
                },
                onFailure = { err ->
                    _forgotState.update { it.copy(isLoading = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun confirmPasswordReset(onSuccess: () -> Unit) {
        val s = _forgotState.value
        when {
            s.resetToken.isBlank() -> {
                _forgotState.update { it.copy(errorMessage = "Reset Token is required.") }
                return
            }
            s.newPassword.length < 8 -> {
                _forgotState.update { it.copy(errorMessage = "New password must be at least 8 characters.") }
                return
            }
            s.newPassword != s.confirmPassword -> {
                _forgotState.update { it.copy(errorMessage = "Passwords do not match.") }
                return
            }
        }
        viewModelScope.launch {
            _forgotState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepository.resetPassword(s.resetToken, s.newPassword, s.confirmPassword).fold(
                onSuccess = {
                    _forgotState.value = ForgotPasswordUiState()
                    setLoginBanner("PASSWORD RESET SUCCESSFUL. PLEASE LOGIN.")
                    onSuccess()
                },
                onFailure = { err ->
                    _forgotState.update { it.copy(isLoading = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun saveAndTestServerUrl(url: String) {
        viewModelScope.launch {
            _loginState.update { it.copy(isTestingServer = true, serverTestStatus = null) }
            settingsStore.setServerBaseUrl(url)
            val result = authRepository.testServerHealth(url)
            result.fold(
                onSuccess = { h ->
                    _loginState.update {
                        it.copy(
                            isTestingServer = false,
                            serverTestStatus = "ONLINE: ${h.status.uppercase()} (DB: ${h.database})"
                        )
                    }
                },
                onFailure = { err ->
                    _loginState.update {
                        it.copy(
                            isTestingServer = false,
                            serverTestStatus = "ERROR: ${err.message}"
                        )
                    }
                }
            )
        }
    }
}
