package com.example.domain.model

/** Modelos de dominio, independientes de Room y Android. */

data class Product(
    val id: Long = 0,
    val title: String,
    val price: Int,
    val category: String,
    val partnerName: String,
    val partnerComuna: String,
    val ecoTag: String,
    val kgSaved: Double,
    val litersWater: Int,
    val description: String,
    val fabricOrigin: String,
    val colorHex: Long = 0xFF00A896,
    /** Ruta local o URL de la foto (servida por catalogo-service). */
    val imagePath: String? = null,
    /** Id de la socia en usuarios-service. */
    val partnerId: Long = 0
)

/** Datos que se envían a catalogo-service al publicar o editar. */
data class ProductDraft(
    val title: String,
    val price: Int,
    val category: String,
    val partnerId: Long,
    val ecoTag: String,
    val description: String,
    /** null = el servidor usa su valor por defecto. Al editar se envían los actuales. */
    val kgSaved: Double? = null,
    val litersWater: Int? = null,
    val fabricOrigin: String? = null,
    val colorHex: Long? = null
)

data class Announcement(
    val id: Long,
    val title: String,
    val date: String,
    val location: String,
    val category: String,
    val description: String,
    val requirements: String,
    val availableSpots: Int,
    val isExclusiveSocias: Boolean = true,
    val applied: Boolean = false
)

data class Chat(
    val id: Long = 0,
    val clientName: String,
    val clientEmail: String,
    val lastMessage: String,
    val time: String,
    val productTitle: String,
    val unreadCount: Int = 0
)

data class ChatMessage(
    val id: Long = 0,
    val chatId: Long = 0,
    val sender: String,
    val isClient: Boolean,
    val text: String,
    val time: String
)

data class CartLine(
    val cartId: Long,
    val productId: Long,
    val title: String,
    val price: Int,
    val partnerName: String
)

data class Partner(
    val id: Long,
    val name: String,
    val rut: String,
    val email: String,
    val phone: String,
    val comuna: String,
    val workshopName: String,
    /**
     * Código de socia que asigna usuarios-service (ej: TC-001). Antes la app lo calculaba con la misma
     * fórmula que el servidor; ahora usa el del servidor. null si aún no se ha sincronizado.
     */
    val memberCode: String? = null
) {
    /** "Valentina Silva" -> "VS" */
    val initials: String
        get() = name.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }
}

data class NewPartner(
    val name: String,
    val rut: String,
    val email: String,
    val phone: String,
    val comuna: String,
    val workshopName: String,
    val password: String
)

data class ShippingInfo(
    val fullName: String,
    val address: String,
    val comuna: String,
    val phone: String
)

/** Socia de demostración para probar el login. */
object DemoSocia {
    const val NAME = "Valentina Silva"
    const val RUT = "11111111-1"
    const val EMAIL = "valentina@textilcircular.cl"
    const val PHONE = "+56912345678"
    const val COMUNA = "Conchalí"
    const val WORKSHOP = "Taller Manos del Telar"
    const val PASSWORD = "telar2026"
}

/** Valores en pesos chilenos de mindicador.cl (API externa). */
data class ExchangeRates(
    val dolar: Double,
    val euro: Double,
    val uf: Double,
    /** Fecha del valor, formato "dd-MM-yyyy". */
    val date: String
) {
    fun toUsd(clp: Int): Double = clp / dolar
    fun toEur(clp: Int): Double = clp / euro
    fun toUf(clp: Int): Double = clp / uf
}

/**
 * Copia local de las categorías (la app las necesita sin conexión para filtros y formularios).
 * La fuente es Categoria.VALORES en catalogo-service, que valida al publicar; si se agrega una allá,
 * hay que agregarla aquí también (también está disponible en GET /api/productos/categorias).
 */
object ProductCategories {
    const val ALL = "Todas"
    val values = listOf("Chaquetas", "Bolsos", "Accesorios", "Decoración", "Retazos")
    val withAll = listOf(ALL) + values
}
