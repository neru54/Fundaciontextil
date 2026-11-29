package com.example.data

import com.example.domain.model.Announcement
import com.example.domain.model.Chat
import com.example.domain.model.ChatMessage

/** Datos iniciales (ver DatabaseSeeder). */
object SampleData {
    val sampleAnnouncements = listOf(
        Announcement(
            id = 1,
            title = "Convocatoria Feria Sustentable Plaza Ñuñoa 2026",
            date = "12 al 15 de Diciembre, 2026",
            location = "Plaza Ñuñoa, Región Metropolitana",
            category = "Feria & Exposición",
            description = "Apertura de postulaciones para stands gratuitos para socias activas de la Fundación. Incluye toldo, mesa y punto de pago Redelcom.",
            requirements = "Socia al día, contar con al menos 10 productos etiquetados con eco-trazabilidad.",
            availableSpots = 25,
            isExclusiveSocias = true
        ),
        Announcement(
            id = 2,
            title = "Taller: Patronaje Zero Waste y Upcycling en Denim",
            date = "Sábado 24 de Octubre, 10:00 - 14:00 hrs",
            location = "Sede Central Fundación (Santiago Centro)",
            category = "Capacitación Gratuita",
            description = "Aprende técnicas avanzadas de patronaje modular sin merma y ensamble de mezclilla pesada dictado por diseñadoras invitadas.",
            requirements = "Traer tijeras de tela y cinta métrica. Las máquinas industriales y telas son provistas por la Fundación.",
            availableSpots = 15,
            isExclusiveSocias = true
        ),
        Announcement(
            id = 3,
            title = "Entrega Mensual de Fardos Textiles de Retail",
            date = "Viernes 30 de Octubre, 09:30 - 13:00 hrs",
            location = "Centro de Acopio Pudahuel",
            category = "Insumos y Telas",
            description = "Retiro gratuito de hasta 15 kg de retazos limpios de algodón, lino y gabardina donados por empresas aliadas para producción de socias.",
            requirements = "Estar inscrita en la planilla mensual y portar credencial de socia.",
            availableSpots = 40,
            isExclusiveSocias = true
        )
    )

    val sampleChats: List<Pair<Chat, List<ChatMessage>>> = listOf(
        Chat(
            clientName = "María Valenzuela",
            clientEmail = "maria.valenzuela@gmail.com",
            lastMessage = "¿Hola Valentina! ¿Tienes disponible la chaqueta de denim en talla M o confeccionas a medida?",
            time = "10:24 AM",
            productTitle = "Chaqueta Denim Upcycling",
            unreadCount = 1
        ) to listOf(
            msg("María Valenzuela", true, "¡Hola Valentina! Vi tu chaqueta en el catálogo y me encantó el trabajo de parches.", "10:20 AM"),
            msg("Valentina Silva", false, "¡Hola María! Muchas gracias por apoyar la moda circular.", "10:22 AM"),
            msg("María Valenzuela", true, "¿Tienes disponible la chaqueta de denim en talla M o confeccionas a medida?", "10:24 AM")
        ),
        Chat(
            clientName = "Francisca Gómez",
            clientEmail = "fran.gomez@live.cl",
            lastMessage = "Me llegó el bolso tote a Paine y la calidad de las costuras es maravillosa.",
            time = "Ayer",
            productTitle = "Bolso Tote de Lona y Cuero Vegano",
            unreadCount = 0
        ) to listOf(
            msg("Francisca Gómez", true, "Hola Carmen, quería avisar que ya recibí el paquete.", "Ayer 15:10"),
            msg("Carmen Morales", false, "¿Llegó todo bien con la encomienda Francisca?", "Ayer 15:30"),
            msg("Francisca Gómez", true, "Me llegó el bolso tote a Paine y la calidad de las costuras es maravillosa.", "Ayer 15:35")
        ),
        Chat(
            clientName = "Macarena Soto",
            clientEmail = "macarena.soto@gmail.com",
            lastMessage = "Hola, ¿el pack de retazos incluye telas elasticadas o solo planas?",
            time = "12 Oct",
            productTitle = "Pack Creativo Retazos Clasificados",
            unreadCount = 0
        ) to listOf(
            msg("Macarena Soto", true, "Hola, ¿el pack de retazos incluye telas elasticadas o solo planas?", "12 Oct 18:00")
        )
    )

    private fun msg(sender: String, isClient: Boolean, text: String, time: String) =
        ChatMessage(sender = sender, isClient = isClient, text = text, time = time)
}
