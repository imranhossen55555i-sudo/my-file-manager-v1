package com.example.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface MatrixApiService {

    @GET("health")
    suspend fun health(): Response<HealthResponse>

    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("api/auth/logout")
    suspend fun logout(@Body request: LogoutRequest): Response<MessageResponse>

    @POST("api/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): Response<AuthResponse>

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<MessageResponse>

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<MessageResponse>

    @GET("api/auth/profile")
    suspend fun getProfile(): Response<UserDto>

    @POST("api/auth/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): Response<MessageResponse>

    @POST("api/files/metadata/sync")
    suspend fun syncFileMetadata(@Body request: FileMetadataSyncRequest): Response<MessageResponse>

    @GET("api/files/metadata")
    suspend fun listFileMetadata(): Response<List<FileMetadataDto>>

    @DELETE("api/files/metadata")
    suspend fun deleteFileMetadata(@Query("file_path") filePath: String): Response<MessageResponse>

    @GET("api/favorites")
    suspend fun getFavorites(): Response<List<FavoriteDto>>

    @POST("api/favorites")
    suspend fun addFavorite(@Body favorite: FavoriteDto): Response<MessageResponse>

    @DELETE("api/favorites")
    suspend fun removeFavorite(@Query("file_path") filePath: String): Response<MessageResponse>

    @Multipart
    @POST("api/backup/upload")
    suspend fun uploadBackup(
        @Part file: MultipartBody.Part,
        @Part("backup_name") backupName: RequestBody,
        @Part("archive_format") archiveFormat: RequestBody,
        @Part("file_count") fileCount: RequestBody,
        @Part("backup_type") backupType: RequestBody,
        @Part("encrypted") encrypted: RequestBody
    ): Response<BackupHistoryDto>

    @GET("api/backup/history")
    suspend fun getBackupHistory(): Response<BackupListResponse>

    @Streaming
    @GET("api/backup/download/{backupId}")
    suspend fun downloadBackup(@Path("backupId") backupId: String): Response<ResponseBody>

    @DELETE("api/backup/{backupId}")
    suspend fun deleteBackup(@Path("backupId") backupId: String): Response<MessageResponse>

    @GET("api/settings")
    suspend fun getSettings(): Response<AppSettingsDto>

    @PUT("api/settings")
    suspend fun updateSettings(@Body settings: AppSettingsDto): Response<AppSettingsDto>
}
