package com.example.data.repository

import com.example.data.local.SessionDataStore
import com.example.data.local.dao.PartnerDao
import com.example.data.local.entity.PartnerEntity
import com.example.data.remote.SessionTokenHolder
import com.example.data.remote.UsuariosApi
import com.example.data.remote.dto.LoginRequest
import com.example.data.remote.dto.RegisterRequest
import com.example.domain.model.NewPartner
import com.example.testutil.errorResponse
import com.example.testutil.partnerDto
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
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class AuthRepositoryTest {

    private val partnerDao = mockk<PartnerDao>(relaxUnitFun = true)
    private val session = mockk<SessionDataStore>(relaxUnitFun = true)
    private val api = mockk<UsuariosApi>()
    private val tokenHolder = SessionTokenHolder()

    private fun repository() = AuthRepository(partnerDao, session, api, tokenHolder)

    private val newPartner = NewPartner(
        name = " Ana Rojas ",
        rut = "12.345.678-5",
        email = " Ana@Correo.cl ",
        phone = "+56 9 8765-4321",
        comuna = "Recoleta",
        workshopName = "Taller Hilos",
        password = "costura2026"
    )

    @Test
    fun `sin sesion no hay socia actual`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        assertNull(repository().currentPartner.first())
    }

    @Test
    fun `con sesion se lee la socia guardada`() = runTest {
        every { session.loggedPartnerId } returns flowOf(1L)
        every { partnerDao.observeById(1) } returns flowOf(
            PartnerEntity(1, "Valentina Silva", "11111111-1", "v@tc.cl", "+56912345678", "Conchalí", "Taller")
        )
        assertEquals("Valentina Silva", repository().currentPartner.first()?.name)
    }

    @Test
    fun `registro normaliza los datos e inicia sesion`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        val request = slot<RegisterRequest>()
        coEvery { api.register(capture(request)) } returns Response.success(partnerDto(4))

        val result = repository().register(newPartner)

        assertEquals(RegisterResult.Success(4), result)
        assertEquals("12345678-5", request.captured.rut)
        assertEquals("ana@correo.cl", request.captured.email)
        assertEquals("+56987654321", request.captured.phone)
        coVerify { partnerDao.cache(match { it.id == 4L }) }
        coVerify { session.saveSession(4, "token-de-prueba") }
        assertEquals("token-de-prueba", tokenHolder.token)
    }

    @Test
    fun `registro con RUT duplicado`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        coEvery { api.register(any()) } returns
            errorResponse(409, """{"message":"RUT duplicado","fieldErrors":{"rut":"Ya existe"}}""")

        assertEquals(RegisterResult.RutAlreadyUsed, repository().register(newPartner))
        coVerify(exactly = 0) { session.saveSession(any(), any()) }
    }

    @Test
    fun `registro con correo duplicado`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        coEvery { api.register(any()) } returns
            errorResponse(409, """{"message":"Correo duplicado","fieldErrors":{"email":"Ya existe"}}""")

        assertEquals(RegisterResult.EmailAlreadyUsed, repository().register(newPartner))
    }

    @Test
    fun `registro rechazado por validacion del backend`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        coEvery { api.register(any()) } returns
            errorResponse(400, """{"message":"Hay campos con errores","fieldErrors":{"phone":"Celular inválido"}}""")

        assertEquals(
            RegisterResult.InvalidFields(mapOf("phone" to "Celular inválido")),
            repository().register(newPartner)
        )
    }

    @Test
    fun `registro sin conexion`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        coEvery { api.register(any()) } throws IOException()

        assert(repository().register(newPartner) is RegisterResult.Error)
    }

    @Test
    fun `login correcto guarda la socia e inicia sesion`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        val request = slot<LoginRequest>()
        coEvery { api.login(capture(request)) } returns Response.success(partnerDto(1))

        assertEquals(LoginResult.Success, repository().login(" Valentina@TextilCircular.cl ", "telar2026"))
        assertEquals("valentina@textilcircular.cl", request.captured.email)
        coVerify { session.saveSession(1, "token-de-prueba") }
        assertEquals("token-de-prueba", tokenHolder.token)
    }

    @Test
    fun `login sin token en la respuesta no inicia sesion`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        coEvery { api.login(any()) } returns Response.success(partnerDto(1, token = null))

        assert(repository().login("a@b.cl", "x") is LoginResult.Error)
        coVerify(exactly = 0) { session.saveSession(any(), any()) }
        assertNull(tokenHolder.token)
    }

    @Test
    fun `al abrir la app se valida el token y se actualizan los datos de la socia`() = runTest {
        every { session.loggedPartnerId } returns flowOf(1L)
        every { session.token } returns flowOf("token-guardado")
        coEvery { api.getPartner(1) } returns Response.success(partnerDto(1, token = null))

        repository().restoreSession()

        assertEquals("token-guardado", tokenHolder.token)
        coVerify { partnerDao.cache(match { it.id == 1L }) }
        coVerify(exactly = 0) { session.clear() }
    }

    @Test
    fun `al abrir la app con token vencido o cuenta eliminada se cierra la sesion`() = runTest {
        every { session.loggedPartnerId } returns flowOf(1L)
        every { session.token } returns flowOf("token-vencido")
        for (status in listOf(401, 404)) {
            coEvery { api.getPartner(1) } returns errorResponse(status, """{"message":"x"}""")

            repository().restoreSession()

            assertNull(tokenHolder.token)
        }
        coVerify(exactly = 2) { session.clear() }
    }

    @Test
    fun `al abrir la app sin conexion se mantiene la sesion`() = runTest {
        every { session.loggedPartnerId } returns flowOf(1L)
        every { session.token } returns flowOf("token-guardado")
        coEvery { api.getPartner(1) } throws IOException()

        repository().restoreSession()

        assertEquals("token-guardado", tokenHolder.token)
        coVerify(exactly = 0) { session.clear() }
    }

    @Test
    fun `al abrir la app sin sesion no consulta el servidor`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        every { session.token } returns flowOf(null)

        repository().restoreSession()

        coVerify(exactly = 0) { api.getPartner(any()) }
    }

    @Test
    fun `login con contrasena incorrecta`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        coEvery { api.login(any()) } returns errorResponse(401, """{"message":"Correo o contraseña incorrectos"}""")

        assertEquals(LoginResult.InvalidCredentials, repository().login("a@b.cl", "x"))
    }

    @Test
    fun `login sin conexion`() = runTest {
        every { session.loggedPartnerId } returns flowOf(null)
        coEvery { api.login(any()) } throws IOException()

        assert(repository().login("a@b.cl", "x") is LoginResult.Error)
    }

    @Test
    fun `logout borra la sesion y el token en memoria`() = runTest {
        every { session.loggedPartnerId } returns flowOf(1L)
        tokenHolder.token = "token-de-prueba"

        repository().logout()

        coVerify { session.clear() }
        assertNull(tokenHolder.token)
    }
}
