package com.example.data.remote

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthInterceptorTest {

    private val session = SessionTokenHolder()
    private val interceptor = AuthInterceptor(session, gatewayHost = "44.199.152.90")
    private var expired = false

    init {
        session.onExpired = { expired = true }
    }

    /** Ejecuta el interceptor sobre [url]; devuelve la petición que realmente salió. */
    private fun send(url: String, responseCode: Int = 200): Request {
        val sent = slot<Request>()
        val chain = mockk<Interceptor.Chain> {
            every { request() } returns Request.Builder().url(url).build()
            every { proceed(capture(sent)) } answers {
                Response.Builder()
                    .request(sent.captured)
                    .protocol(Protocol.HTTP_1_1)
                    .code(responseCode)
                    .message("")
                    .build()
            }
        }
        interceptor.intercept(chain)
        return sent.captured
    }

    @Test
    fun `con sesion agrega el token a las peticiones al gateway`() {
        session.token = "abc"

        val sent = send("http://44.199.152.90:8080/api/productos")

        assertEquals("Bearer abc", sent.header("Authorization"))
    }

    @Test
    fun `nunca envia el token a APIs externas`() {
        session.token = "abc"

        val sent = send("https://mindicador.cl/api")

        assertNull(sent.header("Authorization"))
    }

    @Test
    fun `sin sesion no agrega header`() {
        val sent = send("http://44.199.152.90:8080/api/productos")

        assertNull(sent.header("Authorization"))
    }

    @Test
    fun `un 401 con token avisa que la sesion expiro`() {
        session.token = "vencido"

        send("http://44.199.152.90:8080/api/productos", responseCode = 401)

        assertTrue(expired)
    }

    @Test
    fun `un 401 del login es credencial incorrecta, no sesion expirada`() {
        session.token = "abc"

        send("http://44.199.152.90:8080/api/usuarios/login", responseCode = 401)

        assertFalse(expired)
    }

    @Test
    fun `un 403 no cierra la sesion`() {
        session.token = "abc"

        send("http://44.199.152.90:8080/api/productos/5", responseCode = 403)

        assertFalse(expired)
    }
}
