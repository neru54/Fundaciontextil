package com.example.ui.viewmodel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Convierte un Flow en el estado que observa una pantalla. Se mantiene activo 5 s después de que la
 * pantalla deja de observarlo: sobrevive a una rotación sin volver a consultar Room, pero se detiene
 * si la pantalla de verdad se fue.
 */
fun <T> Flow<T>.stateInUi(scope: CoroutineScope, initialValue: T): StateFlow<T> =
    stateIn(scope, SharingStarted.WhileSubscribed(5_000), initialValue)
