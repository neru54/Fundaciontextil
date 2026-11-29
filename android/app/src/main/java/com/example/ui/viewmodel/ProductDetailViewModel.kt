package com.example.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.ApiResult
import com.example.data.repository.CartRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.ProductRepository
import com.example.domain.model.ExchangeRates
import com.example.domain.model.Product
import com.example.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Precio de referencia en otras monedas (API externa mindicador.cl). */
sealed interface ExchangeUiState {
    data object Loading : ExchangeUiState
    data class Loaded(val rates: ExchangeRates) : ExchangeUiState
    data class Error(val message: String) : ExchangeUiState
}

/** Detalle de prenda; recibe productId desde la ruta. */
class ProductDetailViewModel(
    savedStateHandle: SavedStateHandle,
    productRepository: ProductRepository,
    private val cartRepository: CartRepository,
    private val chatRepository: ChatRepository,
    private val exchangeRateRepository: ExchangeRateRepository
) : ViewModel() {

    private val productId: Long = checkNotNull(savedStateHandle[Routes.ARG_PRODUCT_ID]) {
        "La ruta del detalle necesita el id de la prenda"
    }

    val product: StateFlow<Product?> = productRepository.product(productId)
        .stateInUi(viewModelScope, null)

    /** true si la prenda ya está en el carrito (es única: el botón cambia a "En el carrito"). */
    val isInCart: StateFlow<Boolean> = cartRepository.productIds
        .map { productId in it }
        .stateInUi(viewModelScope, false)

    private val _exchange = MutableStateFlow<ExchangeUiState>(ExchangeUiState.Loading)
    val exchange: StateFlow<ExchangeUiState> = _exchange.asStateFlow()

    init {
        loadExchangeRates()
    }

    fun loadExchangeRates() {
        _exchange.value = ExchangeUiState.Loading
        viewModelScope.launch {
            _exchange.value = when (val result = exchangeRateRepository.getRates()) {
                is ApiResult.Success -> ExchangeUiState.Loaded(result.data)
                is ApiResult.Error -> ExchangeUiState.Error(result.message)
            }
        }
    }

    fun addToCart(onAdded: (Product) -> Unit) {
        val current = product.value ?: return
        viewModelScope.launch {
            // Solo se avisa si realmente se agregó (no estaba ya en el carrito)
            if (cartRepository.add(current.id)) onAdded(current)
        }
    }

    fun contactPartner(onChatReady: (chatId: Long, product: Product) -> Unit) {
        val current = product.value ?: return
        viewModelScope.launch {
            chatRepository.findChatIdForProduct(current.title)?.let { onChatReady(it, current) }
        }
    }
}
