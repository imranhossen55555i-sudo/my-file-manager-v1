package com.example.data.repository

import android.os.Build
import com.example.data.local.AuthSession
import com.example.data.local.EncryptedTokenStore
import com.example.data.local.SettingsDataStore
import com.example.data.remote.ApiClient
import com.example.data.remote.ChangePasswordRequest
import com.example.data.remote.ForgotPasswordRequest
import com.example.data.remote.HealthResponse
import com.example.data.remote.LoginRequest
import com.example.data.remote.LogoutRequest
import com.example.data.remote.RefreshRequest
import com.example.data.remote.RegisterRequest
import com.example.data.remote.ResetPasswordRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.IOException

class AuthRepository(
    private val tokenStore: EncryptedTokenStore,
    private val settingsStore: SettingsDataStore,
    private val apiClient: ApiClient
) {
    val sessionFlow: Flow<AuthSession> = tokenStore.sessionFlow

    private suspend fun service() =
        apiClient.getService(settingsStore.preferencesFlow.first().serverBaseUrl)

    suspend fun testServerHealth(candidateUrl: String): Result<HealthResponse> {
        return try {
            val normalized = SettingsDataStore.normalizeBaseUrl(candidateUrl)
            val response = apiClient.getService(normalized).health()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Server responded with HTTP ${response.code()}"))
            }
        } catch (e: IOException) {
            Result.failure(Exception("Cannot reach server: ${e.localizedMessage ?: "Network timeout"}"))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Connection failed"))
        }
    }

    suspend fun register(
        username: String,
        email: String,
        password: String,
        confirmPassword: String
    ): Result<String> {
        return try {
            val response = service().register(
                RegisterRequest(
                    username = username.trim(),
                    email = email.trim(),
                    password = password,
                    confirmPassword = confirmPassword
                )
            )
            if (response.isSuccessful) {
                Result.success(response.body()?.message ?: "ACCOUNT CREATED SUCCESSFULLY")
            } else {
                val msg = apiClient.parseError(response.errorBody()?.string())
                Result.failure(Exception(msg))
            }
        } catch (e: IOException) {
            Result.failure(Exception("Network unreachable. Verify Railway server URL in Server Config."))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Registration failed"))
        }
    }

    suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<AuthSession> {
        return try {
            val deviceId = settingsStore.getOrCreateDeviceId()
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            val response = service().login(
                LoginRequest(
                    identifier = identifier.trim(),
                    password = password,
                    deviceName = deviceName,
                    deviceId = deviceId
                )
            )
            if (response.isSuccessful && response.body()?.accessToken != null && response.body()?.user != null) {
                val body = response.body()!!
                val user = body.user!!
                val session = AuthSession(
                    userId = user.id,
                    username = user.username,
                    email = user.email,
                    accessToken = body.accessToken!!,
                    refreshToken = body.refreshToken.orEmpty(),
                    rememberMe = rememberMe,
                    expiresAtMs = System.currentTimeMillis() + ((body.expiresInSeconds ?: 900L) * 1000L)
                )
                tokenStore.saveSession(session)
                Result.success(session)
            } else {
                val msg = apiClient.parseError(response.errorBody()?.string())
                Result.failure(Exception(msg))
            }
        } catch (e: IOException) {
            Result.failure(Exception("Cannot connect to backend server. Check Server Config or internet."))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Authentication failed"))
        }
    }

    suspend fun validateExistingSession(): Boolean {
        val session = tokenStore.currentSession()
        if (!session.isAuthenticated) return false
        if (!session.rememberMe) {
            tokenStore.clearSession()
            return false
        }
        // If token is close to expiry and we are online, refresh transparently; if offline, keep valid session.
        if (System.currentTimeMillis() > session.expiresAtMs - 60_000L && session.refreshToken.isNotBlank()) {
            runCatching {
                val resp = service().refresh(RefreshRequest(session.refreshToken))
                val body = resp.body()
                if (resp.isSuccessful && body?.accessToken != null) {
                    tokenStore.saveSession(
                        session.copy(
                            accessToken = body.accessToken,
                            refreshToken = body.refreshToken ?: session.refreshToken,
                            expiresAtMs = System.currentTimeMillis() + ((body.expiresInSeconds ?: 900L) * 1000L)
                        )
                    )
                } else if (resp.code() == 401 || resp.code() == 403) {
                    tokenStore.clearSession()
                    return false
                }
            }
        }
        return tokenStore.currentSession().isAuthenticated
    }

    suspend fun forgotPassword(email: String): Result<String> {
        return try {
            val response = service().forgotPassword(ForgotPasswordRequest(email.trim()))
            if (response.isSuccessful) {
                Result.success(response.body()?.message ?: "Reset instructions sent to your email.")
            } else {
                Result.failure(Exception(apiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: IOException) {
            Result.failure(Exception("Network error. Cannot reach server."))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Request failed"))
        }
    }

    suspend fun resetPassword(token: String, newPassword: String, confirmPassword: String): Result<String> {
        return try {
            val response = service().resetPassword(
                ResetPasswordRequest(
                    token = token.trim(),
                    newPassword = newPassword,
                    confirmPassword = confirmPassword
                )
            )
            if (response.isSuccessful) {
                Result.success(response.body()?.message ?: "Password updated successfully.")
            } else {
                Result.failure(Exception(apiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: IOException) {
            Result.failure(Exception("Network error. Cannot reach server."))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Reset failed"))
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<String> {
        return try {
            val response = service().changePassword(ChangePasswordRequest(currentPassword, newPassword))
            if (response.isSuccessful) {
                Result.success(response.body()?.message ?: "Password changed successfully.")
            } else {
                Result.failure(Exception(apiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: IOException) {
            Result.failure(Exception("Network error. Cannot reach server."))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Password change failed"))
        }
    }

    suspend fun logout() {
        val session = tokenStore.currentSession()
        runCatching {
            service().logout(LogoutRequest(session.refreshToken.ifBlank { null }))
        }
        tokenStore.clearSession()
    }
}
