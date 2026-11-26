package com.escaque.api

import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    /** Crea el cliente Retrofit que añade el token a cada petición y avisa si el servidor responde 401. */
    fun create(
        baseUrl: String,
        token: () -> String?,
        onUnauthorized: () -> Unit = {},
        log: Boolean = false,
    ): EscaqueApi {
        val auth = Interceptor { chain ->
            val request = token()?.let { chain.request().newBuilder().header("Authorization", "Bearer $it").build() }
                ?: chain.request()
            chain.proceed(request).also { if (it.code == 401 && request.header("Authorization") != null) onUnauthorized() }
        }
        val http = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(auth)
            .apply {
                if (log) addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
            }
            .build()
        return Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
            .client(http)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(EscaqueApi::class.java)
    }
}
