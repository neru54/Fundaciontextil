package com.example.data.remote

import com.example.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/** Instancias de Retrofit: una para el API Gateway propio y otra para la API externa. */
object ApiClient {

    /** Token de la socia con sesión iniciada; lo usa AuthInterceptor. */
    val session = SessionTokenHolder()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(session, BuildConfig.API_BASE_URL.toHttpUrl().host))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
                    else HttpLoggingInterceptor.Level.NONE
                }
            )
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(httpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val gateway: Retrofit by lazy { retrofit(BuildConfig.API_BASE_URL) }

    val usuariosApi: UsuariosApi by lazy { gateway.create(UsuariosApi::class.java) }

    val catalogoApi: CatalogoApi by lazy { gateway.create(CatalogoApi::class.java) }

    val mindicadorApi: MindicadorApi by lazy {
        retrofit(BuildConfig.MINDICADOR_BASE_URL).create(MindicadorApi::class.java)
    }
}
