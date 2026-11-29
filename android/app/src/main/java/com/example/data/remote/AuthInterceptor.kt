package com.example.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Token de sesión en memoria, para que OkHttp lo lea sin tocar DataStore en cada petición.
 * AuthRepository lo llena al iniciar sesión (y al abrir la app) y lo borra al cerrar sesión.
 */
class SessionTokenHolder {
    @Volatile
    var token: String? = null

    /** Se llama cuando el backend rechaza el token (401): expiró o es inválido. */
    @Volatile
    var onExpired: (() -> Unit)? = null
}

/**
 * Agrega "Authorization: Bearer <token>" SOLO a las peticiones hacia el API Gateway propio
 * (nunca a APIs externas como mindicador.cl). Si el backend responde 401 a una petición que
 * llevaba token, avisa para cerrar la sesión local.
 */
class AuthInterceptor(
    private val session: SessionTokenHolder,
    private val gatewayHost: String
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = session.token
        if (token == null || request.url.host != gatewayHost) return chain.proceed(request)

        val response = chain.proceed(
            request.newBuilder().header("Authorization", "Bearer $token").build()
        )
        // En login/registro un 401 significa credenciales incorrectas, no sesión vencida
        val isAuthEndpoint = request.url.encodedPath.let { it.endsWith("/login") || it.endsWith("/registro") }
        if (response.code == 401 && !isAuthEndpoint) session.onExpired?.invoke()
        return response
    }
}
