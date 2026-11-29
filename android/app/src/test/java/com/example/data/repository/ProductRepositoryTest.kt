package com.example.data.repository

import com.example.data.local.dao.ProductDao
import com.example.data.local.entity.ProductEntity
import com.example.data.remote.ApiResult
import com.example.data.remote.CatalogoApi
import com.example.data.remote.dto.ProductRequest
import com.example.domain.model.ProductDraft
import com.example.testutil.BASE_URL
import com.example.testutil.errorResponse
import com.example.testutil.productDto
import com.example.testutil.productEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.File
import java.io.IOException

class ProductRepositoryTest {

    private val dao = mockk<ProductDao>(relaxed = true)
    private val api = mockk<CatalogoApi>()
    private val repository = ProductRepository(dao, api, BASE_URL)

    private val draft = ProductDraft(
        title = "  Chaleco de Lana ",
        price = 24990,
        category = "Chaquetas",
        partnerId = 1,
        ecoTag = "Lana Reciclada",
        description = "   "
    )

    @Test
    fun `los flujos convierten las entidades al modelo de dominio`() = runTest {
        every { dao.observeAll() } returns flowOf(listOf(productEntity(1), productEntity(2)))
        every { dao.observeById(1) } returns flowOf(productEntity(1))
        every { dao.observeByPartnerId(5) } returns flowOf(listOf(productEntity(3, partnerId = 5)))
        val repository = ProductRepository(dao, api, BASE_URL)

        assertEquals(listOf(1L, 2L), repository.products.first().map { it.id })
        assertEquals("Chaqueta Denim", repository.product(1).first()?.title)
        assertEquals(5L, repository.productsByPartner(5).first().single().partnerId)
    }

    @Test
    fun `refresh reemplaza la copia local con lo que devuelve el servidor`() = runTest {
        coEvery { api.getProducts() } returns Response.success(listOf(productDto(1), productDto(2)))
        val saved = slot<List<ProductEntity>>()
        coEvery { dao.replaceAll(capture(saved)) } returns Unit

        val result = repository.refresh()

        assertTrue(result is ApiResult.Success)
        assertEquals(listOf(1L, 2L), saved.captured.map { it.id })
    }

    @Test
    fun `refresh sin conexion no toca la copia local`() = runTest {
        coEvery { api.getProducts() } throws IOException()

        val result = repository.refresh()

        assertTrue(result is ApiResult.Error)
        coVerify(exactly = 0) { dao.replaceAll(any()) }
    }

    @Test
    fun `publicar sin foto envia el borrador limpio y guarda la prenda`() = runTest {
        val request = slot<ProductRequest>()
        coEvery { api.createProduct(capture(request)) } returns Response.success(productDto(10))

        val result = repository.publish(draft, photo = null) as SaveResult.Saved

        assertEquals("Chaleco de Lana", request.captured.title)
        assertNull(request.captured.description)
        assertEquals(10L, result.product.id)
        coVerify { dao.upsert(match { it.id == 10L }) }
        coVerify(exactly = 0) { api.uploadImage(any(), any()) }
    }

    @Test
    fun `publicar con foto sube la imagen y guarda la URL`() = runTest {
        val photo = File.createTempFile("prenda", ".jpg").apply { deleteOnExit() }
        coEvery { api.createProduct(any()) } returns Response.success(productDto(10))
        coEvery { api.uploadImage(10, any()) } returns
            Response.success(productDto(10, imageUrl = "/api/productos/10/imagen"))

        val result = repository.publish(draft, photo) as SaveResult.Saved

        assertEquals("http://10.0.2.2:8080/api/productos/10/imagen", result.product.imagePath)
        coVerify { dao.upsert(match { it.imagePath != null }) }
    }

    @Test
    fun `si falla la foto se informa pero la prenda queda guardada`() = runTest {
        val photo = File.createTempFile("prenda", ".jpg").apply { deleteOnExit() }
        coEvery { api.createProduct(any()) } returns Response.success(productDto(10))
        coEvery { api.uploadImage(10, any()) } returns errorResponse(413, """{"message":"La foto no puede superar los 5 MB"}""")

        val result = repository.publish(draft, photo) as SaveResult.SavedWithoutPhoto

        assertTrue(result.message.contains("La prenda se guardó"))
        assertTrue(result.message.contains("5 MB"))
        // Devuelve la prenda creada para que un reintento la edite en vez de duplicarla
        assertEquals(10L, result.product.id)
        coVerify { dao.upsert(match { it.id == 10L }) }
    }

    @Test
    fun `publicar con datos invalidos devuelve los errores del backend`() = runTest {
        coEvery { api.createProduct(any()) } returns
            errorResponse(400, """{"message":"Hay campos con errores","fieldErrors":{"price":"El precio mínimo es $1.000"}}""")

        val result = repository.publish(draft, null) as SaveResult.Failed

        assertEquals("El precio mínimo es $1.000", result.error.fieldErrors["price"])
        coVerify(exactly = 0) { dao.upsert(any()) }
    }

    @Test
    fun `editar actualiza la prenda en el servidor y en la copia local`() = runTest {
        coEvery { api.updateProduct(3, any()) } returns Response.success(productDto(3))

        val result = repository.update(3, draft, null)

        assertTrue(result is SaveResult.Saved)
        coVerify { dao.upsert(match { it.id == 3L }) }
    }

    @Test
    fun `editar una prenda inexistente devuelve error`() = runTest {
        coEvery { api.updateProduct(99, any()) } returns errorResponse(404, """{"message":"Prenda no encontrada"}""")

        val result = repository.update(99, draft, null) as SaveResult.Failed

        assertEquals(404, result.error.status)
    }

    @Test
    fun `eliminar borra en el servidor y localmente`() = runTest {
        coEvery { api.deleteProduct(4) } returns Response.success(204, null as Unit?)

        assertTrue(repository.delete(4) is ApiResult.Success)
        coVerify { dao.deleteById(4) }
    }

    @Test
    fun `eliminar una prenda que ya no existe la quita localmente`() = runTest {
        coEvery { api.deleteProduct(4) } returns errorResponse(404, """{"message":"Prenda no encontrada"}""")

        assertTrue(repository.delete(4) is ApiResult.Success)
        coVerify { dao.deleteById(4) }
    }

    @Test
    fun `eliminar sin conexion no borra la copia local`() = runTest {
        coEvery { api.deleteProduct(4) } throws IOException()

        assertTrue(repository.delete(4) is ApiResult.Error)
        coVerify(exactly = 0) { dao.deleteById(any()) }
    }
}
