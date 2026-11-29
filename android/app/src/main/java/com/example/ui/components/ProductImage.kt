package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File

/**
 * Foto de la prenda: URL de catalogo-service o archivo local.
 *
 * Coil resuelve lo que antes se hacía a mano con BitmapFactory:
 *  - decodifica al tamaño en que se dibuja (no a resolución completa: evita OutOfMemory en la lista),
 *  - guarda en caché en memoria y disco (no vuelve a descargar al hacer scroll),
 *  - cancela la descarga si la tarjeta sale de la pantalla.
 * La URL trae ?v=<versión>: si la socia cambia la foto, la URL cambia y no se muestra la anterior.
 */
@Composable
fun ProductImage(
    imagePath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(imagePath) {
        ImageRequest.Builder(context)
            .data(if (imagePath.startsWith("http")) imagePath else File(imagePath))
            .crossfade(true)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Crop
    )
}
