package com.example.data.repository

import com.example.data.local.SessionDataStore
import com.example.data.local.dao.AnnouncementDao
import com.example.data.local.dao.CartDao
import com.example.data.local.dao.ChatDao
import com.example.data.local.dao.OrderDao
import com.example.data.local.dao.PartnerDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.entity.CartItemEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.OrderEntity
import com.example.data.local.toDomain
import com.example.data.remote.ApiResult
import com.example.data.remote.CatalogoApi
import com.example.data.remote.MindicadorApi
import com.example.data.remote.SessionTokenHolder
import com.example.data.remote.UsuariosApi
import com.example.data.remote.dto.LoginRequest
import com.example.data.remote.dto.PartnerDto
import com.example.data.remote.dto.ProductDto
import com.example.data.remote.dto.ProductRequest
import com.example.data.remote.dto.RegisterRequest
import com.example.data.remote.safeApiCall
import com.example.data.remote.toDomain
import com.example.data.remote.toEntity
import com.example.domain.model.Announcement
import com.example.domain.model.CartLine
import com.example.domain.model.Chat
import com.example.domain.model.ChatMessage
import com.example.domain.model.ExchangeRates
import com.example.domain.model.NewPartner
import com.example.domain.model.Partner
import com.example.domain.model.Product
import com.example.domain.model.ProductDraft
import com.example.domain.model.ShippingInfo
import com.example.domain.validation.ValidationRules
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Repositorios: único acceso a los datos desde los ViewModels. */

/**
 * Catálogo: catalogo-service es la fuente de verdad y Room guarda una copia
 * para que las pantallas observen los datos y el carrito mantenga su relación.
 */
class ProductRepository(
    private val dao: ProductDao,
    private val api: CatalogoApi,
    private val baseUrl: String
) {

    val products: Flow<List<Product>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    fun product(id: Long): Flow<Product?> =
        dao.observeById(id).map { it?.toDomain() }

    fun productsByPartner(partnerId: Long): Flow<List<Product>> =
        dao.observeByPartnerId(partnerId).map { list -> list.map { it.toDomain() } }

    /** Descarga el catálogo y reemplaza la copia local. */
    suspend fun refresh(): ApiResult<Unit> =
        when (val result = safeApiCall { api.getProducts() }) {
            is ApiResult.Success -> {
                dao.replaceAll(result.data.map { it.toEntity(baseUrl) })
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
        }

    /** Crea la prenda y luego sube la foto (si hay). */
    suspend fun publish(draft: ProductDraft, photo: File?): SaveResult =
        when (val created = safeApiCall { api.createProduct(draft.toRequest()) }) {
            is ApiResult.Success -> saveAndUploadPhoto(created.data, photo)
            is ApiResult.Error -> SaveResult.Failed(created)
        }

    /** Actualiza los datos; la foto solo se reemplaza si se eligió una nueva. */
    suspend fun update(id: Long, draft: ProductDraft, photo: File?): SaveResult =
        when (val updated = safeApiCall { api.updateProduct(id, draft.toRequest()) }) {
            is ApiResult.Success -> saveAndUploadPhoto(updated.data, photo)
            is ApiResult.Error -> SaveResult.Failed(updated)
        }

    suspend fun delete(id: Long): ApiResult<Unit> {
        val result = safeApiCall { api.deleteProduct(id) }
        // 404: ya no existe en el servidor, también se quita de la copia local
        if (result is ApiResult.Success || (result is ApiResult.Error && result.status == 404)) {
            dao.deleteById(id)
            return ApiResult.Success(Unit)
        }
        return result
    }

    private suspend fun saveAndUploadPhoto(dto: ProductDto, photo: File?): SaveResult {
        val entity = dto.toEntity(baseUrl)
        dao.upsert(entity)
        if (photo == null) return SaveResult.Saved(entity.toDomain())

        val part = MultipartBody.Part.createFormData(
            "imagen", photo.name, photo.asRequestBody("image/jpeg".toMediaType())
        )
        return when (val uploaded = safeApiCall { api.uploadImage(dto.id, part) }) {
            is ApiResult.Success -> {
                val withPhoto = uploaded.data.toEntity(baseUrl)
                dao.upsert(withPhoto)
                SaveResult.Saved(withPhoto.toDomain())
            }
            // La prenda YA existe en el servidor: se devuelve para que un reintento la edite
            is ApiResult.Error -> SaveResult.SavedWithoutPhoto(
                product = entity.toDomain(),
                message = "La prenda se guardó, pero no se pudo subir la foto: " + uploaded.message
            )
        }
    }
}

/**
 * Resultado de publicar o editar. Publicar necesita dos llamadas (datos + foto), así que
 * existe un caso intermedio: los datos quedaron guardados en el servidor y la foto no.
 */
sealed interface SaveResult {
    data class Saved(val product: Product) : SaveResult
    data class SavedWithoutPhoto(val product: Product, val message: String) : SaveResult
    data class Failed(val error: ApiResult.Error) : SaveResult
}

private fun ProductDraft.toRequest() = ProductRequest(
    title = title.trim(),
    price = price,
    category = category,
    partnerId = partnerId,
    ecoTag = ecoTag.trim(),
    description = description.trim().ifBlank { null },
    kgSaved = kgSaved,
    litersWater = litersWater,
    fabricOrigin = fabricOrigin,
    colorHex = colorHex
)

/**
 * API externa mindicador.cl: valor del dólar, euro y UF.
 * Se guarda en memoria por [ttlMillis] (1 hora): antes duraba lo que el proceso, así que con la app
 * abierta de un día para otro se seguía mostrando el dólar del día anterior.
 */
class ExchangeRateRepository(
    private val api: MindicadorApi,
    private val ttlMillis: Long = 60 * 60 * 1000L,
    private val now: () -> Long = System::currentTimeMillis
) {

    private var cached: ExchangeRates? = null
    private var cachedAt = 0L

    suspend fun getRates(): ApiResult<ExchangeRates> {
        cached?.takeIf { now() - cachedAt < ttlMillis }?.let { return ApiResult.Success(it) }
        return when (val result = safeApiCall { api.getIndicadores() }) {
            is ApiResult.Success -> {
                val rates = result.data.toDomain()
                    ?: return ApiResult.Error("mindicador.cl no devolvió los indicadores esperados")
                cached = rates
                cachedAt = now()
                ApiResult.Success(rates)
            }
            is ApiResult.Error -> ApiResult.Error(
                "No se pudo obtener el valor del dólar desde mindicador.cl", result.status
            )
        }
    }
}

class CartRepository(private val dao: CartDao) {

    val lines: Flow<List<CartLine>> =
        dao.observeLines().map { list -> list.map { it.toDomain() } }

    val count: Flow<Int> = lines.map { it.size }

    /** Ids de las prendas que ya están en el carrito (para mostrar "En el carrito"). */
    val productIds: Flow<Set<Long>> = lines.map { list -> list.map { it.productId }.toSet() }

    /** false si la prenda ya estaba: cada prenda es única, no se agrega dos veces. */
    suspend fun add(productId: Long): Boolean =
        dao.insert(CartItemEntity(productId = productId)) != -1L

    suspend fun remove(cartId: Long) = dao.deleteById(cartId)

}

class AnnouncementRepository(private val dao: AnnouncementDao) {

    val announcements: Flow<List<Announcement>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    /** false si ya postuló o no hay cupos. */
    suspend fun applyTo(announcementId: Long, motivation: String): Boolean =
        dao.markApplied(announcementId, motivation.trim()) > 0
}

class ChatRepository(private val dao: ChatDao) {

    val chats: Flow<List<Chat>> =
        dao.observeChats().map { list -> list.map { it.toDomain() } }

    val totalUnread: Flow<Int> = dao.observeTotalUnread()

    fun messages(chatId: Long): Flow<List<ChatMessage>> =
        dao.observeMessages(chatId).map { list -> list.map { it.toDomain() } }

    suspend fun sendReply(chatId: Long, sender: String, text: String) {
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        dao.sendMessage(
            MessageEntity(
                chatId = chatId,
                sender = sender,
                isClient = false,
                text = text,
                time = time
            )
        )
    }

    suspend fun markAsRead(chatId: Long) = dao.markAsRead(chatId)

    suspend fun receiveClientMessage(chatId: Long, text: String): Chat? {
        val chat = dao.findById(chatId) ?: return null
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        dao.receiveMessage(
            MessageEntity(chatId = chatId, sender = chat.clientName, isClient = true, text = text, time = time)
        )
        return chat.toDomain()
    }

    /** Si no hay chat de la prenda, devuelve el primero. */
    suspend fun findChatIdForProduct(productTitle: String): Long? =
        dao.findIdByProductTitle(productTitle) ?: dao.firstId()
}

sealed interface RegisterResult {
    data class Success(val partnerId: Long) : RegisterResult
    data object EmailAlreadyUsed : RegisterResult
    data object RutAlreadyUsed : RegisterResult
    /** El backend rechazó campos (400); clave = nombre del campo. */
    data class InvalidFields(val fieldErrors: Map<String, String>) : RegisterResult
    data class Error(val message: String) : RegisterResult
}

sealed interface LoginResult {
    data object Success : LoginResult
    data object InvalidCredentials : LoginResult
    data class Error(val message: String) : LoginResult
}

/**
 * Registro y login contra usuarios-service. La sesión (id + token JWT) queda en DataStore,
 * y el token además en memoria ([SessionTokenHolder]) para que OkHttp lo envíe en cada petición.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepository(
    private val partnerDao: PartnerDao,
    private val session: SessionDataStore,
    private val api: UsuariosApi,
    private val tokenHolder: SessionTokenHolder = SessionTokenHolder()
) {
    val currentPartner: Flow<Partner?> = session.loggedPartnerId.flatMapLatest { id ->
        if (id == null) flowOf(null)
        else partnerDao.observeById(id).map { it?.toDomain() }
    }

    suspend fun register(input: NewPartner): RegisterResult {
        val request = RegisterRequest(
            name = input.name.trim(),
            rut = ValidationRules.normalizeRut(input.rut),
            email = input.email.trim().lowercase(),
            phone = input.phone.replace(" ", "").replace("-", ""),
            comuna = input.comuna.trim(),
            workshopName = input.workshopName.trim(),
            password = input.password
        )
        return when (val result = safeApiCall { api.register(request) }) {
            is ApiResult.Success ->
                if (startSession(result.data)) RegisterResult.Success(result.data.id)
                else RegisterResult.Error(MISSING_TOKEN_MESSAGE)
            is ApiResult.Error -> when {
                result.status == 409 && "rut" in result.fieldErrors -> RegisterResult.RutAlreadyUsed
                result.status == 409 -> RegisterResult.EmailAlreadyUsed
                result.status == 400 && result.fieldErrors.isNotEmpty() ->
                    RegisterResult.InvalidFields(result.fieldErrors)
                else -> RegisterResult.Error(result.message)
            }
        }
    }

    suspend fun login(email: String, password: String): LoginResult {
        val request = LoginRequest(email = email.trim().lowercase(), password = password)
        return when (val result = safeApiCall { api.login(request) }) {
            is ApiResult.Success ->
                if (startSession(result.data)) LoginResult.Success
                else LoginResult.Error(MISSING_TOKEN_MESSAGE)
            is ApiResult.Error ->
                if (result.status == 401) LoginResult.InvalidCredentials
                else LoginResult.Error(result.message)
        }
    }

    suspend fun logout() {
        tokenHolder.token = null
        session.clear()
    }

    /**
     * Al abrir la app: carga el token guardado y lo valida contra usuarios-service.
     *  - 200: sesión vigente; se actualizan los datos de la socia (pudo editarlos en otro equipo).
     *  - 401/403/404: token vencido o cuenta eliminada: se cierra la sesión local.
     *  - Sin conexión o error del servidor: se mantiene la sesión (la app funciona sin red).
     */
    suspend fun restoreSession() {
        val token = session.token.first() ?: return
        val partnerId = session.loggedPartnerId.first() ?: return
        tokenHolder.token = token
        when (val result = safeApiCall { api.getPartner(partnerId) }) {
            is ApiResult.Success -> partnerDao.cache(result.data.toEntity())
            is ApiResult.Error -> if (result.status in SESSION_INVALID_CODES) logout()
        }
    }

    /** false si el servidor no entregó token: sin él no se puede publicar ni editar. */
    private suspend fun startSession(partner: PartnerDto): Boolean {
        val token = partner.token?.takeIf { it.isNotBlank() } ?: return false
        partnerDao.cache(partner.toEntity())
        session.saveSession(partner.id, token)
        tokenHolder.token = token
        return true
    }

    private companion object {
        const val MISSING_TOKEN_MESSAGE = "El servidor no entregó la sesión. Intenta nuevamente."
        val SESSION_INVALID_CODES = setOf(401, 403, 404)
    }
}

class OrderRepository(private val orderDao: OrderDao) {

    suspend fun placeOrder(shipping: ShippingInfo, lines: List<CartLine>): Long =
        orderDao.placeOrder(
            OrderEntity(
                buyerName = shipping.fullName.trim(),
                address = shipping.address.trim(),
                comuna = shipping.comuna.trim(),
                phone = shipping.phone.replace(" ", "").replace("-", ""),
                total = lines.sumOf { it.price },
                itemCount = lines.size
            )
        )
}
