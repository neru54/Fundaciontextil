package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.Flow

/**
 * Recoge los eventos de una sola vez de un ViewModel (navegar, mostrar un aviso) mientras la pantalla
 * está visible. Si el teléfono rota durante una petición, la pantalla nueva los recibe igual
 * (el ViewModel los guarda en un Channel hasta que alguien los recoge).
 */
@Composable
fun <T> ObserveEvents(events: Flow<T>, onEvent: (T) -> Unit) {
    // rememberUpdatedState: usa siempre el onEvent más reciente sin reiniciar la recolección
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(events) {
        events.collect { currentOnEvent(it) }
    }
}
