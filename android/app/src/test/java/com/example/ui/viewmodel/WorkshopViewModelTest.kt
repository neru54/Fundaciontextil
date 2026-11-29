package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import com.example.data.local.ImageStorage
import com.example.data.remote.ApiResult
import com.example.data.repository.AuthRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.SaveResult
import com.example.domain.model.Product
import com.example.domain.model.ProductDraft
import com.example.testutil.MainDispatcherRule
import com.example.testutil.collectEvents
import com.example.testutil.partner
import com.example.testutil.product
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class WorkshopViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val partnerProducts = listOf(product(id = 1), product(id = 2))
    private val productRepository = mockk<ProductRepository> {
        every { productsByPartner(1) } returns flowOf(partnerProducts)
        coEvery { refresh() } returns ApiResult.Success(Unit)
    }
    private val imageStorage = mockk<ImageStorage>(relaxUnitFun = true)
    private val authRepository = mockk<AuthRepository>(relaxUnitFun = true) {
        every { currentPartner } returns flowOf(partner(id = 1))
    }
    private val photo = mockk<Bitmap>()
    private val photoUri = mockk<Uri>()

    private fun TestScope.createViewModel(): WorkshopViewModel {
        val vm = WorkshopViewModel(productRepository, imageStorage, authRepository)
        // Suscribe currentPartner y myProducts como lo hace la pantalla
        backgroundScope.launch(mainRule.dispatcher) { vm.myProducts.collect {} }
        return vm
    }

    /** Elige una foto como lo hace la pantalla (galería o cámara entregan una Uri). */
    private fun WorkshopViewModel.selectPhoto() {
        coEvery { imageStorage.loadBitmap(photoUri) } returns photo
        onPhotoUriSelected(photoUri)
    }

    private fun WorkshopViewModel.fillValidForm() {
        onTitleChange("Chaleco de Lana")
        onPriceChange("24.990")
        onCategoryChange("Chaquetas")
        onEcoTagChange("Lana Reciclada")
        onDescriptionChange("Tejido a mano con lana rescatada")
    }

    @Test
    fun `muestra la socia y sus prendas del servidor`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        assertEquals(1L, vm.currentPartner.value?.id)
        assertEquals(listOf(1L, 2L), vm.myProducts.value.map { it.id })
        coVerify { productRepository.refresh() }
        assertNull(vm.actionError)
    }

    @Test
    fun `error al sincronizar se muestra y se puede descartar`() = runTest(mainRule.dispatcher) {
        coEvery { productRepository.refresh() } returns ApiResult.Error("Sin conexión")
        val vm = createViewModel()

        assertEquals("Sin conexión", vm.actionError)
        vm.dismissActionError()
        assertNull(vm.actionError)
    }

    @Test
    fun `publicar con formulario vacio no llama al servidor`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        vm.onTitleChange("")
        vm.submitPublishForm()

        val form = vm.publishForm
        assertFalse(form.isValid)
        assertNotNull(form.title.error)
        assertNotNull(form.price.error)
        assertNotNull(form.photoError)
        coVerify(exactly = 0) { productRepository.publish(any(), any()) }
    }

    @Test
    fun `publicar una prenda nueva con foto`() = runTest(mainRule.dispatcher) {
        coEvery { imageStorage.saveBitmap(photo) } returns "/data/prenda.jpg"
        val draft = slot<ProductDraft>()
        val file = slot<File>()
        coEvery { productRepository.publish(capture(draft), capture(file)) } returns SaveResult.Saved(product(id = 9))
        val vm = createViewModel()
        val events = collectEvents(vm.events)

        vm.fillValidForm()
        vm.selectPhoto()
        vm.submitPublishForm()

        assertEquals(listOf(WorkshopEvent.Saved(product(id = 9), isNew = true)), events)
        assertEquals(24990, draft.captured.price)
        assertEquals(1L, draft.captured.partnerId)
        assertNull(draft.captured.kgSaved)
        assertEquals("prenda.jpg", file.captured.name)
        // El JPEG temporal se borra después de enviarlo
        coVerify { imageStorage.delete(match { it.name == "prenda.jpg" }) }
        // El formulario queda listo para otra publicación
        assertEquals("", vm.publishForm.title.value)
    }

    @Test
    fun `errores del servidor se muestran en el formulario`() = runTest(mainRule.dispatcher) {
        coEvery { imageStorage.saveBitmap(photo) } returns "/data/prenda.jpg"
        coEvery { productRepository.publish(any(), any()) } returns SaveResult.Failed(
            ApiResult.Error(
                message = "Hay campos con errores",
                status = 400,
                fieldErrors = mapOf(
                    "title" to "Título inválido",
                    "price" to "Precio inválido",
                    "category" to "Categoría inválida",
                    "ecoTag" to "Material inválido",
                    "description" to "Descripción inválida"
                )
            )
        )
        val vm = createViewModel()
        val events = collectEvents(vm.events)

        vm.fillValidForm()
        vm.selectPhoto()
        vm.submitPublishForm()

        val form = vm.publishForm
        assertTrue(events.isEmpty())
        // También se borra el JPEG temporal cuando el servidor rechaza los datos
        coVerify { imageStorage.delete(any()) }
        assertFalse(form.isSubmitting)
        assertEquals("Hay campos con errores", form.generalError)
        assertEquals("Título inválido", form.title.error)
        assertEquals("Precio inválido", form.price.error)
        assertEquals("Categoría inválida", form.categoryError)
        assertEquals("Material inválido", form.ecoTag.error)
        assertEquals("Descripción inválida", form.description.error)
    }

    @Test
    fun `editar conserva la foto y la trazabilidad actual`() = runTest(mainRule.dispatcher) {
        val existing = product(id = 2, title = "Bolso Tote", imagePath = "http://10.0.2.2:8080/api/productos/2/imagen")
        val draft = slot<ProductDraft>()
        coEvery { productRepository.update(2, capture(draft), null) } returns SaveResult.Saved(existing)
        val vm = createViewModel()
        val events = collectEvents(vm.events)

        vm.startEdit(existing)
        assertTrue(vm.publishForm.isEditing)
        assertTrue(vm.publishForm.hasPhoto)
        assertEquals("Bolso Tote", vm.publishForm.title.value)

        vm.onPriceChange("19990")
        vm.submitPublishForm()

        assertEquals(listOf(WorkshopEvent.Saved(existing, isNew = false)), events)
        assertEquals(19990, draft.captured.price)
        assertEquals(existing.kgSaved, draft.captured.kgSaved)
        assertEquals(existing.fabricOrigin, draft.captured.fabricOrigin)
        coVerify(exactly = 0) { imageStorage.saveBitmap(any()) }
    }

    @Test
    fun `editar una prenda sin foto no exige foto nueva`() = runTest(mainRule.dispatcher) {
        val existing = product(id = 6, title = "Pack Retazos", imagePath = null)
        coEvery { productRepository.update(6, any(), null) } returns SaveResult.Saved(existing)
        val vm = createViewModel()
        val events = collectEvents(vm.events)

        vm.startEdit(existing)
        vm.onPhotoRemoved()
        assertNull(vm.publishForm.photoError)
        vm.onPriceChange("12500")
        vm.submitPublishForm()

        assertTrue(events.single() is WorkshopEvent.Saved)
    }

    @Test
    fun `si falla la foto, reintentar edita la prenda creada y no la duplica`() = runTest(mainRule.dispatcher) {
        coEvery { imageStorage.saveBitmap(photo) } returns "/data/prenda.jpg"
        val created = product(id = 9, title = "Chaleco de Lana")
        coEvery { productRepository.publish(any(), any()) } returns
            SaveResult.SavedWithoutPhoto(created, "La prenda se guardó, pero no se pudo subir la foto: timeout")
        coEvery { productRepository.update(9, any(), any()) } returns SaveResult.Saved(created)
        val vm = createViewModel()
        val events = collectEvents(vm.events)

        vm.fillValidForm()
        vm.selectPhoto()
        vm.submitPublishForm()

        // Primer intento: no se cierra el formulario, se informa y queda apuntando a la prenda creada
        assertTrue(events.isEmpty())
        val form = vm.publishForm
        assertFalse(form.isSubmitting)
        assertEquals(9L, form.editingProduct?.id)
        assertTrue(form.createdWithoutPhoto)
        assertSame(photo, form.photo)
        assertTrue(form.generalError!!.contains("no se pudo subir la foto"))

        // Reintento: PUT sobre la prenda 9 con la foto, nunca un segundo POST
        vm.submitPublishForm()

        coVerify(exactly = 1) { productRepository.publish(any(), any()) }
        coVerify(exactly = 1) { productRepository.update(9, any(), any<File>()) }
        // Se informa como publicación nueva
        assertEquals(listOf(WorkshopEvent.Saved(created, isNew = true)), events)
        assertNull(vm.publishForm.editingProduct)
    }

    @Test
    fun `eliminar una prenda`() = runTest(mainRule.dispatcher) {
        coEvery { productRepository.delete(1) } returns ApiResult.Success(Unit)
        val vm = createViewModel()
        val events = collectEvents(vm.events)

        vm.deleteProduct(product(id = 1))

        assertEquals(listOf(WorkshopEvent.Deleted(product(id = 1))), events)
        assertNull(vm.deletingProductId)
    }

    @Test
    fun `error al eliminar se informa`() = runTest(mainRule.dispatcher) {
        coEvery { productRepository.delete(1) } returns ApiResult.Error("No se pudo conectar")
        val vm = createViewModel()
        val events = collectEvents(vm.events)

        vm.deleteProduct(product(id = 1))

        assertTrue(events.isEmpty())
        assertEquals("No se pudo conectar", vm.actionError)
        assertNull(vm.deletingProductId)
    }

    @Test
    fun `fotos desde camara o galeria`() = runTest(mainRule.dispatcher) {
        val uri = mockk<Uri>()
        val badUri = mockk<Uri>()
        every { imageStorage.createCameraUri() } returns uri
        coEvery { imageStorage.loadBitmap(uri) } returns photo
        coEvery { imageStorage.loadBitmap(badUri) } returns null
        val vm = createViewModel()

        assertSame(uri, vm.createCameraUri())

        vm.onPhotoUriSelected(uri)
        assertSame(photo, vm.publishForm.photo)
        assertFalse(vm.publishForm.isLoadingPhoto)

        vm.onPhotoRemoved()
        assertNull(vm.publishForm.photo)
        assertNotNull(vm.publishForm.photoError)

        vm.onPhotoUriSelected(badUri)
        assertNotNull(vm.publishForm.photoError)

        vm.onPhotoError("Sin permiso de cámara")
        assertEquals("Sin permiso de cámara", vm.publishForm.photoError)
    }

    @Test
    fun `categoria fuera de la lista es invalida`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()

        vm.onCategoryChange("Zapatos")

        assertNotNull(vm.publishForm.categoryError)
    }

    @Test
    fun `cerrar sesion`() = runTest(mainRule.dispatcher) {
        val vm = createViewModel()
        val events = collectEvents(vm.events)

        vm.logout()

        assertEquals(listOf(WorkshopEvent.LoggedOut), events)
        coVerify { authRepository.logout() }
    }
}
