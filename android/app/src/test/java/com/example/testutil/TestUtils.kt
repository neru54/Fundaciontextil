package com.example.testutil

import com.example.data.local.entity.ProductEntity
import com.example.data.remote.dto.PartnerDto
import com.example.data.remote.dto.ProductDto
import com.example.domain.model.Partner
import com.example.domain.model.Product
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import retrofit2.Response

/** Reemplaza Dispatchers.Main (usado por viewModelScope) durante cada test. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

/** Respuesta HTTP de error con el JSON que devuelve el ManejadorGlobal del backend. */
fun <T> errorResponse(status: Int, json: String): Response<T> =
    Response.error(status, json.toResponseBody("application/json".toMediaType()))

const val BASE_URL = "http://10.0.2.2:8080/"

fun productDto(
    id: Long = 1,
    partnerId: Long = 1,
    imageUrl: String? = null
) = ProductDto(
    id = id,
    title = "Chaqueta Denim",
    price = 38990,
    category = "Chaquetas",
    partnerId = partnerId,
    partnerName = "Valentina Silva",
    partnerComuna = "Conchalí",
    ecoTag = "Jeans Recuperado",
    kgSaved = 1.2,
    litersWater = 14000,
    description = "Chaqueta única de mezclilla rescatada",
    fabricOrigin = "Fardos de mezclilla",
    colorHex = 0xFF1B4965,
    imageUrl = imageUrl
)

fun productEntity(id: Long = 1, partnerId: Long = 1) = ProductEntity(
    id = id,
    title = "Chaqueta Denim",
    price = 38990,
    category = "Chaquetas",
    partnerName = "Valentina Silva",
    partnerComuna = "Conchalí",
    ecoTag = "Jeans Recuperado",
    kgSaved = 1.2,
    litersWater = 14000,
    description = "Chaqueta única de mezclilla rescatada",
    fabricOrigin = "Fardos de mezclilla",
    colorHex = 0xFF1B4965,
    imagePath = null,
    createdAt = id,
    partnerId = partnerId
)

fun product(
    id: Long = 1,
    title: String = "Chaqueta Denim",
    category: String = "Chaquetas",
    partnerName: String = "Valentina Silva",
    partnerComuna: String = "Conchalí",
    ecoTag: String = "Jeans Recuperado",
    price: Int = 38990,
    imagePath: String? = null
) = Product(
    id = id,
    title = title,
    price = price,
    category = category,
    partnerName = partnerName,
    partnerComuna = partnerComuna,
    ecoTag = ecoTag,
    kgSaved = 1.2,
    litersWater = 14000,
    description = "Chaqueta única de mezclilla rescatada",
    fabricOrigin = "Fardos de mezclilla",
    colorHex = 0xFF1B4965,
    imagePath = imagePath,
    partnerId = 1
)

fun partnerDto(id: Long = 1, token: String? = "token-de-prueba") = PartnerDto(
    id = id,
    name = "Valentina Silva",
    rut = "11111111-1",
    email = "valentina@textilcircular.cl",
    phone = "+56912345678",
    comuna = "Conchalí",
    workshopName = "Taller Manos del Telar",
    memberCode = "TC-001",
    token = token
)

fun partner(id: Long = 1) = Partner(
    id = id,
    name = "Valentina Silva",
    rut = "11111111-1",
    email = "valentina@textilcircular.cl",
    phone = "+56912345678",
    comuna = "Conchalí",
    workshopName = "Taller Manos del Telar"
)

/**
 * Recoge en una lista los eventos de un Flow (ej. viewModel.events) durante el test,
 * igual que lo haría la pantalla con LaunchedEffect.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> kotlinx.coroutines.test.TestScope.collectEvents(flow: kotlinx.coroutines.flow.Flow<T>): List<T> {
    val events = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { events += it } }
    return events
}
