package com.example.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.example.data.remote.ApiResult
import com.example.data.repository.CartRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.ProductRepository
import com.example.domain.model.ExchangeRates
import com.example.domain.model.Product
import com.example.testutil.MainDispatcherRule
import com.example.testutil.product
import com.example.ui.navigation.Routes
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ProductDetailViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val productFlow = MutableStateFlow<Product?>(product(id = 1, title = "Chaqueta Denim"))
    private val productRepository = mockk<ProductRepository> {
        every { product(1) } returns productFlow
    }
    private val cartIds = MutableStateFlow<Set<Long>>(emptySet())
    private val cartRepository = mockk<CartRepository>(relaxed = true) {
        every { productIds } returns cartIds
        coEvery { add(any()) } returns true
    }
    private val chatRepository = mockk<ChatRepository>(relaxed = true)
    private val exchangeRepository = mockk<ExchangeRateRepository>()
    private val rates = ExchangeRates(dolar = 1000.0, euro = 1100.0, uf = 40000.0, date = "17-11-2026")

    private fun TestScope.createViewModel(): ProductDetailViewModel {
        val vm = ProductDetailViewModel(
            SavedStateHandle(mapOf(Routes.ARG_PRODUCT_ID to 1L)),
            productRepository, cartRepository, chatRepository, exchangeRepository
        )
        backgroundScope.launch(mainRule.dispatcher) { vm.product.collect {} }
        return vm
    }

    @Test
    fun `muestra la prenda y su precio en otras monedas`() = runTest(mainRule.dispatcher) {
        coEvery { exchangeRepository.getRates() } returns ApiResult.Success(rates)

        val vm = createViewModel()

        assertEquals("Chaqueta Denim", vm.product.value?.title)
        assertEquals(ExchangeUiState.Loaded(rates), vm.exchange.value)
    }

    @Test
    fun `si la API externa falla se puede reintentar`() = runTest(mainRule.dispatcher) {
        coEvery { exchangeRepository.getRates() } returns ApiResult.Error("Sin conexión con mindicador.cl")
        val vm = createViewModel()

        assertEquals(ExchangeUiState.Error("Sin conexión con mindicador.cl"), vm.exchange.value)

        coEvery { exchangeRepository.getRates() } returns ApiResult.Success(rates)
        vm.loadExchangeRates()

        assertEquals(ExchangeUiState.Loaded(rates), vm.exchange.value)
    }

    @Test
    fun `agregar al carrito avisa a la pantalla`() = runTest(mainRule.dispatcher) {
        coEvery { exchangeRepository.getRates() } returns ApiResult.Success(rates)
        val vm = createViewModel()
        var added: Product? = null

        vm.addToCart { added = it }

        coVerify { cartRepository.add(1) }
        assertEquals(1L, added?.id)
    }

    @Test
    fun `prenda que ya esta en el carrito no se avisa como agregada`() = runTest(mainRule.dispatcher) {
        coEvery { exchangeRepository.getRates() } returns ApiResult.Success(rates)
        coEvery { cartRepository.add(1) } returns false
        val vm = createViewModel()
        backgroundScope.launch(mainRule.dispatcher) { vm.isInCart.collect {} }
        var added: Product? = null

        assertEquals(false, vm.isInCart.value)
        cartIds.value = setOf(1L)
        assertEquals(true, vm.isInCart.value)

        vm.addToCart { added = it }
        assertNull(added)
    }

    @Test
    fun `consultar abre el chat de la prenda`() = runTest(mainRule.dispatcher) {
        coEvery { exchangeRepository.getRates() } returns ApiResult.Success(rates)
        coEvery { chatRepository.findChatIdForProduct("Chaqueta Denim") } returns 5
        val vm = createViewModel()
        var openedChat: Long? = null

        vm.contactPartner { chatId, _ -> openedChat = chatId }

        assertEquals(5L, openedChat)
    }

    @Test
    fun `sin prenda cargada no hace nada`() = runTest(mainRule.dispatcher) {
        coEvery { exchangeRepository.getRates() } returns ApiResult.Success(rates)
        productFlow.value = null
        val vm = createViewModel()
        var called = false

        vm.addToCart { called = true }
        vm.contactPartner { _, _ -> called = true }

        assertNull(vm.product.value)
        assertEquals(false, called)
        coVerify(exactly = 0) { cartRepository.add(any()) }
    }
}
