package com.example.data.remote

import com.example.data.local.EncryptedTokenStore
import com.example.data.local.SettingsDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class ApiClient(
    private val tokenStore: EncryptedTokenStore
) {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Volatile
    private var currentBaseUrl: String = ""

    @Volatile
    private var cachedService: MatrixApiService? = null

    private val authInterceptor = Interceptor { chain ->
        val session = runBlocking { tokenStore.currentSession() }
        val original = chain.request()
        val builder = original.newBuilder()
            .header("Accept", "application/json")
        if (session.accessToken.isNotBlank() && original.header("Authorization") == null) {
            builder.header("Authorization", "Bearer ${session.accessToken}")
        }
        chain.proceed(builder.build())
    }

    private val tokenAuthenticator = object : Authenticator {
        override fun authenticate(route: Route?, response: Response): Request? {
            if (responseCount(response) >= 2) return null
            if (response.request.url.encodedPath.contains("/api/auth/refresh")) return null

            val session = runBlocking { tokenStore.currentSession() }
            if (session.refreshToken.isBlank()) return null

            val service = getService(currentBaseUrl)
            val refreshed = runBlocking {
                runCatching { service.refresh(RefreshRequest(session.refreshToken)) }.getOrNull()
            }

            val body = refreshed?.body()
            if (refreshed?.isSuccessful == true && body?.accessToken != null) {
                runBlocking {
                    tokenStore.saveSession(
                        session.copy(
                            accessToken = body.accessToken,
                            refreshToken = body.refreshToken ?: session.refreshToken,
                            expiresAtMs = System.currentTimeMillis() + ((body.expiresInSeconds ?: 900L) * 1000L)
                        )
                    )
                }
                return response.request.newBuilder()
                    .header("Authorization", "Bearer ${body.accessToken}")
                    .build()
            }
            return null
        }

        private fun responseCount(response: Response): Int {
            var res: Response? = response
            var count = 1
            while (res?.priorResponse != null) {
                count++
                res = res.priorResponse
            }
            return count
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .authenticator(tokenAuthenticator)
            .addInterceptor(logging)
            .build()
    }

    @Synchronized
    fun getService(baseUrl: String): MatrixApiService {
        val normalized = SettingsDataStore.normalizeBaseUrl(baseUrl)
        val existing = cachedService
        if (existing != null && currentBaseUrl == normalized) {
            return existing
        }
        val retrofit = Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        val created = retrofit.create(MatrixApiService::class.java)
        currentBaseUrl = normalized
        cachedService = created
        return created
    }

    fun parseError(errorBody: String?): String {
        if (errorBody.isNullOrBlank()) return "Server request failed"
        return runCatching {
            val adapter = moshi.adapter(ApiErrorResponse::class.java)
            val parsed = adapter.fromJson(errorBody)
            parsed?.error ?: parsed?.message ?: "Request rejected by server"
        }.getOrDefault("Request rejected by server")
    }
}
