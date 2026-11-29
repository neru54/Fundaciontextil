package com.example.data.remote

import com.example.data.remote.dto.ApiErrorDto
import com.google.gson.Gson
import com.google.gson.stream.MalformedJsonException
import retrofit2.Response
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Resultado de una llamada HTTP, sin excepciones hacia los ViewModels. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    /**
     * status = 0 si no hubo respuesta (servidor apagado o sin red).
     * fieldErrors = errores por campo que envía el backend (ej: "email" -> "Ya existe...").
     */
    data class Error(
        val message: String,
        val status: Int = 0,
        val fieldErrors: Map<String, String> = emptyMap()
    ) : ApiResult<Nothing>
}

const val CONNECTION_ERROR_MESSAGE =
    "No se pudo conectar con el servidor. Verifica que los microservicios y el API Gateway estén encendidos."

const val UNEXPECTED_RESPONSE_MESSAGE =
    "El servidor respondió con datos inesperados. Intenta nuevamente en unos minutos."

private val gson = Gson()

/**
 * Ejecuta la llamada y convierte la respuesta (o el fallo) en ApiResult.
 * Nunca deja escapar excepciones hacia el ViewModel, salvo la cancelación de la corrutina.
 */
suspend fun <T> safeApiCall(call: suspend () -> Response<T>): ApiResult<T> =
    try {
        val response = call()
        val body = response.body()
        when {
            response.isSuccessful && body != null -> ApiResult.Success(body)
            // 204 sin cuerpo (ej: DELETE)
            response.isSuccessful -> {
                @Suppress("UNCHECKED_CAST")
                ApiResult.Success(Unit as T)
            }
            else -> parseError(response.code(), response.errorBody()?.string())
        }
    } catch (e: CancellationException) {
        // La pantalla se cerró: la cancelación debe propagarse, no convertirse en error
        throw e
    } catch (e: MalformedJsonException) {
        // Es IOException, pero no es un problema de red: llegó algo que no es JSON (ej: HTML)
        ApiResult.Error(UNEXPECTED_RESPONSE_MESSAGE)
    } catch (e: IOException) {
        ApiResult.Error(CONNECTION_ERROR_MESSAGE)
    } catch (e: RuntimeException) {
        // JSON mal formado (JsonSyntaxException), HTML de un proxy, cuerpo con otro formato, etc.
        ApiResult.Error(UNEXPECTED_RESPONSE_MESSAGE)
    }

internal fun parseError(status: Int, rawBody: String?): ApiResult.Error {
    val error = runCatching { gson.fromJson(rawBody, ApiErrorDto::class.java) }.getOrNull()
    return ApiResult.Error(
        message = error?.message ?: "Error del servidor ($status)",
        status = status,
        fieldErrors = error?.fieldErrors.orEmpty()
    )
}
