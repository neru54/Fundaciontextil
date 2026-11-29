package com.example.ui.viewmodel

import androidx.compose.runtime.snapshots.Snapshot
import com.example.data.repository.AnnouncementRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CartRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.OrderRepository
import com.example.domain.model.Announcement
import com.example.domain.model.CartLine
import com.example.domain.model.Chat
import com.example.domain.model.ChatMessage
import com.example.domain.model.ShippingInfo
import com.example.testutil.MainDispatcherRule
import com.example.testutil.partner
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LocalViewModelsTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    // Carrito y checkout

    private val lines = MutableStateFlow(
        listOf(CartLine(1, 10, "Chaqueta", 38990, "Valentina"), CartLine(2, 11, "Bolso", 18500, "Carmen"))
    )
    private val cartRepository = mockk<CartRepository>(relaxed = true) {
        every { lines } returns this@LocalViewModelsTest.lines
    }
    private val orderRepository = mockk<OrderRepository>()

    private fun CartViewModel.fillCheckout() {
        onFullNameChange("Laura Pérez")
        onAddressChange("Av. Siempre Viva 123")
        onComunaChange("Ñuñoa")
        onPhoneChange("+56912345678")
    }

    @Test
    fun `carrito calcula total y permite quitar`() = runTest(mainRule.dispatcher) {
        val vm = CartViewModel(cartRepository, orderRepository)
        backgroundScope.launch(mainRule.dispatcher) { vm.uiState.collect {} }

        assertEquals(57490, vm.uiState.value.total)
        assertFalse(vm.uiState.value.isEmpty)

        vm.remove(1)
        coVerify { cartRepository.remove(1) }
    }

    @Test
    fun `checkout invalido no crea pedido`() = runTest(mainRule.dispatcher) {
        val vm = CartViewModel(cartRepository, orderRepository)

        vm.submitCheckout {}

        assertFalse(vm.checkoutForm.isValid)
        coVerify(exactly = 0) { orderRepository.placeOrder(any(), any()) }
    }

    @Test
    fun `checkout con carrito vacio`() = runTest(mainRule.dispatcher) {
        lines.value = emptyList()
        val vm = CartViewModel(cartRepository, orderRepository)
        backgroundScope.launch(mainRule.dispatcher) { vm.uiState.collect {} }

        vm.fillCheckout()
        vm.submitCheckout {}

        assertEquals("Tu carrito está vacío", vm.checkoutForm.generalError)
    }

    @Test
    fun `checkout correcto crea el pedido`() = runTest(mainRule.dispatcher) {
        val shipping = slot<ShippingInfo>()
        coEvery { orderRepository.placeOrder(capture(shipping), any()) } returns 7
        val vm = CartViewModel(cartRepository, orderRepository)
        backgroundScope.launch(mainRule.dispatcher) { vm.uiState.collect {} }
        var orderId: Long? = null

        vm.fillCheckout()
        vm.submitCheckout { orderId = it }

        assertEquals(7L, orderId)
        assertEquals("Laura Pérez", shipping.captured.fullName)
        assertEquals("", vm.checkoutForm.fullName.value)
    }

    // Anuncios

    private val announcement = Announcement(
        id = 1, title = "Feria", date = "Dic", location = "Ñuñoa", category = "Feria",
        description = "Desc", requirements = "Req", availableSpots = 10
    )

    @Test
    fun `postular a un anuncio`() = runTest(mainRule.dispatcher) {
        val repository = mockk<AnnouncementRepository> {
            every { announcements } returns flowOf(listOf(announcement))
            coEvery { applyTo(1, any()) } returns true
        }
        val vm = AnnouncementsViewModel(repository)
        backgroundScope.launch(mainRule.dispatcher) { vm.uiState.collect {} }
        var applied: Announcement? = null

        assertEquals(1, vm.uiState.value.announcements.size)
        vm.startApplication(announcement)
        vm.onMotivationChange("corto")
        assertNotNull(vm.applicationForm.motivation.error)

        vm.onMotivationChange("Quiero mostrar mis prendas de mezclilla en la feria")
        vm.submitApplication { applied = it }

        assertEquals(1L, applied?.id)
        assertNull(vm.applicationForm.announcement)
    }

    @Test
    fun `postulacion rechazada o cancelada`() = runTest(mainRule.dispatcher) {
        val repository = mockk<AnnouncementRepository> {
            every { announcements } returns flowOf(emptyList())
            coEvery { applyTo(1, any()) } returns false
        }
        val vm = AnnouncementsViewModel(repository)

        vm.submitApplication {} // sin anuncio seleccionado no hace nada
        vm.startApplication(announcement)
        vm.submitApplication {} // motivo vacío
        assertNotNull(vm.applicationForm.motivation.error)

        vm.onMotivationChange("Quiero mostrar mis prendas de mezclilla en la feria")
        vm.submitApplication {}
        assertNotNull(vm.applicationForm.generalError)

        vm.cancelApplication()
        assertNull(vm.applicationForm.announcement)
    }

    // Mensajes

    private val chat = Chat(1, "Laura", "l@c.cl", "Hola", "10:00", "Chaqueta", unreadCount = 2)

    private fun chatRepository() = mockk<ChatRepository>(relaxed = true) {
        every { chats } returns flowOf(listOf(chat))
        every { messages(1) } returns flowOf(listOf(ChatMessage(1, 1, "Laura", true, "Hola", "10:00")))
    }

    private val authRepository = mockk<AuthRepository> {
        every { currentPartner } returns flowOf(partner())
    }

    @Test
    fun `abrir un chat y responder`() = runTest(mainRule.dispatcher) {
        val chats = chatRepository()
        val vm = MessagesViewModel(chats, authRepository)
        backgroundScope.launch(mainRule.dispatcher) { vm.uiState.collect {} }

        assertEquals(2, vm.uiState.value.totalUnread)
        vm.openChat(1)
        assertEquals("Laura", vm.uiState.value.selectedChat?.clientName)
        assertEquals(1, vm.uiState.value.messages.size)
        coVerify { chats.markAsRead(1) }

        vm.sendReply() // vacío
        assertNotNull(vm.replyError)

        vm.onReplyChange("¡Hola! Sí, hacemos envíos.")
        Snapshot.sendApplyNotifications()
        vm.sendReply()
        assertEquals("", vm.replyText)
        coVerify { chats.sendReply(1, "Valentina Silva", "¡Hola! Sí, hacemos envíos.") }

        vm.onReplyChange("x".repeat(501))
        assertNotNull(vm.replyError)

    }

    @Test
    fun `simular mensaje entrante`() = runTest(mainRule.dispatcher) {
        val chats = chatRepository()
        coEvery { chats.receiveClientMessage(1, any()) } returns chat
        val vm = MessagesViewModel(chats, authRepository)
        backgroundScope.launch(mainRule.dispatcher) { vm.uiState.collect {} }
        var received: String? = null

        vm.simulateIncomingMessage { _, clientName, _ -> received = clientName }

        assertEquals("Laura", received)
    }

    // Barra principal

    @Test
    fun `estado principal combina sesion, mensajes y carrito`() = runTest(mainRule.dispatcher) {
        val chats = mockk<ChatRepository> { every { totalUnread } returns flowOf(3) }
        val cart = mockk<CartRepository> { every { count } returns flowOf(2) }
        val vm = MainViewModel(authRepository, chats, cart)
        backgroundScope.launch(mainRule.dispatcher) { vm.uiState.collect {} }

        val state = vm.uiState.value
        assertTrue(state.isSociaLoggedIn)
        assertFalse(state.isLoading)
        assertEquals(3, state.unreadMessages)
        assertEquals(2, state.cartCount)
    }
}
