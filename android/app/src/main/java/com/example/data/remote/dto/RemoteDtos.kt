package com.example.data.remote.dto

/** JSON de los microservicios (usuarios-service y catalogo-service, vía API Gateway). */

data class PartnerDto(
    val id: Long,
    val name: String,
    val rut: String,
    val email: String,
    val phone: String,
    val comuna: String,
    val workshopName: String,
    val memberCode: String? = null,
    /** JWT de sesión: solo viene en las respuestas de login y registro. */
    val token: String? = null
)

data class RegisterRequest(
    val name: String,
    val rut: String,
    val email: String,
    val phone: String,
    val comuna: String,
    val workshopName: String,
    val password: String
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class ProductDto(
    val id: Long,
    val title: String,
    val price: Int,
    val category: String,
    val partnerId: Long,
    val partnerName: String,
    val partnerComuna: String,
    val ecoTag: String,
    val kgSaved: Double,
    val litersWater: Int,
    val description: String,
    val fabricOrigin: String,
    val colorHex: Long,
    /** Ruta relativa ("/api/productos/7/imagen?v=...") o null. */
    val imageUrl: String? = null,
    /** Fecha de publicación en epoch ms. null si el backend es anterior a este campo. */
    val createdAt: Long? = null
)

data class ProductRequest(
    val title: String,
    val price: Int,
    val category: String,
    val partnerId: Long,
    val ecoTag: String,
    val description: String?,
    val kgSaved: Double? = null,
    val litersWater: Int? = null,
    val fabricOrigin: String? = null,
    val colorHex: Long? = null
)

/** Formato de error común de ambos microservicios (ManejadorGlobal). */
data class ApiErrorDto(
    val status: Int = 0,
    val message: String? = null,
    val fieldErrors: Map<String, String>? = null
)

/** Respuesta de https://mindicador.cl/api (solo los indicadores que usa la app). */
data class IndicadoresDto(
    val fecha: String? = null,
    val dolar: IndicadorDto? = null,
    val euro: IndicadorDto? = null,
    val uf: IndicadorDto? = null
)

/**
 * Todo es opcional: es una API externa y Gson ignora la nulabilidad de Kotlin
 * (un campo ausente quedaría en null dentro de un String "no nulo").
 */
data class IndicadorDto(
    val codigo: String? = null,
    val nombre: String? = null,
    val fecha: String? = null,
    val valor: Double? = null
)
