package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ImageStorage
import com.example.data.remote.ApiResult
import com.example.data.repository.AuthRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.SaveResult
import com.example.domain.model.Partner
import com.example.domain.model.Product
import com.example.domain.model.ProductCategories
import com.example.domain.model.ProductDraft
import com.example.domain.validation.ProductValidator
import com.example.ui.viewmodel.form.FieldState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.File

/** Formulario "Publicar / Editar prenda". */
data class PublishFormState(
    val title: FieldState = FieldState(),
    val price: FieldState = FieldState(),
    val category: String = ProductCategories.values.first(),
    val categoryError: String? = null,
    val ecoTag: FieldState = FieldState(value = "100% Denim Upcycling"),
    val description: FieldState = FieldState(),
    val photo: Bitmap? = null,
    val photoError: String? = null,
    val isLoadingPhoto: Boolean = false,
    val isSubmitting: Boolean = false,
    /** Prenda que se está editando; null = publicación nueva. */
    val editingProduct: Product? = null,
    /**
     * true si la prenda se creó en este formulario pero falló la foto: un reintento
     * edita esa prenda (no crea otra) y al terminar se informa como publicación nueva.
     */
    val createdWithoutPhoto: Boolean = false,
    /** Error del servidor o de conexión. */
    val generalError: String? = null
) {
    val isEditing: Boolean get() = editingProduct != null

    /** La foto es obligatoria solo al publicar; al editar se conserva la actual (si tiene). */
    val hasPhoto: Boolean get() = photo != null || isEditing

    val isValid: Boolean
        get() = title.isValid && price.isValid && categoryError == null &&
            ecoTag.isValid && description.isValid && photoError == null
}

/** Resultados de una sola vez de Mi Taller (aviso, navegación). */
sealed interface WorkshopEvent {
    data class Saved(val product: Product, val isNew: Boolean) : WorkshopEvent
    data class Deleted(val product: Product) : WorkshopEvent
    data object LoggedOut : WorkshopEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkshopViewModel(
    private val productRepository: ProductRepository,
    private val imageStorage: ImageStorage,
    private val authRepository: AuthRepository
) : ViewModel() {

    /** Eventos en vez de callbacks: sobreviven a la rotación (ver AuthViewModel.events). */
    private val _events = Channel<WorkshopEvent>(Channel.BUFFERED)
    val events: Flow<WorkshopEvent> = _events.receiveAsFlow()

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _events.send(WorkshopEvent.LoggedOut)
        }
    }

    val currentPartner: StateFlow<Partner?> = authRepository.currentPartner
        .stateInUi(viewModelScope, null)

    val myProducts: StateFlow<List<Product>> = currentPartner
        .flatMapLatest { partner ->
            if (partner == null) flowOf(emptyList())
            else productRepository.productsByPartner(partner.id)
        }
        .stateInUi(viewModelScope, emptyList())

    /** Error de sincronizar o eliminar; la pantalla lo muestra y lo descarta. */
    var actionError by mutableStateOf<String?>(null)
        private set

    /** Id de la prenda que se está eliminando (para el indicador de carga). */
    var deletingProductId by mutableStateOf<Long?>(null)
        private set

    init {
        refresh()
    }

    /** Trae las prendas actualizadas desde catalogo-service. */
    fun refresh() {
        viewModelScope.launch {
            val result = productRepository.refresh()
            if (result is ApiResult.Error) actionError = result.message
        }
    }

    fun dismissActionError() {
        actionError = null
    }

    fun deleteProduct(product: Product) {
        if (deletingProductId != null) return
        deletingProductId = product.id
        viewModelScope.launch {
            when (val result = productRepository.delete(product.id)) {
                is ApiResult.Success -> _events.send(WorkshopEvent.Deleted(product))
                is ApiResult.Error -> actionError = result.message
            }
            deletingProductId = null
        }
    }

    /** Sobrevive a la rotación. */
    var publishForm by mutableStateOf(PublishFormState())
        private set

    fun resetPublishForm() {
        publishForm = PublishFormState()
    }

    /** Abre el formulario con los datos actuales de la prenda. */
    fun startEdit(product: Product) {
        publishForm = PublishFormState(
            title = FieldState(value = product.title),
            price = FieldState(value = product.price.toString()),
            category = product.category,
            ecoTag = FieldState(value = product.ecoTag),
            description = FieldState(value = product.description),
            editingProduct = product
        )
    }

    // Validación en vivo con ProductValidator

    fun onTitleChange(value: String) {
        publishForm = publishForm.copy(title = publishForm.title.update(value, ProductValidator::validateTitle))
    }

    fun onPriceChange(value: String) {
        publishForm = publishForm.copy(price = publishForm.price.update(value, ProductValidator::validatePrice))
    }

    fun onCategoryChange(value: String) {
        publishForm = publishForm.copy(
            category = value,
            categoryError = ProductValidator.validateCategory(value).errorMessage
        )
    }

    fun onEcoTagChange(value: String) {
        publishForm = publishForm.copy(ecoTag = publishForm.ecoTag.update(value, ProductValidator::validateEcoTag))
    }

    fun onDescriptionChange(value: String) {
        publishForm = publishForm.copy(
            description = publishForm.description.update(value, ProductValidator::validateDescription)
        )
    }

    fun onPhotoRemoved() {
        val form = publishForm.copy(photo = null)
        publishForm = form.copy(photoError = ProductValidator.validatePhoto(form.hasPhoto).errorMessage)
    }

    fun createCameraUri(): Uri = imageStorage.createCameraUri()

    fun onPhotoUriSelected(uri: Uri) {
        publishForm = publishForm.copy(isLoadingPhoto = true, photoError = null)
        viewModelScope.launch {
            val bitmap = imageStorage.loadBitmap(uri)
            publishForm = if (bitmap != null) {
                publishForm.copy(photo = bitmap, photoError = null, isLoadingPhoto = false)
            } else {
                publishForm.copy(
                    isLoadingPhoto = false,
                    photoError = "No se pudo leer la imagen seleccionada. Prueba con otra."
                )
            }
        }
    }

    fun onPhotoError(message: String) {
        publishForm = publishForm.copy(photoError = message)
    }

    /** Valida y envía la prenda a catalogo-service; emite [WorkshopEvent.Saved] solo si el servidor la guardó. */
    fun submitPublishForm() {
        val form = publishForm
        if (form.isSubmitting) return

        val validated = form.copy(
            title = form.title.validate(ProductValidator::validateTitle),
            price = form.price.validate(ProductValidator::validatePrice),
            categoryError = ProductValidator.validateCategory(form.category).errorMessage,
            ecoTag = form.ecoTag.validate(ProductValidator::validateEcoTag),
            description = form.description.validate(ProductValidator::validateDescription),
            photoError = form.photoError ?: ProductValidator.validatePhoto(form.hasPhoto).errorMessage,
            generalError = null
        )
        publishForm = validated
        if (!validated.isValid) return

        val price = ProductValidator.parsePrice(validated.price.value) ?: return
        val partner = currentPartner.value ?: return
        val editing = validated.editingProduct
        publishForm = validated.copy(isSubmitting = true)

        viewModelScope.launch {
            val photoFile = validated.photo?.let { File(imageStorage.saveBitmap(it)) }
            val draft = ProductDraft(
                title = validated.title.value,
                price = price,
                category = validated.category,
                partnerId = partner.id,
                ecoTag = validated.ecoTag.value,
                description = validated.description.value,
                // Al editar se conservan los datos de trazabilidad actuales
                kgSaved = editing?.kgSaved,
                litersWater = editing?.litersWater,
                fabricOrigin = editing?.fabricOrigin,
                colorHex = editing?.colorHex
            )
            val result = try {
                if (editing == null) productRepository.publish(draft, photoFile)
                else productRepository.update(editing.id, draft, photoFile)
            } finally {
                // El JPEG temporal ya se envió (o falló): un reintento genera otro desde el Bitmap.
                // Sin esto, cada publicación dejaba un archivo para siempre en el almacenamiento.
                photoFile?.let { imageStorage.delete(it) }
            }
            val isNew = editing == null || validated.createdWithoutPhoto

            when (result) {
                is SaveResult.Saved -> {
                    resetPublishForm()
                    _events.send(WorkshopEvent.Saved(result.product, isNew))
                }
                // Se conserva la foto elegida para reintentar solo la subida, sobre la prenda ya creada
                is SaveResult.SavedWithoutPhoto -> publishForm = publishForm.copy(
                    isSubmitting = false,
                    editingProduct = result.product,
                    createdWithoutPhoto = isNew,
                    generalError = result.message
                )
                is SaveResult.Failed -> publishForm = withServerErrors(publishForm, result.error)
            }
        }
    }

    /** Muestra bajo cada campo los errores que devuelve el backend. */
    private fun withServerErrors(form: PublishFormState, error: ApiResult.Error) = form.copy(
        isSubmitting = false,
        generalError = error.message,
        title = form.title.withServerError(error.fieldErrors, "title"),
        price = form.price.withServerError(error.fieldErrors, "price"),
        categoryError = error.fieldErrors["category"] ?: form.categoryError,
        ecoTag = form.ecoTag.withServerError(error.fieldErrors, "ecoTag"),
        description = form.description.withServerError(error.fieldErrors, "description")
    )
}
