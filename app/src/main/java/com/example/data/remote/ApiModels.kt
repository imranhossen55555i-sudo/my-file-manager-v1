package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String = "",
    val database: String = "",
    val timestamp: String = ""
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String,
    @Json(name = "confirm_password") val confirmPassword: String
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val identifier: String, // username or email
    val password: String,
    @Json(name = "device_name") val deviceName: String,
    @Json(name = "device_id") val deviceId: String
)

@JsonClass(generateAdapter = true)
data class RefreshRequest(
    @Json(name = "refresh_token") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class LogoutRequest(
    @Json(name = "refresh_token") val refreshToken: String? = null
)

@JsonClass(generateAdapter = true)
data class ForgotPasswordRequest(
    val email: String
)

@JsonClass(generateAdapter = true)
data class ResetPasswordRequest(
    val token: String,
    @Json(name = "new_password") val newPassword: String,
    @Json(name = "confirm_password") val confirmPassword: String
)

@JsonClass(generateAdapter = true)
data class ChangePasswordRequest(
    @Json(name = "current_password") val currentPassword: String,
    @Json(name = "new_password") val newPassword: String
)

@JsonClass(generateAdapter = true)
data class UserDto(
    val id: String,
    val username: String,
    val email: String,
    @Json(name = "email_verified") val emailVerified: Boolean = false,
    @Json(name = "account_status") val accountStatus: String = "active",
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val message: String? = null,
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "expires_in_seconds") val expiresInSeconds: Long? = null,
    val user: UserDto? = null
)

@JsonClass(generateAdapter = true)
data class MessageResponse(
    val message: String,
    @Json(name = "reset_token_preview") val resetTokenPreview: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorResponse(
    val error: String? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class FileMetadataDto(
    val id: String? = null,
    @Json(name = "file_path") val filePath: String,
    @Json(name = "file_name") val fileName: String,
    @Json(name = "parent_path") val parentPath: String,
    @Json(name = "mime_type") val mimeType: String,
    @Json(name = "size_bytes") val sizeBytes: Long,
    @Json(name = "is_directory") val isDirectory: Boolean,
    @Json(name = "checksum_sha256") val checksumSha256: String? = null,
    @Json(name = "modified_at") val modifiedAt: Long
)

@JsonClass(generateAdapter = true)
data class FileMetadataSyncRequest(
    @Json(name = "device_id") val deviceId: String,
    val files: List<FileMetadataDto>
)

@JsonClass(generateAdapter = true)
data class FavoriteDto(
    @Json(name = "file_path") val filePath: String,
    @Json(name = "file_name") val fileName: String,
    @Json(name = "is_directory") val isDirectory: Boolean,
    @Json(name = "size_bytes") val sizeBytes: Long = 0L
)

@JsonClass(generateAdapter = true)
data class BackupHistoryDto(
    val id: String,
    @Json(name = "backup_name") val backupName: String,
    @Json(name = "archive_format") val archiveFormat: String = "zip",
    @Json(name = "size_bytes") val sizeBytes: Long = 0L,
    @Json(name = "file_count") val fileCount: Int = 0,
    @Json(name = "s3_object_key") val s3ObjectKey: String = "",
    val status: String = "COMPLETED",
    @Json(name = "backup_type") val backupType: String = "MANUAL",
    val encrypted: Boolean = true,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "created_at_ms") val createdAtMs: Long? = null
)

@JsonClass(generateAdapter = true)
data class BackupListResponse(
    val backups: List<BackupHistoryDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AppSettingsDto(
    @Json(name = "dark_theme") val darkTheme: Boolean = true,
    @Json(name = "matrix_animation_enabled") val matrixAnimationEnabled: Boolean = true,
    @Json(name = "animation_speed") val animationSpeed: Float = 1.0f,
    @Json(name = "animation_brightness") val animationBrightness: Float = 0.85f,
    @Json(name = "auto_backup_frequency") val autoBackupFrequency: String = "OFF",
    @Json(name = "auto_sync_enabled") val autoSyncEnabled: Boolean = true
)
