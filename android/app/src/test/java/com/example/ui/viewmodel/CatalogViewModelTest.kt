package com.example.ui.viewmodel

import androidx.compose.runtime.snapshots.Snapshot
import com.example.data.remote.ApiResult
import com.example.data.repository.CartRepository
import com.example.data.repository.ProductRepository
import com.example.domain.model.ProductCategories
import com.example.testutil.MainDispatcherRule
import com.example.testutil.product
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class CatalogViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val products = MutableStateFlow(
        listOf(
            product(id = 1, title = "Chaqueta Denim", category = "Chaquetas", partnerName = "Valentina Silva"),
            product(id = 2, title = "Bolso Tote", category = "Bolsos", partnerName = "Carmen Morales", ecoTag = "Lona Rescatada"),
            product(id = 3, title = "Banano Urbano", category = "Accesorios", partnerName = "Camila", partnerComuna = "Recoleta")
        )
    )
    private val productRepository = mockk<ProductRepository> {
        every { products } returns this@CatalogViewModelTest.products
        coEvery { refresh() } returns ApiResult.Success(Unit)
    }
    private val cartIds = MutableStateFlow<Set<Long>>(emptySet())
    private val cartRepository = mockk<CartRepository>(relaxed = true) {
        every { productIds } returns cartIds
        coEvery { add(any()) } returns true
    }

    private fun TestScope.createViewModel(): CatalogViewModel {
        val vm = CatalogViewModel(productRepository, cartRepository)
        backgroundScope.launch(mainRule.dispatcher) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `al abrir descarga el catalogo del servidor`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        coVerify(exactly = 1) { productRepository.refresh() }
        assertEquals(3, vm.uiState.value.products.size)
        assertFalse(vm.uiState.value.isRefreshing)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `filtra por categoria`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        vm.onCategorySelected("Bolsos")

        assertEquals("Bolsos", vm.uiState.value.selectedCategory)
        assertEquals(listOf(2L), vm.uiState.value.products.map { it.id })

        vm.onCategorySelected(ProductCategories.ALL)
        assertEquals(3, vm.uiState.value.products.size)
    }

    @Test
    fun `busca por titulo, socia, comuna o material`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        suspend fun search(text: String): List<Long> {
            vm.onSearchQueryChange(text)
            Snapshot.sendApplyNotifications()
            advanceUntilIdle()
            return vm.uiState.value.products.map { it.id }
        }

        assertEquals(listOf(1L), search("denim"))
        assertEquals(listOf(2L), search("carmen"))
        assertEquals(listOf(3L), search("recoleta"))
        assertEquals(listOf(2L), search("lona"))
        assertEquals("lona", vm.searchQuery)
        assertEquals(3, search("").size)
    }

    @Test
    fun `sin conexion muestra el error y permite reintentar`() = runTest(mainRule.dispatcher) {
        coEvery { productRepository.refresh() } returns ApiResult.Error("Sin conexión")
        val vm = createViewModel()

        assertEquals("Sin conexión", vm.uiState.value.errorMessage)
        // Los datos guardados siguen visibles
        assertEquals(3, vm.uiState.value.products.size)

        vm.dismissError()
        assertNull(vm.uiState.value.errorMessage)

        coEvery { productRepository.refresh() } returns ApiResult.Success(Unit)
        vm.refresh()
        assertNull(vm.uiState.value.errorMessage)
        coVerify(exactly = 2) { productRepository.refresh() }
    }

    @Test
    fun `los cambios del servidor llegan a la pantalla`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        products.value = products.value.drop(1)

        assertEquals(2, vm.uiState.value.products.size)
    }

    @Test
    fun `agregar al carrito`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        vm.addToCart(product(id = 2))

        coVerify { cartRepository.add(2) }
    }

    @Test
    fun `el catalogo sabe que prendas ya estan en el carrito`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        cartIds.value = setOf(2L)

        assertEquals(setOf(2L), vm.uiState.value.cartProductIds)
    }
}
