package com.example.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.ApiResult
import com.example.data.repository.CartRepository
import com.example.data.repository.ProductRepository
import com.example.domain.model.Product
import com.example.domain.model.ProductCategories
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class CatalogUiState(
    val selectedCategory: String = ProductCategories.ALL,
    val products: List<Product> = emptyList(),
    val categories: List<String> = ProductCategories.withAll,
    /** true mientras se descarga el catálogo desde catalogo-service. */
    val isRefreshing: Boolean = false,
    /** Error de conexión con el servidor; se muestran los datos guardados. */
    val errorMessage: String? = null,
    /** Prendas ya agregadas: cada una es única, la tarjeta muestra "En el carrito". */
    val cartProductIds: Set<Long> = emptySet()
)

private data class SyncState(val isRefreshing: Boolean = false, val errorMessage: String? = null)

class CatalogViewModel(
    private val productRepository: ProductRepository,
    private val cartRepository: CartRepository
) : ViewModel() {

    /** Estado de Compose para que el cursor no salte. */
    var searchQuery by mutableStateOf("")
        private set

    private val selectedCategory = MutableStateFlow(ProductCategories.ALL)

    private val syncState = MutableStateFlow(SyncState())

    val uiState: StateFlow<CatalogUiState> = combine(
        productRepository.products,
        snapshotFlow { searchQuery },
        selectedCategory,
        syncState,
        cartRepository.productIds
    ) { products, query, category, sync, inCart ->
        CatalogUiState(
            selectedCategory = category,
            products = filterProducts(products, query, category),
            isRefreshing = sync.isRefreshing,
            errorMessage = sync.errorMessage,
            cartProductIds = inCart
        )
    }.stateInUi(viewModelScope, CatalogUiState())

    init {
        refresh()
    }

    /** Descarga el catálogo actualizado desde el API Gateway. */
    fun refresh() {
        if (syncState.value.isRefreshing) return
        syncState.value = SyncState(isRefreshing = true)
        viewModelScope.launch {
            val result = productRepository.refresh()
            syncState.value = SyncState(errorMessage = (result as? ApiResult.Error)?.message)
        }
    }

    fun dismissError() {
        syncState.value = syncState.value.copy(errorMessage = null)
    }

    fun onSearchQueryChange(query: String) {
        searchQuery = query
    }

    fun onCategorySelected(category: String) {
        selectedCategory.value = category
    }

    fun addToCart(product: Product) {
        viewModelScope.launch { cartRepository.add(product.id) }
    }

    private fun filterProducts(products: List<Product>, query: String, category: String): List<Product> =
        products.filter { product ->
            val matchesCategory = category == ProductCategories.ALL ||
                product.category.equals(category, ignoreCase = true)
            val matchesSearch = query.isBlank() ||
                product.title.contains(query, ignoreCase = true) ||
                product.partnerName.contains(query, ignoreCase = true) ||
                product.partnerComuna.contains(query, ignoreCase = true) ||
                product.ecoTag.contains(query, ignoreCase = true)
            matchesCategory && matchesSearch
        }
}
