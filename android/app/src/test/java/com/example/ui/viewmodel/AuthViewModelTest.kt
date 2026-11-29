package com.example.ui.viewmodel

import com.example.data.repository.AuthRepository
import com.example.data.repository.LoginResult
import com.example.data.repository.RegisterResult
import com.example.domain.model.NewPartner
import com.example.testutil.MainDispatcherRule
import com.example.testutil.collectEvents
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AuthViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val authRepository = mockk<AuthRepository>(relaxUnitFun = true)
    private val vm = AuthViewModel(authRepository)

    private fun fillRegisterForm() {
        vm.onNameChange("Ana Rojas")
        vm.onRutChange("12.345.678-5")
        vm.onRegisterEmailChange("ana@correo.cl")
        vm.onPhoneChange("+56987654321")
        vm.onComunaChange("Recoleta")
        vm.onWorkshopNameChange("Taller Hilos")
        vm.onRegisterPasswordChange("costura2026")
        vm.onPasswordConfirmationChange("costura2026")
        vm.onTermsChange(true)
    }

    // Login

    @Test
    fun `login con campos vacios no llama al servidor`() = runTest(mainRule.dispatcher) {
        vm.submitLogin()

        assertNotNull(vm.loginForm.email.error)
        assertNotNull(vm.loginForm.password.error)
        coVerify(exactly = 0) { authRepository.login(any(), any()) }
    }

    @Test
    fun `login correcto`() = runTest(mainRule.dispatcher) {
        coEvery { authRepository.login("valentina@textilcircular.cl", "telar2026") } returns LoginResult.Success
        val events = collectEvents(vm.events)

        vm.onLoginEmailChange("valentina@textilcircular.cl")
        vm.onLoginPasswordChange("telar2026")
        vm.submitLogin()

        assertEquals(listOf(AuthEvent.LoggedIn), events)
        assertEquals("", vm.loginForm.email.value)
    }

    @Test
    fun `login con credenciales incorrectas`() = runTest(mainRule.dispatcher) {
        coEvery { authRepository.login(any(), any()) } returns LoginResult.InvalidCredentials

        vm.onLoginEmailChange("valentina@textilcircular.cl")
        vm.onLoginPasswordChange("mala")
        vm.submitLogin()

        assertEquals("Correo o contraseña incorrectos", vm.loginForm.generalError)
        assertFalse(vm.loginForm.isSubmitting)

        // Al escribir se borra el error general
        vm.onLoginPasswordChange("otra")
        assertNull(vm.loginForm.generalError)
    }

    @Test
    fun `login sin conexion muestra el mensaje del servidor`() = runTest(mainRule.dispatcher) {
        coEvery { authRepository.login(any(), any()) } returns LoginResult.Error("No se pudo conectar con el servidor")

        vm.onLoginEmailChange("valentina@textilcircular.cl")
        vm.onLoginPasswordChange("telar2026")
        vm.submitLogin()

        assertEquals("No se pudo conectar con el servidor", vm.loginForm.generalError)
    }

    // Registro

    @Test
    fun `registro incompleto no llama al servidor`() = runTest(mainRule.dispatcher) {
        vm.submitRegister()

        val form = vm.registerForm
        assertFalse(form.isValid)
        assertNotNull(form.termsError)
        coVerify(exactly = 0) { authRepository.register(any()) }
    }

    @Test
    fun `registro exitoso envia los datos del formulario`() = runTest(mainRule.dispatcher) {
        val sent = slot<NewPartner>()
        coEvery { authRepository.register(capture(sent)) } returns RegisterResult.Success(4)
        val events = collectEvents(vm.events)

        fillRegisterForm()
        vm.submitRegister()

        assertEquals(listOf(AuthEvent.Registered), events)
        assertEquals("12.345.678-5", sent.captured.rut)
        assertEquals("costura2026", sent.captured.password)
    }

    @Test
    fun `correo ya registrado`() = runTest(mainRule.dispatcher) {
        coEvery { authRepository.register(any()) } returns RegisterResult.EmailAlreadyUsed

        fillRegisterForm()
        vm.submitRegister()

        assertNotNull(vm.registerForm.email.error)
        assertFalse(vm.registerForm.isSubmitting)
    }

    @Test
    fun `RUT ya registrado`() = runTest(mainRule.dispatcher) {
        coEvery { authRepository.register(any()) } returns RegisterResult.RutAlreadyUsed

        fillRegisterForm()
        vm.submitRegister()

        assertEquals("Este RUT ya está registrado", vm.registerForm.rut.error)
    }

    @Test
    fun `errores de validacion del backend por campo`() = runTest(mainRule.dispatcher) {
        coEvery { authRepository.register(any()) } returns RegisterResult.InvalidFields(
            mapOf("phone" to "Celular inválido", "workshopName" to "Taller inválido")
        )

        fillRegisterForm()
        vm.submitRegister()

        assertEquals("Celular inválido", vm.registerForm.phone.error)
        assertEquals("Taller inválido", vm.registerForm.workshopName.error)
        assertNull(vm.registerForm.name.error)
        assertEquals("Revisa los campos marcados", vm.registerForm.generalError)
    }

    @Test
    fun `registro sin conexion`() = runTest(mainRule.dispatcher) {
        coEvery { authRepository.register(any()) } returns RegisterResult.Error("No se pudo conectar")

        fillRegisterForm()
        vm.submitRegister()

        assertEquals("No se pudo conectar", vm.registerForm.generalError)
    }

    @Test
    fun `cambiar la contrasena revalida la confirmacion`() = runTest(mainRule.dispatcher) {
        vm.onRegisterPasswordChange("costura2026")
        vm.onPasswordConfirmationChange("costura2026")
        assertNull(vm.registerForm.passwordConfirmation.error)

        vm.onRegisterPasswordChange("otraClave99")

        assertEquals("Las contraseñas no coinciden", vm.registerForm.passwordConfirmation.error)
    }

    @Test
    fun `reiniciar formularios y cerrar sesion`() = runTest(mainRule.dispatcher) {
        vm.onLoginEmailChange("x")
        vm.onNameChange("Ana")
        vm.resetForms()
        vm.logout()

        assertEquals("", vm.loginForm.email.value)
        assertEquals("", vm.registerForm.name.value)
        coVerify { authRepository.logout() }
    }
}
