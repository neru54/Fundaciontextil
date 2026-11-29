package com.example.data.remote

import com.example.data.local.entity.PartnerEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.remote.dto.IndicadoresDto
import com.example.data.remote.dto.PartnerDto
import com.example.data.remote.dto.ProductDto
import com.example.domain.model.ExchangeRates

/** JSON de los microservicios -> entidades de Room (caché local). */

/** baseUrl termina en "/", imageUrl empieza con "/". */
fun ProductDto.toEntity(baseUrl: String): ProductEntity = ProductEntity(
    id = id,
    title = title,
    price = price,
    category = category,
    partnerName = partnerName,
    partnerComuna = partnerComuna,
    ecoTag = ecoTag,
    kgSaved = kgSaved,
    litersWater = litersWater,
    description = description,
    fabricOrigin = fabricOrigin,
    colorHex = colorHex,
    imagePath = imageUrl?.let { baseUrl.trimEnd('/') + it },
    // Fecha real de publicación; si el backend no la envía, el id (más alto = más reciente) mantiene el orden
    createdAt = createdAt ?: id,
    partnerId = partnerId
)

/** La contraseña la valida usuarios-service; en el teléfono no se guarda. */
fun PartnerDto.toEntity(): PartnerEntity = PartnerEntity(
    id = id,
    name = name,
    rut = rut,
    email = email,
    phone = phone,
    comuna = comuna,
    workshopName = workshopName,
    memberCode = memberCode
)

/**
 * null si falta algún indicador, su valor o la fecha, o si un valor no es positivo
 * (se usa como divisor). "2026-11-17T03:00:00.000Z" -> "17-11-2026".
 */
fun IndicadoresDto.toDomain(): ExchangeRates? {
    val dolarValue = dolar?.valor?.takeIf { it > 0 } ?: return null
    val euroValue = euro?.valor?.takeIf { it > 0 } ?: return null
    val ufValue = uf?.valor?.takeIf { it > 0 } ?: return null
    val isoDate = dolar?.fecha?.takeIf { DATE_PREFIX.matchesAt(it, 0) } ?: return null
    val date = isoDate.take(10).split("-").reversed().joinToString("-")
    return ExchangeRates(dolar = dolarValue, euro = euroValue, uf = ufValue, date = date)
}

private val DATE_PREFIX = Regex("""\d{4}-\d{2}-\d{2}""")
