package com.parentalcontrol.di

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.parentalcontrol.data.AppPreferences
import com.parentalcontrol.data.api.ParentalControlApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val CONNECT_TIMEOUT_SECONDS = 15L
    private const val READ_TIMEOUT_SECONDS = 30L
    private const val WRITE_TIMEOUT_SECONDS = 60L   // larger for screenshot multipart

    // ── Gson ──────────────────────────────────────────────────────────────────

    @Provides
    @Singleton
    fun provideGson(): Gson = GsonBuilder()
        .setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
        .serializeNulls()
        .create()

    // ── OkHttp ────────────────────────────────────────────────────────────────

    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

    /**
     * [DeviceAuthInterceptor] is a @Singleton class injected by Hilt automatically.
     * It attaches X-Device-Id and X-Device-Secret headers to every request.
     */
    @Provides
    @Singleton
    fun provideOkHttpClient(
        authInterceptor: DeviceAuthInterceptor,
        loggingInterceptor: HttpLoggingInterceptor
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        // Auth first so the log shows the injected headers
        .addInterceptor(authInterceptor)
        .addInterceptor(loggingInterceptor)
        .build()

    // ── Retrofit ──────────────────────────────────────────────────────────────

    /**
     * Base URL is read once at startup from DataStore (synchronous bridge is
     * acceptable here — this runs during Hilt's singleton graph construction,
     * which always happens off the main thread via WorkManager / first injection).
     *
     * If [serverUrl] is not yet configured the default "http://192.168.110.5:3000/"
     * is used, so the app won't crash — requests will simply fail until the
     * user configures the server address.
     */
    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        gson: Gson,
        appPreferences: AppPreferences
    ): Retrofit {
        val baseUrl = runBlocking {
            appPreferences.serverUrl.first().trimEnd('/') + "/"
        }
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    // ── API Services ──────────────────────────────────────────────────────────

    /** Unified API interface replacing the previous per-feature service files. */
    @Provides
    @Singleton
    fun provideParentalControlApi(retrofit: Retrofit): ParentalControlApi =
        retrofit.create(ParentalControlApi::class.java)
}
