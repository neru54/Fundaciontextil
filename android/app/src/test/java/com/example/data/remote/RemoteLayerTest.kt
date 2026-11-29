package com.example.data.remote

import com.example.data.remote.dto.IndicadorDto
import com.example.data.remote.dto.IndicadoresDto
import com.example.testutil.BASE_URL
import com.example.testutil.errorResponse
import com.example.testutil.partnerDto
import com.example.testutil.productDto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.google.gson.JsonSyntaxException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class RemoteLayerTest {

    // safeApiCall

    @Test
    fun `respuesta exitosa entrega el cuerpo`() = runTest {
        val result = safeApiCall { Response.success("hola") }
        assertEquals(ApiResult.Success("hola"), result)
    }

    @Test
    fun `respuesta 204 sin cuerpo es exito`() = runTest {
        val result = safeApiCall<Unit> { Response.success(204, null as Unit?) }
        assertTrue(result is ApiResult.Success)
    }

    @Test
    fun `error del backend trae mensaje y errores por campo`() = runTest {
        val result = safeApiCall<String> {
            errorResponse(409, """{"status":409,"message":"Correo duplicado","fieldErrors":{"email":"Ya existe"}}""")
        }
        assertEquals(ApiResult.Error("Correo duplicado", 409, mapOf("email" to "Ya existe")), result)
    }

    @Test
    fun `error sin JSON valido usa mensaje generico`() = runTest {
        val result = safeApiCall<String> { errorResponse(502, "Bad Gateway") } as ApiResult.Error
        assertEquals(502, result.status)
        assertEquals("Error del servidor (502)", result.message)
        assertTrue(result.fieldErrors.isEmpty())
    }

    @Test
    fun `sin conexion devuelve error con status 0`() = runTest {
        val result = safeApiCall<String> { throw IOException("Connection refused") } as ApiResult.Error
        assertEquals(0, result.status)
        assertEquals(CONNECTION_ERROR_MESSAGE, result.message)
    }

    // Mapeos

    @Test
    fun `prenda remota arma la URL completa de la foto`() {
        val entity = productDto(id = 7, partnerId = 3, imageUrl = "/api/productos/7/imagen").toEntity(BASE_URL)
        assertEquals("http://10.0.2.2:8080/api/productos/7/imagen", entity.imagePath)
        assertEquals(3L, entity.partnerId)
        // Sin createdAt del servidor (backend antiguo): el id mantiene el orden
        assertEquals(7L, entity.createdAt)
    }

    @Test
    fun `prenda remota usa la fecha de publicacion del servidor`() {
        val entity = productDto(id = 7).copy(createdAt = 1_795_184_479_117).toEntity(BASE_URL)
        assertEquals(1_795_184_479_117, entity.createdAt)
    }

    @Test
    fun `prenda remota sin foto`() {
        assertNull(productDto(imageUrl = null).toEntity(BASE_URL).imagePath)
    }

    @Test
    fun `socia remota guarda el codigo de socia del servidor`() {
        val entity = partnerDto(id = 4).toEntity()
        assertEquals(4L, entity.id)
        assertEquals("TC-001", entity.memberCode)
    }

    @Test
    fun `indicadores de mindicador se convierten a tasas`() {
        val dto = IndicadoresDto(
            fecha = "2026-11-17T23:00:00.000Z",
            dolar = IndicadorDto("dolar", "Dólar observado", "2026-11-17T03:00:00.000Z", 1000.0),
            euro = IndicadorDto("euro", "Euro", "2026-11-17T03:00:00.000Z", 1100.0),
            uf = IndicadorDto("uf", "UF", "2026-11-17T03:00:00.000Z", 40000.0)
        )
        val rates = dto.toDomain()!!
        assertEquals("17-11-2026", rates.date)
        assertEquals(40.0, rates.toUsd(40000), 0.001)
        assertEquals(10.0, rates.toEur(11000), 0.001)
        assertEquals(1.0, rates.toUf(40000), 0.001)
    }

    @Test
    fun `indicadores incompletos devuelven null`() {
        assertNull(IndicadoresDto(dolar = null).toDomain())
        val dolar = IndicadorDto("dolar", "Dólar", "2026-11-17", 1000.0)
        assertNull(IndicadoresDto(dolar = dolar, euro = null).toDomain())
        assertNull(IndicadoresDto(dolar = dolar, euro = dolar, uf = null).toDomain())
    }

    @Test
    fun `indicadores con campos ausentes o invalidos devuelven null sin lanzar excepcion`() {
        val ok = IndicadorDto("x", "x", "2026-11-17T03:00:00.000Z", 1000.0)
        // Sin fecha (antes: NullPointerException en fecha.take)
        assertNull(IndicadoresDto(dolar = IndicadorDto(valor = 900.0), euro = ok, uf = ok).toDomain())
        // Sin valor o valor 0 (antes: división por cero -> Infinity)
        assertNull(IndicadoresDto(dolar = IndicadorDto(fecha = "2026-11-17"), euro = ok, uf = ok).toDomain())
        assertNull(IndicadoresDto(dolar = ok, euro = ok.copy(valor = 0.0), uf = ok).toDomain())
        // Fecha con formato inesperado
        assertNull(IndicadoresDto(dolar = ok.copy(fecha = "ayer"), euro = ok, uf = ok).toDomain())
    }

    // safeApiCall ante respuestas inesperadas

    @Test
    fun `JSON con formato inesperado se convierte en error, no en crash`() = runTest {
        val result = safeApiCall<String> { throw JsonSyntaxException("Expected BEGIN_OBJECT but was STRING") }
            as ApiResult.Error
        assertEquals(UNEXPECTED_RESPONSE_MESSAGE, result.message)
        assertEquals(0, result.status)
    }

    /** Retrofit + Gson reales, con un servidor falso que responde 200 con [body]. */
    private fun mindicadorRespondiendo(body: String): MindicadorApi = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .callFactory { request -> FakeCall(request, body) }
        .build()
        .create(MindicadorApi::class.java)

    @Test
    fun `JSON valido pero con otra forma no cierra la app`() = runTest {
        // Gson lanza JsonSyntaxException (RuntimeException): antes escapaba de safeApiCall
        val api = mindicadorRespondiendo("""["se esperaba un objeto"]""")

        val result = safeApiCall { api.getIndicadores() } as ApiResult.Error

        assertEquals(UNEXPECTED_RESPONSE_MESSAGE, result.message)
    }

    @Test
    fun `HTML de un portal cautivo no se informa como falta de conexion`() = runTest {
        val api = mindicadorRespondiendo("<html><body>Inicia sesión en la red WiFi</body></html>")

        val result = safeApiCall { api.getIndicadores() } as ApiResult.Error

        assertEquals(UNEXPECTED_RESPONSE_MESSAGE, result.message)
    }

    @Test(expected = CancellationException::class)
    fun `la cancelacion de la corrutina no se convierte en error`() = runTest {
        safeApiCall<String> { throw CancellationException("pantalla cerrada") }
    }
}

/** Call de OkHttp que responde 200 con el cuerpo indicado, sin red. */
private class FakeCall(private val request: Request, private val body: String) : Call {
    private fun response() = okhttp3.Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .body(body.toResponseBody("text/html".toMediaType()))
        .build()

    override fun execute() = response()
    override fun enqueue(responseCallback: Callback) = responseCallback.onResponse(this, response())
    override fun request() = request
    override fun cancel() {}
    override fun isExecuted() = false
    override fun isCanceled() = false
    override fun timeout() = Timeout.NONE
    override fun clone(): Call = FakeCall(request, body)
}
