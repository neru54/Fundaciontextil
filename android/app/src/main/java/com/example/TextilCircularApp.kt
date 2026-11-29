package com.example

import android.app.Application
import com.example.data.remote.ApiClient
import com.example.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Inicializa el contenedor de dependencias. */
class TextilCircularApp : Application() {

    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        applicationScope.launch {
            container.databaseSeeder.seedIfEmpty()
        }
        applicationScope.launch {
            container.authRepository.restoreSession()
        }
        // Si el backend rechaza el token (expiró), se cierra la sesión local:
        // las pantallas de socia vuelven a pedir iniciar sesión
        ApiClient.session.onExpired = {
            applicationScope.launch { container.authRepository.logout() }
        }
    }
}
