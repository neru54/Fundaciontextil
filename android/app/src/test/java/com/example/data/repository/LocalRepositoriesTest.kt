package com.example.data.repository

import com.example.data.local.dao.AnnouncementDao
import com.example.data.local.dao.CartDao
import com.example.data.local.dao.ChatDao
import com.example.data.local.dao.OrderDao
import com.example.data.local.entity.AnnouncementEntity
import com.example.data.local.entity.CartLineView
import com.example.data.local.entity.ChatEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.OrderEntity
import com.example.data.remote.ApiResult
import com.example.data.remote.MindicadorApi
import com.example.data.remote.dto.IndicadorDto
import com.example.data.remote.dto.IndicadoresDto
import com.example.domain.model.CartLine
import com.example.domain.model.ShippingInfo
import com.example.testutil.errorResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class LocalRepositoriesTest {

    // Carrito

    @Test
    fun `carrito expone lineas y cantidad`() = runTest {
        val dao = mockk<CartDao>(relaxUnitFun = true)
        every { dao.observeLines() } returns flowOf(
            listOf(CartLineView(1, 10, "Chaqueta", 38990, "Valentina"), CartLineView(2, 11, "Bolso", 18500, "Carmen"))
        )
        coEvery { dao.insert(any()) } returns 3
        val repository = CartRepository(dao)

        assertEquals(2, repository.count.first())
        assertEquals("Chaqueta", repository.lines.first().first().title)

        assertEquals(setOf(10L, 11L), repository.productIds.first())
        assertTrue(repository.add(12))
        repository.remove(1)
        coVerify { dao.insert(match { it.productId == 12L }) }
        coVerify { dao.deleteById(1) }
    }

    @Test
    fun `una prenda que ya esta en el carrito no se agrega de nuevo`() = runTest {
        val dao = mockk<CartDao>(relaxUnitFun = true)
        every { dao.observeLines() } returns flowOf(emptyList())
        // El índice único + IGNORE de Room devuelve -1 cuando la fila ya existe
        coEvery { dao.insert(any()) } returns -1

        assertFalse(CartRepository(dao).add(10))
    }

    // Anuncios

    @Test
    fun `postular recorta la motivacion e indica si se aplico`() = runTest {
        val dao = mockk<AnnouncementDao>()
        every { dao.observeAll() } returns flowOf(
            listOf(AnnouncementEntity(1, "Feria", "Dic", "Ñuñoa", "Feria", "Desc", "Req", 10, true))
        )
        coEvery { dao.markApplied(1, "Quiero participar") } returns 1
        coEvery { dao.markApplied(2, any()) } returns 0
        val repository = AnnouncementRepository(dao)

        assertEquals("Feria", repository.announcements.first().single().title)
        assertTrue(repository.applyTo(1, "  Quiero participar  "))
        assertFalse(repository.applyTo(2, "Otra"))
    }

    // Mensajes

    @Test
    fun `chats y mensajes se leen de la base local`() = runTest {
        val dao = mockk<ChatDao>(relaxUnitFun = true)
        every { dao.observeChats() } returns flowOf(listOf(ChatEntity(1, "Laura", "l@c.cl", "Hola", "10:00", "Chaqueta", 2)))
        every { dao.observeTotalUnread() } returns flowOf(2)
        every { dao.observeMessages(1) } returns flowOf(listOf(MessageEntity(1, 1, "Laura", true, "Hola", "10:00")))
        val repository = ChatRepository(dao)

        assertEquals("Laura", repository.chats.first().single().clientName)
        assertEquals(2, repository.totalUnread.first())
        assertTrue(repository.messages(1).first().single().isClient)
    }

    @Test
    fun `responder y marcar como leido`() = runTest {
        val dao = mockk<ChatDao>(relaxed = true)
        val message = slot<MessageEntity>()
        coEvery { dao.sendMessage(capture(message)) } returns Unit
        val repository = ChatRepository(dao)

        repository.sendReply(1, "Valentina", "¡Sí, hacemos envíos!")
        repository.markAsRead(1)

        assertEquals("Valentina", message.captured.sender)
        assertFalse(message.captured.isClient)
        coVerify { dao.markAsRead(1) }
    }

    @Test
    fun `mensaje entrante de una clienta`() = runTest {
        val dao = mockk<ChatDao>(relaxed = true)
        coEvery { dao.findById(1) } returns ChatEntity(1, "Laura", "l@c.cl", "Hola", "10:00", "Chaqueta")
        coEvery { dao.findById(2) } returns null
        val repository = ChatRepository(dao)

        assertEquals("Laura", repository.receiveClientMessage(1, "¿Tienen talla L?")?.clientName)
        assertNull(repository.receiveClientMessage(2, "Hola"))
        coVerify(exactly = 1) { dao.receiveMessage(match { it.isClient && it.sender == "Laura" }) }
    }

    @Test
    fun `chat de una prenda o el primero disponible`() = runTest {
        val dao = mockk<ChatDao>(relaxed = true)
        coEvery { dao.findIdByProductTitle("Chaqueta") } returns 5
        coEvery { dao.findIdByProductTitle("Bolso") } returns null
        coEvery { dao.firstId() } returns 1
        val repository = ChatRepository(dao)

        assertEquals(5L, repository.findChatIdForProduct("Chaqueta"))
        assertEquals(1L, repository.findChatIdForProduct("Bolso"))
    }

    // Pedidos

    @Test
    fun `pedido calcula total y normaliza el telefono`() = runTest {
        val dao = mockk<OrderDao>()
        val order = slot<OrderEntity>()
        coEvery { dao.placeOrder(capture(order)) } returns 9
        val repository = OrderRepository(dao)

        val id = repository.placeOrder(
            ShippingInfo(" Laura Pérez ", " Av. Siempre Viva 123 ", " Ñuñoa ", "+56 9 1234-5678"),
            listOf(CartLine(1, 10, "Chaqueta", 38990, "Valentina"), CartLine(2, 11, "Bolso", 18500, "Carmen"))
        )

        assertEquals(9L, id)
        assertEquals(57490, order.captured.total)
        assertEquals(2, order.captured.itemCount)
        assertEquals("Laura Pérez", order.captured.buyerName)
        assertEquals("+56912345678", order.captured.phone)
    }

    // API externa

    private val indicadores = IndicadoresDto(
        dolar = IndicadorDto("dolar", "Dólar", "2026-11-17T03:00:00.000Z", 1000.0),
        euro = IndicadorDto("euro", "Euro", "2026-11-17T03:00:00.000Z", 1100.0),
        uf = IndicadorDto("uf", "UF", "2026-11-17T03:00:00.000Z", 40000.0)
    )

    @Test
    fun `tasas de cambio se consultan una vez y quedan en memoria`() = runTest {
        val api = mockk<MindicadorApi>()
        coEvery { api.getIndicadores() } returns Response.success(indicadores)
        val repository = ExchangeRateRepository(api)

        val first = repository.getRates() as ApiResult.Success
        val second = repository.getRates() as ApiResult.Success

        assertEquals(1000.0, first.data.dolar, 0.0)
        assertEquals(first.data, second.data)
        coVerify(exactly = 1) { api.getIndicadores() }
    }

    @Test
    fun `tasas de cambio vencidas se vuelven a consultar`() = runTest {
        val api = mockk<MindicadorApi>()
        coEvery { api.getIndicadores() } returns Response.success(indicadores)
        var ahora = 0L
        val repository = ExchangeRateRepository(api, ttlMillis = 60_000, now = { ahora })

        repository.getRates()
        ahora = 59_999
        repository.getRates()
        coVerify(exactly = 1) { api.getIndicadores() }

        ahora = 60_000 // pasó el tiempo de vida: se pide de nuevo
        repository.getRates()
        coVerify(exactly = 2) { api.getIndicadores() }
    }

    @Test
    fun `tasas de cambio con respuesta incompleta`() = runTest {
        val api = mockk<MindicadorApi>()
        coEvery { api.getIndicadores() } returns Response.success(IndicadoresDto())

        assertTrue(ExchangeRateRepository(api).getRates() is ApiResult.Error)
    }

    @Test
    fun `tasas de cambio con error del servicio externo`() = runTest {
        val api = mockk<MindicadorApi>()
        coEvery { api.getIndicadores() } returns errorResponse(503, "")

        val result = ExchangeRateRepository(api).getRates() as ApiResult.Error
        assertEquals(503, result.status)
    }
}
